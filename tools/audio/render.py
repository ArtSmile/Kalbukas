#!/usr/bin/env python3
"""Pre-render every Lithuanian string of the Kalbukas curriculum with bundled multi-voice audio.

See SPEC.md, ADR-3. The app plays these bundled Ogg/Opus clips first and falls back to the
system TTS only for text that has no clip.

Voices:
- ``ingute`` (default): RobertasTa/lt_LT-ingute-medium (Piper, NewGenLTU Open RAIL-D 1.0)
- ``reginute``: RobertasTa/lt_LT-reginute1-medium (Piper, CC BY 4.0) — Padavėja, Pardavėja, Praeivė
- ``narrator``: Supertone/supertonic-3 voice M2 (BigScience Open RAIL-M) — Pasakotojas
- ``male_young``: Supertone/supertonic-3 voice M3 (BigScience Open RAIL-M) — Turistas

Setup (once, from the project root; needs Python >= 3.10 and ffmpeg with libopus):

    python3.12 -m venv tools/audio/.venv
    tools/audio/.venv/bin/pip install -r tools/audio/requirements.txt

Usage:

    tools/audio/.venv/bin/python tools/audio/render.py            # incremental render
    tools/audio/.venv/bin/python tools/audio/render.py --force    # re-render everything
    tools/audio/.venv/bin/python tools/audio/render.py --prune    # also delete unreferenced clips
    python3 tools/audio/render.py --check                         # CI: exit 1 if a clip is missing

Clip key (must match the Kotlin side byte for byte):
    default voice: sha1(utf8(collapse_ws(strip(NFC(text)))))[:16]
    other voices:  sha1(utf8(f"{voice}|{collapse_ws(strip(NFC(text)))}"))[:16]
Clips:  app/src/main/assets/audio/clips/<key[0:2]>/<key>.ogg   (mono Ogg/Opus, ~24 kbit/s)
Index:  app/src/main/assets/audio/index.json
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import shutil
import subprocess
import sys
import unicodedata
import urllib.request
from dataclasses import dataclass
from pathlib import Path
from typing import TYPE_CHECKING, Any, Iterable, Iterator

if TYPE_CHECKING:  # heavy imports only needed for rendering, not for --check
    import numpy as np
    from piper_tts import PiperVoice

# --------------------------------------------------------------------------------------------
# Paths and pinned voices
# --------------------------------------------------------------------------------------------

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "app" / "src" / "main" / "assets"
CURRICULUM = ASSETS / "curriculum"
AUDIO_DIR = ASSETS / "audio"
CLIPS_DIR = AUDIO_DIR / "clips"
INDEX_PATH = AUDIO_DIR / "index.json"
LICENSES_DIR = ASSETS / "licenses"
CACHE_ROOT = Path(__file__).resolve().parent / "cache"

DEFAULT_VOICE = "ingute"
REGINUTE_VOICE = "reginute"
NARRATOR_VOICE = "narrator"
MALE_YOUNG_VOICE = "male_young"

# Kept in sync with StoryVoices in domain/src/main/kotlin/app/kalbukas/domain/audio/ClipKey.kt
SPEAKER_VOICES: dict[str, str] = {
    "Pasakotojas": NARRATOR_VOICE,
    "Padavėja": REGINUTE_VOICE,
    "Pardavėja": REGINUTE_VOICE,
    "Praeivė": REGINUTE_VOICE,
    "Mama": REGINUTE_VOICE,
    "Vadovė": REGINUTE_VOICE,
    "Gydytoja": REGINUTE_VOICE,
    "Mokytoja": REGINUTE_VOICE,
    "Turistas": MALE_YOUNG_VOICE,
    "Brolis": MALE_YOUNG_VOICE,
    "Tomas": MALE_YOUNG_VOICE,
}

# Ingutė (default voice)
VOICE_NAME = "lt_LT-ingute-medium"
VOICE_REPO = "RobertasTa/lt_LT-ingute-medium"
VOICE_REVISION = "147be51ddaed8514f36d0d71e5e304693d60b3a9"  # HF commit, 2026-12-06
VOICE_FILES = (f"{VOICE_NAME}.onnx", f"{VOICE_NAME}.onnx.json", "LICENSE-VOICE")
CACHE_DIR = CACHE_ROOT / "voice"
PATCHED_CONFIG = CACHE_DIR / f"{VOICE_NAME}.lithuanian.onnx.json"

# Reginutė (secondary female dialogue voice)
REGINUTE_NAME = "lt_LT-reginute1-medium"
REGINUTE_REPO = "RobertasTa/lt_LT-reginute1-medium"
REGINUTE_REVISION = "c87b150528bb396338952d12947065eb8e1663c8"
REGINUTE_FILES = (f"{REGINUTE_NAME}.onnx", f"{REGINUTE_NAME}.onnx.json")
REGINUTE_CACHE_DIR = CACHE_ROOT / "reginute1"
REGINUTE_PATCHED_CONFIG = REGINUTE_CACHE_DIR / f"{REGINUTE_NAME}.lithuanian.onnx.json"

# Supertonic 3 (male story voices: M2 narrator, M3 young male tourist)
SUPERTONIC_REPO = "Supertone/supertonic-3"
SUPERTONIC_REVISION = "3cadd1ee6394adea1bd021217a0e650ede09a323"
SUPERTONIC_CACHE_DIR = CACHE_ROOT / "supertonic3"
SUPERTONIC_STYLE_MAP: dict[str, tuple[str, float, float]] = {
    # voice_key -> (supertonic style name, speed, gain_db)
    NARRATOR_VOICE: ("M2", 0.96, 6.0),
    MALE_YOUNG_VOICE: ("M3", 0.98, 7.5),
}
SUPERTONIC_TOTAL_STEPS = 10

INDEX_VERSION = 1
INDEX_FORMAT = "ogg/opus"

# --------------------------------------------------------------------------------------------
# Synthesis / encoding parameters
# --------------------------------------------------------------------------------------------

LENGTH_SCALE = 1.15  # Ingutė model card default ("a judgement by ear")
REGINUTE_LENGTH_SCALE = 1.25
SENTENCE_GAP_S = 0.25  # silence between sentences of one string
OPUS_RATE = 24_000  # Opus input rate; model output is resampled to it
OPUS_BITRATE = "24k"
OPUS_APPLICATION = "voip"  # tuned for speech intelligibility
TRIM_THRESHOLD_DB = -45.0  # frame RMS below peak-relative threshold counts as silence
TRIM_FRAME_S = 0.01
TRIM_KEEP_LEAD_S = 0.06
TRIM_KEEP_TAIL_S = 0.12
# Piper often ends a clip right at the last phoneme (no tail), so every clip gets a short
# silent pad and a tiny fade at both ends (no click, no swallowed onset on player start).
PAD_LEAD_S = 0.04
PAD_TAIL_S = 0.10
FADE_S = 0.005
# normalize_audio=False (model card) keeps loudness consistent across clips; constant gain per
# voice matches RMS loudness across speakers, capped per clip at -1 dBFS peak.
OUTPUT_GAIN_DB = 8.0
REGINUTE_GAIN_DB = 2.5
PEAK_CEILING = 10.0 ** (-1.0 / 20.0)

_WS = re.compile(r"\s+")
_DIGIT = re.compile(r"\d")


# --------------------------------------------------------------------------------------------
# Keys
# --------------------------------------------------------------------------------------------


def normalize(text: str) -> str:
    """NFC, trim, collapse whitespace runs to one space. Case and punctuation are kept."""
    return _WS.sub(" ", unicodedata.normalize("NFC", text).strip())


def clip_key(text: str, voice: str = DEFAULT_VOICE) -> str:
    norm = normalize(text)
    payload = norm if voice == DEFAULT_VOICE or not voice else f"{voice}|{norm}"
    return hashlib.sha1(payload.encode("utf-8")).hexdigest()[:16]


def clip_rel_path(key: str) -> str:
    return f"clips/{key[:2]}/{key}.ogg"


# --------------------------------------------------------------------------------------------
# Collecting strings (keep in sync with the Kotlin audio key collector)
# --------------------------------------------------------------------------------------------


@dataclass(frozen=True)
class Phrase:
    key: str
    text: str  # normalized
    source: str  # first place it was found, for diagnostics
    voice: str = DEFAULT_VOICE


def _fill_cloze(lt: str, accepted: list[str]) -> str:
    return lt.replace("___", accepted[0])


def _unit_strings(unit: dict[str, Any]) -> Iterator[tuple[str, str]]:
    for item in unit.get("vocabulary", []):
        yield DEFAULT_VOICE, item["lt"]
        example = item.get("example")
        if example and example.get("lt"):
            yield DEFAULT_VOICE, example["lt"]
    for page in (unit.get("cheatSheet") or {}).get("pages", []):
        for block in page.get("blocks", []):
            if block.get("type") == "example":
                yield DEFAULT_VOICE, block["lt"]
    for lesson in unit.get("lessons", []):
        for ex in lesson.get("exercises", []):
            for text in _exercise_strings(ex):
                yield DEFAULT_VOICE, text


def _exercise_strings(ex: dict[str, Any]) -> Iterator[str]:
    kind = ex["type"]
    if kind == "word_bank":
        yield ex["prompt"] if ex["direction"] == "LT_RU" else " ".join(ex["answer"])
    elif kind == "translate":
        yield ex["prompt"] if ex["direction"] == "LT_RU" else ex["accepted"][0]
    elif kind == "cloze":
        yield _fill_cloze(ex["lt"], ex["accepted"])
    elif kind in ("listen", "shadowing"):
        yield ex["lt"]
    elif kind == "match_pairs":
        for pair in ex["pairs"]:
            yield pair[0]
    elif kind == "dialogue_choice":
        for line in ex.get("context", []):
            yield line["lt"]
        for option in ex.get("options", []):
            yield option["lt"]
    else:
        raise ValueError(f"unknown exercise type {kind!r} in {ex.get('id')}")


def _story_strings(story: dict[str, Any]) -> Iterator[tuple[str, str]]:
    for line in story.get("lines", []):
        speaker = (line.get("speaker") or "").strip()
        voice = SPEAKER_VOICES.get(speaker, DEFAULT_VOICE)
        yield voice, line["lt"]
        for token in line.get("tokens", []):
            if token.get("pos") != "PUNCT":
                yield DEFAULT_VOICE, token["t"]


def _case_drill_strings(drills: dict[str, Any]) -> Iterator[tuple[str, str]]:
    for drill in drills.get("drills", []):
        yield DEFAULT_VOICE, _fill_cloze(drill["lt"], drill["accepted"])


def _load_json(path: Path) -> Any:
    with path.open("r", encoding="utf-8") as f:
        return json.load(f)


def collect_phrases() -> dict[str, Phrase]:
    """All playable Lithuanian strings, deduplicated by (voice, key), in a stable order."""
    manifest = _load_json(CURRICULUM / "manifest.json")
    sources: list[tuple[str, Iterable[tuple[str, str]]]] = []
    for entry in manifest.get("modules", []):
        sources.append((entry["file"], _unit_strings(_load_json(CURRICULUM / entry["file"]))))
    for entry in manifest.get("stories", []):
        sources.append((entry["file"], _story_strings(_load_json(CURRICULUM / entry["file"]))))
    for entry in manifest.get("grammar", []):
        if entry["id"] == "case_drills":
            data = _load_json(CURRICULUM / entry["file"])
            sources.append((entry["file"], _case_drill_strings(data)))

    phrases: dict[str, Phrase] = {}
    for source, items in sources:
        for voice, raw in items:
            text = normalize(raw)
            if not text:
                continue
            key = clip_key(text, voice)
            existing = phrases.get(key)
            if existing is None:
                phrases[key] = Phrase(key, text, source, voice)
            elif existing.text != text or existing.voice != voice:
                raise SystemExit(
                    f"SHA-1 prefix collision: ({existing.voice}, {existing.text!r}) vs ({voice}, {text!r})"
                )
    return phrases


# --------------------------------------------------------------------------------------------
# Index
# --------------------------------------------------------------------------------------------


def load_index() -> dict[str, dict[str, str]]:
    if not INDEX_PATH.exists():
        return {}
    data = _load_json(INDEX_PATH)
    return dict(data.get("clips", {}))


def write_index(clips: dict[str, dict[str, str]]) -> None:
    data = {
        "version": INDEX_VERSION,
        "voice": VOICE_NAME,
        "format": INDEX_FORMAT,
        "clips": {k: clips[k] for k in sorted(clips)},
    }
    INDEX_PATH.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(data, ensure_ascii=False, separators=(",", ":"), sort_keys=False)
    INDEX_PATH.write_text(text + "\n", encoding="utf-8")


def is_up_to_date(phrase: Phrase, index: dict[str, dict[str, str]]) -> bool:
    entry = index.get(phrase.key)
    if entry is None or entry.get("t") != phrase.text:
        return False
    entry_voice = entry.get("v") or DEFAULT_VOICE
    if entry_voice != phrase.voice:
        return False
    path = AUDIO_DIR / entry.get("f", "")
    return path.is_file() and path.stat().st_size > 0


# --------------------------------------------------------------------------------------------
# Voice downloads and loading
# --------------------------------------------------------------------------------------------


def _download(url: str, dest: Path) -> None:
    tmp = dest.with_suffix(dest.suffix + ".part")
    print(f"  downloading {url}")
    with urllib.request.urlopen(url) as response, tmp.open("wb") as out:
        shutil.copyfileobj(response, out)
    tmp.replace(dest)


def _sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def _ensure_piper_repo(
    cache_dir: Path,
    repo: str,
    revision: str,
    name: str,
    files: tuple[str, ...],
    patched_config: Path,
) -> Path:
    cache_dir.mkdir(parents=True, exist_ok=True)
    base = f"https://huggingface.co/{repo}/resolve/{revision}"
    sums_path = cache_dir / "SHA256SUMS"
    if not sums_path.exists():
        _download(f"{base}/SHA256SUMS", sums_path)
    expected: dict[str, str] = {}
    for line in sums_path.read_text(encoding="utf-8").splitlines():
        parts = line.split()
        if len(parts) == 2:
            expected[parts[1].lstrip("*")] = parts[0].lower()

    for fname in files:
        path = cache_dir / fname
        if not path.exists():
            _download(f"{base}/{fname}", path)
        if fname not in expected:
            raise SystemExit(f"{fname} is not listed in SHA256SUMS of revision {revision}")
        actual = _sha256(path)
        if actual != expected[fname]:
            raise SystemExit(f"sha256 mismatch for {path}: {actual} != {expected[fname]}")

    config = _load_json(cache_dir / f"{name}.onnx.json")
    config["phoneme_type"] = "lithuanian"  # built-in Lithuanian phonemizer of piper-tts >= 1.9
    patched_config.write_text(json.dumps(config, ensure_ascii=False, indent=2), encoding="utf-8")
    return cache_dir / f"{name}.onnx"


def ensure_voice() -> Path:
    return _ensure_piper_repo(CACHE_DIR, VOICE_REPO, VOICE_REVISION, VOICE_NAME, VOICE_FILES, PATCHED_CONFIG)


def ensure_reginute() -> Path:
    return _ensure_piper_repo(
        REGINUTE_CACHE_DIR, REGINUTE_REPO, REGINUTE_REVISION, REGINUTE_NAME, REGINUTE_FILES, REGINUTE_PATCHED_CONFIG
    )


def ensure_supertonic_license() -> None:
    SUPERTONIC_CACHE_DIR.mkdir(parents=True, exist_ok=True)
    src = SUPERTONIC_CACHE_DIR / "LICENSE"
    if not src.exists():
        _download(f"https://huggingface.co/{SUPERTONIC_REPO}/resolve/{SUPERTONIC_REVISION}/LICENSE", src)
    LICENSES_DIR.mkdir(parents=True, exist_ok=True)
    dest = LICENSES_DIR / "LICENSE-SUPERTONIC"
    if not dest.exists() or dest.read_bytes() != src.read_bytes():
        shutil.copyfile(src, dest)


def install_voice_license() -> None:
    """LICENSE-VOICE must travel with every copy of the voice output (NewGenLTU Open RAIL-D)."""
    LICENSES_DIR.mkdir(parents=True, exist_ok=True)
    src = CACHE_DIR / "LICENSE-VOICE"
    dest = LICENSES_DIR / "LICENSE-VOICE"
    if not dest.exists() or dest.read_bytes() != src.read_bytes():
        shutil.copyfile(src, dest)


def load_piper_voice(model_path: Path, config_path: Path) -> "PiperVoice":
    from piper_tts import PiperVoice  # pylint: disable=import-outside-toplevel
    from piper_tts.config import PhonemeType  # pylint: disable=import-outside-toplevel

    voice = PiperVoice.load(model_path, config_path=config_path)
    if voice.config.phoneme_type != PhonemeType.LITHUANIAN:
        raise SystemExit("piper-tts did not pick up phoneme_type 'lithuanian'; need piper-tts>=1.9")
    return voice


# --------------------------------------------------------------------------------------------
# Synthesis and encoding
# --------------------------------------------------------------------------------------------


def synthesize_piper(voice: "PiperVoice", text: str, length_scale: float, gain_db: float) -> tuple["np.ndarray", int]:
    """Text -> mono float32 samples at the voice's sample rate (sentences joined by a gap)."""
    import numpy as np  # pylint: disable=import-outside-toplevel
    from piper_tts import SynthesisConfig  # pylint: disable=import-outside-toplevel

    syn_config = SynthesisConfig(length_scale=length_scale, normalize_audio=False)
    rate = voice.config.sample_rate
    gap = np.zeros(int(SENTENCE_GAP_S * rate), dtype=np.float32)
    parts: list[np.ndarray] = []
    for chunk in voice.synthesize(text, syn_config=syn_config):
        missing = [p for p in chunk.phonemes if p not in voice.config.phoneme_id_map]
        if missing:
            print(f"  warning: phonemes not in the voice map {sorted(set(missing))} for {text!r}")
        if parts:
            parts.append(gap)
        parts.append(trim_silence(chunk.audio_float_array, rate))
    if not parts:
        raise RuntimeError(f"no audio for {text!r}")
    return finish(np.concatenate(parts), rate, gain_db=gain_db), rate


