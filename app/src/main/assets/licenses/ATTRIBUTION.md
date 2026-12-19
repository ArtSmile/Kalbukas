# Voice and language data / Голос и языковые данные

**The Lithuanian voice in this app is AI-synthesised speech, not a human recording.**
**Литовский голос в приложении синтезирован ИИ — это не запись живого человека.**

All bundled Lithuanian audio clips (`assets/audio/`) were generated offline, before the app was
built, with the voice below. The voice model itself is not part of the app.

## Voice

- **Ingutė (`lt_LT-ingute-medium`), Robertas & Claude, grown from Reginutė.**
  https://huggingface.co/RobertasTa/lt_LT-ingute-medium (revision
  `147be51ddaed8514f36d0d71e5e304693d60b3a9`).
  Licence: NewGenLTU Open RAIL-D License 1.0 — full text in `LICENSE-VOICE`. Its use-based
  restrictions (Attachment A) apply to every use of the voice and of the audio it produced.

## Upstream works

- **Reginutė** (`lt_LT-reginute1-medium`), the model Ingutė was fine-tuned from —
  https://huggingface.co/RobertasTa/lt_LT-reginute1-medium — licensed under
  CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/).
- **LIEPA corpus** (2013–2015) — Vilnius University, with the Institute of the Lithuanian
  Language, the Lithuanian University of Educational Sciences and Šiauliai University;
  published as `meldynamics/liepa-tts` — licensed under CC BY 4.0.
- **Stress (pitch accent) dictionary** used to phonemize the text, derived from
  `svogunas/g2p-lt-lexicon` by Arūnas Smaliukas (https://github.com/svogunas/g2p-lt-lexicon)
  and from the LIEPA annotations — licensed under CC BY 4.0. Changes: the sources were merged
  and re-encoded as (word, vowel group, accent mark) with manual corrections.

## Tools (build time only, not distributed with the app)

- Piper TTS (`piper-tts` 1.9.2, GPL-3.0-or-later) with its built-in Lithuanian phonemizer and
  espeak-ng; Opus encoding with ffmpeg/libopus.