def synthesize_supertonic(tts: Any, style: Any, text: str, speed: float, gain_db: float) -> tuple["np.ndarray", int]:
    import numpy as np  # pylint: disable=import-outside-toplevel

    wav, _ = tts.synthesize(text, voice_style=style, lang="lt", total_steps=SUPERTONIC_TOTAL_STEPS, speed=speed)
    audio = np.asarray(wav, dtype=np.float32).reshape(-1)
    rate = int(getattr(tts, "sample_rate", 44_100))
    if not len(audio):
        raise RuntimeError(f"no Supertonic audio for {text!r}")
    return finish(trim_silence(audio, rate), rate, gain_db=gain_db), rate


def finish(audio: "np.ndarray", rate: int, gain_db: float = OUTPUT_GAIN_DB) -> "np.ndarray":
    """Constant gain (peak-capped), edge fades and silent pads."""
    import numpy as np  # pylint: disable=import-outside-toplevel

    audio = audio.astype(np.float32, copy=True)
    peak = float(np.max(np.abs(audio))) if len(audio) else 0.0
    if peak > 0.0:
        gain = min(10.0 ** (gain_db / 20.0), PEAK_CEILING / peak)
        audio *= gain
    fade = min(int(FADE_S * rate), len(audio) // 2)
    if fade > 0:
        ramp = np.linspace(0.0, 1.0, fade, dtype=np.float32)
        audio[:fade] *= ramp
        audio[-fade:] *= ramp[::-1]
    lead = np.zeros(int(PAD_LEAD_S * rate), dtype=np.float32)
    tail = np.zeros(int(PAD_TAIL_S * rate), dtype=np.float32)
    return np.concatenate([lead, audio, tail])


def trim_silence(audio: "np.ndarray", rate: int) -> "np.ndarray":
    """Trim leading/trailing silence lightly, keeping a margin so speech is never clipped."""
    import numpy as np  # pylint: disable=import-outside-toplevel

    frame = max(1, int(TRIM_FRAME_S * rate))
    n_frames = len(audio) // frame
    if n_frames == 0:
        return audio
    frames = audio[: n_frames * frame].reshape(n_frames, frame)
    rms = np.sqrt(np.mean(frames.astype(np.float64) ** 2, axis=1))
    peak = float(np.max(np.abs(audio)))
    if peak <= 0.0:
        return audio
    threshold = peak * (10.0 ** (TRIM_THRESHOLD_DB / 20.0))
    voiced = np.nonzero(rms > threshold)[0]
    if len(voiced) == 0:
        return audio
    start = max(0, voiced[0] * frame - int(TRIM_KEEP_LEAD_S * rate))
    end = min(len(audio), (voiced[-1] + 1) * frame + int(TRIM_KEEP_TAIL_S * rate))
    return audio[start:end]


def encode_opus(audio: "np.ndarray", rate: int, dest: Path) -> None:
    import numpy as np  # pylint: disable=import-outside-toplevel

    pcm = (np.clip(audio, -1.0, 1.0) * 32767.0).astype("<i2").tobytes()
    dest.parent.mkdir(parents=True, exist_ok=True)
    tmp = dest.with_suffix(".tmp.ogg")
    cmd = [
        "ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
        "-f", "s16le", "-ar", str(rate), "-ac", "1", "-i", "pipe:0",
        "-ar", str(OPUS_RATE), "-ac", "1",
        "-c:a", "libopus", "-b:a", OPUS_BITRATE, "-vbr", "on",
        "-application", OPUS_APPLICATION, "-frame_duration", "20",
        "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
        str(tmp),
    ]  # fmt: skip
    subprocess.run(cmd, input=pcm, check=True)
    tmp.replace(dest)


def check_ffmpeg() -> None:
    if shutil.which("ffmpeg") is None:
        raise SystemExit("ffmpeg not found on PATH")
    encoders = subprocess.run(
        ["ffmpeg", "-hide_banner", "-encoders"], capture_output=True, text=True, check=True
    ).stdout
    if "libopus" not in encoders:
        raise SystemExit("ffmpeg has no libopus encoder")


# --------------------------------------------------------------------------------------------
# Main
# --------------------------------------------------------------------------------------------


def existing_clip_files() -> set[str]:
    if not CLIPS_DIR.exists():
        return set()
    return {p.relative_to(AUDIO_DIR).as_posix() for p in CLIPS_DIR.rglob("*.ogg")}


def total_size(rel_paths: Iterable[str]) -> int:
    return sum((AUDIO_DIR / p).stat().st_size for p in rel_paths if (AUDIO_DIR / p).is_file())


def report_digits(phrases: dict[str, Phrase]) -> None:
    with_digits = [p for p in phrases.values() if _DIGIT.search(p.text)]
    if with_digits:
        print(
            f"warning: {len(with_digits)} string(s) contain digits; piper's built-in Lithuanian "
            "phonemizer has no number expander, so espeak-ng reads them (case endings may be "
            "wrong). Write numbers as words:"
        )
        for p in with_digits:
            print(f"  {p.key}  {p.text!r}  ({p.source})")


def run_check(phrases: dict[str, Phrase]) -> int:
    index = load_index()
    missing = [p for p in phrases.values() if not is_up_to_date(p, index)]
    stale = sorted(set(index) - set(phrases))
    print(f"needed: {len(phrases)}  missing/outdated: {len(missing)}  unreferenced in index: {len(stale)}")
    for p in missing[:50]:
        print(f"  missing {p.key}  [{p.voice}] {p.text!r}  ({p.source})")
    return 1 if missing else 0


def run_render(phrases: dict[str, Phrase], force: bool, prune: bool) -> int:
    index = load_index()
    todo = [p for p in phrases.values() if force or not is_up_to_date(p, index)]
    skipped = len(phrases) - len(todo)
    needed_voices = {p.voice for p in todo}

    check_ffmpeg()
    ensure_voice()
    install_voice_license()
    ensure_supertonic_license()

    ingute = None
    reginute = None
    supertonic_tts = None
    supertonic_styles: dict[str, Any] = {}

    if DEFAULT_VOICE in needed_voices:
        ingute = load_piper_voice(CACHE_DIR / f"{VOICE_NAME}.onnx", PATCHED_CONFIG)
    if REGINUTE_VOICE in needed_voices:
        reg_model = ensure_reginute()
        reginute = load_piper_voice(reg_model, REGINUTE_PATCHED_CONFIG)
    if needed_voices & set(SUPERTONIC_STYLE_MAP):
        from supertonic import TTS  # pylint: disable=import-outside-toplevel

        supertonic_tts = TTS(auto_download=True)
        for vkey in needed_voices & set(SUPERTONIC_STYLE_MAP):
            style_name = SUPERTONIC_STYLE_MAP[vkey][0]
            supertonic_styles[vkey] = supertonic_tts.get_voice_style(voice_name=style_name)

    rendered = 0
    if todo:
        for i, phrase in enumerate(todo, 1):
            rel = clip_rel_path(phrase.key)
            if phrase.voice == DEFAULT_VOICE:
                assert ingute is not None
                audio, rate = synthesize_piper(ingute, phrase.text, LENGTH_SCALE, OUTPUT_GAIN_DB)
            elif phrase.voice == REGINUTE_VOICE:
                assert reginute is not None
                audio, rate = synthesize_piper(reginute, phrase.text, REGINUTE_LENGTH_SCALE, REGINUTE_GAIN_DB)
            elif phrase.voice in SUPERTONIC_STYLE_MAP:
                assert supertonic_tts is not None
                _, speed, gain_db = SUPERTONIC_STYLE_MAP[phrase.voice]
                audio, rate = synthesize_supertonic(
                    supertonic_tts, supertonic_styles[phrase.voice], phrase.text, speed, gain_db
                )
            else:
                raise SystemExit(f"unknown voice {phrase.voice!r}")
            encode_opus(audio, rate, AUDIO_DIR / rel)
            entry: dict[str, str] = {"f": rel, "t": phrase.text}
            if phrase.voice != DEFAULT_VOICE:
                entry["v"] = phrase.voice
            index[phrase.key] = entry
            rendered += 1
            if i % 20 == 0 or i == len(todo):
                print(f"  rendered {i}/{len(todo)}")

    # The index lists exactly the clips the current content needs.
    clips = {k: index[k] for k in phrases}
    referenced = {entry["f"] for entry in clips.values()}
    unreferenced = sorted(existing_clip_files() - referenced)
    pruned = 0
    if prune:
        for rel in unreferenced:
            (AUDIO_DIR / rel).unlink()
            pruned += 1
        for directory in sorted(CLIPS_DIR.glob("*"), reverse=True):
            if directory.is_dir() and not any(directory.iterdir()):
                directory.rmdir()
    elif unreferenced:
        print(f"note: {len(unreferenced)} unreferenced clip file(s) on disk; run with --prune")
    write_index(clips)

    size = total_size(referenced)
    by_voice: dict[str, int] = {}
    for p in phrases.values():
        by_voice[p.voice] = by_voice.get(p.voice, 0) + 1
    print(
        f"needed: {len(phrases)}  rendered: {rendered}  skipped: {skipped}  pruned: {pruned}  "
        f"total size: {size / 1_000_000:.2f} MB ({size} bytes)"
    )
    print(f"clips by voice: {dict(sorted(by_voice.items()))}")
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--force", action="store_true", help="re-render every clip")
    mode.add_argument("--check", action="store_true", help="render nothing; exit 1 if a clip is missing")
    parser.add_argument("--prune", action="store_true", help="delete clips no longer referenced")
    args = parser.parse_args(argv)

    phrases = collect_phrases()
    report_digits(phrases)
    if args.check:
        return run_check(phrases)
    return run_render(phrases, force=args.force, prune=args.prune)


if __name__ == "__main__":
    sys.exit(main())
