#!/usr/bin/env python3
"""Validate Kalbukas curriculum JSON (SPEC.md §3).

Usage:
  python3 tools/content/validate.py               # full check, sha256 must match manifest
  python3 tools/content/validate.py --skip-sha    # ignore sha256 (while editing content)
  python3 tools/content/validate.py --fix-manifest  # rewrite sha256 + versions in manifest.json
Exit code 0 = no errors (warnings allowed).
"""
import hashlib
import json
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CUR = ROOT / "app" / "src" / "main" / "assets" / "curriculum"

CASES = {"NOM", "GEN", "DAT", "ACC", "INS", "LOC", "VOC"}
POS = {"NOUN", "VERB", "ADJ", "ADV", "PRON", "NUM", "PREP", "CONJ", "PART", "INTJ", "PUNCT"}
NUMS = {"SG", "PL"}
GENDERS = {"M", "F"}
TENSES = {"PRES", "PAST", "PAST_FREQ", "FUT"}
PERSONS = {"1", "2", "3"}
MOODS = {"IND", "COND", "IMP"}
SITUATIONS = {"CAFE", "SHOP", "TRANSPORT", "DOCTOR", "MEETING", "CITY", "HOME"}
LEVELS = {"A1", "A2", "B1"}
EX_TYPES = {"word_bank", "translate", "cloze", "listen", "match_pairs", "dialogue_choice", "shadowing"}
STRESS_MARKS = {"\u0300", "\u0301", "\u0303"}
LT_LETTERS = set("aąbcčdeęėfghiįyjklmnoprsštuųūvzž")

errors = []
warnings = []


def err(where, msg):
    errors.append(f"ERROR {where}: {msg}")


def warn(where, msg):
    warnings.append(f"warn  {where}: {msg}")


def strip_stress(s):
    d = unicodedata.normalize("NFD", s)
    return unicodedata.normalize("NFC", "".join(c for c in d if c not in STRESS_MARKS))


def walk_strings(obj, path, fn):
    if isinstance(obj, str):
        fn(obj, path)
    elif isinstance(obj, list):
        for i, v in enumerate(obj):
            walk_strings(v, f"{path}[{i}]", fn)
    elif isinstance(obj, dict):
        for k, v in obj.items():
            walk_strings(v, f"{path}.{k}", fn)


def check_nfc(obj, where):
    def fn(s, p):
        if unicodedata.normalize("NFC", s) != s:
            err(where + p, f"string is not NFC: {s!r}")
        if "  " in s:
            warn(where + p, f"double space: {s!r}")
        if s != s.strip() and s.strip() != "":
            err(where + p, f"leading/trailing whitespace: {s!r}")
    walk_strings(obj, "", fn)


def req(d, key, where, typ=None):
    if key not in d:
        err(where, f"missing field '{key}'")
        return None
    v = d[key]
    if typ is not None and not isinstance(v, typ):
        err(where, f"field '{key}' must be {typ.__name__ if isinstance(typ, type) else typ}")
        return None
    if isinstance(v, (str, list)) and len(v) == 0:
        err(where, f"field '{key}' is empty")
    return v


def load(path):
    try:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    except Exception as e:  # noqa: BLE001
        err(str(path.relative_to(ROOT)), f"cannot parse JSON: {e}")
        return None


all_ids = {}
vocab_ids = {}


def register_id(i, where):
    if not isinstance(i, str) or not i:
        err(where, "missing id")
        return
    if not all(c.isascii() and (c.isalnum() or c in "._-") for c in i):
        err(where, f"id must be ASCII [a-z0-9._-]: {i!r}")
    if i in all_ids:
        err(where, f"duplicate id {i!r} (also in {all_ids[i]})")
    all_ids[i] = where


def check_stress(item, where):
    if "ltStress" in item:
        if strip_stress(item["ltStress"]) != item.get("lt"):
            err(where, f"ltStress {item['ltStress']!r} without stress marks != lt {item.get('lt')!r}")


def check_morph(tok, where):
    for key, allowed in (("pos", POS), ("case", CASES), ("num", NUMS), ("gender", GENDERS),
                         ("tense", TENSES), ("person", PERSONS), ("mood", MOODS)):
        if key in tok and tok[key] not in allowed:
            err(where, f"{key}={tok[key]!r} not in {sorted(allowed)}")


def check_vocab(v, where, unit_id):
    register_id(v.get("id"), where)
    req(v, "lt", where, str)
    req(v, "ru", where, str)
    check_stress(v, where)
    check_morph(v, where)
    vid = v.get("id")
    if vid:
        if not (vid.startswith("v.") or vid.startswith("p.")):
            err(where, "vocab id must start with 'v.' (word) or 'p.' (phrase)")
        vocab_ids[vid] = unit_id
    forms = v.get("forms", {})
    if not isinstance(forms, dict):
        err(where, "forms must be an object")
    ex = v.get("example")
    if ex is not None:
        req(ex, "lt", where + ".example", str)
        req(ex, "ru", where + ".example", str)
        for h in ex.get("highlight", []):
            if h not in ex.get("lt", ""):
                err(where + ".example", f"highlight {h!r} not found in example")
    elif vid and vid.startswith("v."):
        warn(where, "word without example (FSRS cards need context)")


# Price answers (SPEC.md §3.4): after "kainuoti" the norm is Galininkas ("kainuoja penkis eurus").
# A short verbless answer ("Penkis eurus.") must also accept the colloquial Vardininkas ("Penki eurai.").
PRICE_ACC_TO_NOM = {
    "vieną eurą": "vienas euras", "du eurus": "du eurai", "tris eurus": "trys eurai",
    "keturis eurus": "keturi eurai", "penkis eurus": "penki eurai", "šešis eurus": "šeši eurai",
    "septynis eurus": "septyni eurai", "aštuonis eurus": "aštuoni eurai", "devynis eurus": "devyni eurai",
    "šimtą eurų": "šimtas eurų",
}


def price_core(answer):
    return " ".join(answer.lower().strip(" .!?").split())


def check_price_answers(answers, where):
    cores = {price_core(a) for a in answers}
    for core in sorted(cores):
        nom = PRICE_ACC_TO_NOM.get(core)
        if nom and nom not in cores:
            err(where, f"short price answer {core!r} must also accept {nom!r} (no kainuoti in the answer)")


def check_exercise(e, where):
    register_id(e.get("id"), where)
    t = e.get("type")
    if t not in EX_TYPES:
        err(where, f"unknown exercise type {t!r}")
        return
    refs = e.get("vocabRefs", [])
    if not isinstance(refs, list):
        err(where, "vocabRefs must be a list")
        refs = []
    if t in ("word_bank", "translate"):
        if e.get("direction") not in ("LT_RU", "RU_LT"):
            err(where, "direction must be LT_RU or RU_LT")
        req(e, "prompt", where, str)
    if t == "word_bank":
        ans = req(e, "answer", where, list)
        alts = e.get("acceptedAlternatives", [])
        distr = e.get("distractors", [])
        if ans:
            check_price_answers([" ".join(ans)] + [" ".join(a) for a in alts], where)
            pool = set(ans) | set(distr)
            for alt in alts:
                missing = [w for w in alt if w not in pool]
                if missing:
                    err(where, f"acceptedAlternatives uses words not in the bank: {missing}")
            overlap = set(ans) & set(distr)
            if overlap:
                err(where, f"distractors overlap answer: {sorted(overlap)}")
    elif t == "translate":
        check_price_answers(req(e, "accepted", where, list) or [], where)
    elif t == "cloze":
        lt = req(e, "lt", where, str) or ""
        if lt.count("___") != 1:
            err(where, "cloze 'lt' must contain exactly one '___'")
        req(e, "ru", where, str)
        acc = req(e, "accepted", where, list) or []
        opts = e.get("options")
        if opts is not None:
            if not any(a in opts for a in acc):
                err(where, "no accepted answer among options")
            if len(set(opts)) != len(opts):
                err(where, "duplicate options")
        tag = e.get("grammarTag")
        if tag and tag.split(".")[0] not in CASES | TENSES | {"VERB", "NUM", "ADJ", "PRON"}:
            warn(where, f"unusual grammarTag {tag!r}")
    elif t == "listen":
        if e.get("mode") not in ("assemble", "type"):
            err(where, "listen mode must be 'assemble' or 'type'")
        req(e, "lt", where, str)
        req(e, "ru", where, str)
        acc = req(e, "accepted", where, list) or []
        check_price_answers(acc, where)
        if e.get("lt") and e.get("lt") not in acc:
            err(where, "listen: 'lt' must be one of 'accepted'")
    elif t == "match_pairs":
        if e.get("kind") != "LT_RU":
            err(where, "match_pairs kind must be LT_RU")
        pairs = req(e, "pairs", where, list) or []
        if not 3 <= len(pairs) <= 5:
            err(where, "match_pairs needs 3..5 pairs")
        lefts = [p[0] for p in pairs if isinstance(p, list) and len(p) == 2]
        rights = [p[1] for p in pairs if isinstance(p, list) and len(p) == 2]
        if len(lefts) != len(pairs):
            err(where, "each pair must be [left, right]")
        if len(set(lefts)) != len(lefts) or len(set(rights)) != len(rights):
            err(where, "match_pairs sides must be unique")
    elif t == "dialogue_choice":
        if e.get("situation") not in SITUATIONS:
            err(where, f"situation must be one of {sorted(SITUATIONS)}")
        for c in req(e, "context", where, list) or []:
            req(c, "lt", where + ".context", str)
            req(c, "ru", where + ".context", str)
        opts = req(e, "options", where, list) or []
        if sum(1 for o in opts if o.get("correct")) != 1:
            err(where, "dialogue_choice needs exactly one correct option")
        for o in opts:
            if not o.get("correct") and not o.get("why"):
                warn(where, f"wrong option without 'why': {o.get('lt')!r}")
    elif t == "shadowing":
        req(e, "lt", where, str)
        req(e, "ru", where, str)
    return refs


def check_unit(path, expected_id):
    rel = str(path.relative_to(ROOT))
    u = load(path)
    if u is None:
        return None
    check_nfc(u, rel)
    if u.get("id") != expected_id:
        err(rel, f"id {u.get('id')!r} != manifest id {expected_id!r}")
    register_id(u.get("id"), rel)
    if u.get("level") not in LEVELS:
        err(rel, "level must be A1/A2/B1")
    if "standalone" in u and not isinstance(u["standalone"], bool):
        err(rel, "field 'standalone' must be bool")
    for k in ("title", "titleRu", "icon"):
        req(u, k, rel, str)
    cs = req(u, "cheatSheet", rel, dict) or {}
    register_id(cs.get("id"), rel + ".cheatSheet")
    pages = cs.get("pages", [])
    if not 2 <= len(pages) <= 4:
        warn(rel, f"cheat sheet has {len(pages)} pages (expected 2-4)")
    for pi, pg in enumerate(pages):
        pw = f"{rel}.cheatSheet.pages[{pi}]"
        req(pg, "title", pw, str)
        if "lessonIds" in pg:
            lids = pg["lessonIds"]
            if not isinstance(lids, list) or not lids or not all(isinstance(x, str) for x in lids):
                err(pw, "lessonIds must be a non-empty list of lesson id strings")
        for bi, b in enumerate(pg.get("blocks", [])):
            bw = f"{rel}.cheatSheet.pages[{pi}].blocks[{bi}]"
            if b.get("type") not in ("text", "table", "example", "tip"):
                err(bw, f"unknown block type {b.get('type')!r}")
            if b.get("type") == "table":
                if "case" in b and b["case"] not in CASES:
                    err(bw, f"bad case {b['case']!r}")
                width = len(b.get("header", []))
                for r in b.get("rows", []):
                    if len(r) != width:
                        err(bw, f"row width {len(r)} != header width {width}")
            if b.get("type") == "example":
                for h in b.get("highlight", []):
                    if h not in b.get("lt", ""):
                        err(bw, f"highlight {h!r} not in example")
    for i, v in enumerate(u.get("vocabulary", [])):
        check_vocab(v, f"{rel}.vocabulary[{i}]({v.get('id')})", u.get("id"))
    return u


def check_unit_refs(u, rel):
    lessons = u.get("lessons", [])
    if len(lessons) != 4:
        warn(rel, f"{len(lessons)} lessons (expected 4)")
    for li, l in enumerate(lessons):
        lw = f"{rel}.lessons[{li}]({l.get('id')})"
        register_id(l.get("id"), lw)
        if not str(l.get("id", "")).startswith(u.get("id", "?") + "."):
            err(lw, "lesson id must be prefixed with unit id")
        req(l, "title", lw, str)
        req(l, "titleRu", lw, str)
        exs = l.get("exercises", [])
        if not 8 <= len(exs) <= 12:
            err(lw, f"{len(exs)} exercises (expected 8-12)")
        types = set()
        counts = {}
        for ei, e in enumerate(exs):
            ew = f"{lw}.exercises[{ei}]({e.get('id')})"
            if not str(e.get("id", "")).startswith(str(l.get("id")) + "."):
                err(ew, "exercise id must be prefixed with lesson id")
            refs = check_exercise(e, ew) or []
            types.add(e.get("type"))
            for r in refs:
                if r not in vocab_ids:
                    err(ew, f"unknown vocabRef {r!r}")
                counts[r] = counts.get(r, 0) + 1
        if len(types) < 3:
            err(lw, f"only {len(types)} exercise types (need >= 3)")
        for nv in l.get("newVocab", []):
            if nv not in vocab_ids:
                err(lw, f"unknown newVocab {nv!r}")
            elif counts.get(nv, 0) < 2:
                warn(lw, f"new vocab {nv!r} practised {counts.get(nv, 0)}x (want >= 2)")
    unit_lesson_ids = {l.get("id") for l in lessons if l.get("id")}
    pages = (u.get("cheatSheet") or {}).get("pages", [])
    covered_lessons = set()
    has_any_lesson_ids = False
    for pi, pg in enumerate(pages):
        lids = pg.get("lessonIds")
        if isinstance(lids, list):
            has_any_lesson_ids = True
            pw = f"{rel}.cheatSheet.pages[{pi}]"
            for lid in lids:
                if lid not in unit_lesson_ids:
                    err(pw, f"unknown lessonId {lid!r} for unit {u.get('id')!r}")
                else:
                    covered_lessons.add(lid)
    if has_any_lesson_ids:
        uncovered = sorted(unit_lesson_ids - covered_lessons)
        if uncovered:
            warn(rel, f"lessons without mapped cheatSheet page: {uncovered}")


def join_tokens(tokens):
    out = ""
    for i, t in enumerate(tokens):
        glue = t.get("glue", t.get("pos") == "PUNCT")
        if i > 0 and not glue:
            out += " "
        out += t.get("t", "")
    return out


def check_story(path, expected_id):
    rel = str(path.relative_to(ROOT))
    s = load(path)
    if s is None:
        return
    check_nfc(s, rel)
    if s.get("id") != expected_id:
        err(rel, f"id {s.get('id')!r} != manifest id {expected_id!r}")
    register_id(s.get("id"), rel)
    if s.get("level") not in LEVELS:
        err(rel, "level must be A1/A2/B1")
    for k in ("title", "titleRu"):
        req(s, k, rel, str)
    lines = req(s, "lines", rel, list) or []
    if len(lines) < 8:
        warn(rel, f"only {len(lines)} lines")
    for li, ln in enumerate(lines):
        lw = f"{rel}.lines[{li}]({ln.get('id')})"
        register_id(ln.get("id"), lw)
        req(ln, "speaker", lw, str)
        req(ln, "lt", lw, str)
        req(ln, "ru", lw, str)
        toks = req(ln, "tokens", lw, list) or []
        joined = join_tokens(toks)
        if joined != ln.get("lt"):
            err(lw, f"tokens join to {joined!r} != lt {ln.get('lt')!r}")
        for ti, t in enumerate(toks):
            tw = f"{lw}.tokens[{ti}]({t.get('t')})"
            check_morph(t, tw)
            if "pos" not in t:
                err(tw, "token without pos")
            if t.get("pos") != "PUNCT":
                if not t.get("lemma"):
                    err(tw, "word token without lemma")
                if not t.get("ru"):
                    err(tw, "word token without ru")
            if t.get("pos") == "NOUN" and "case" not in t:
                err(tw, "noun token without case")
            if "vocabRef" in t and t["vocabRef"] not in vocab_ids:
                err(tw, f"unknown vocabRef {t['vocabRef']!r}")
    qs = req(s, "questions", rel, list) or []
    if not 5 <= len(qs) <= 8:
        err(rel, f"{len(qs)} questions (expected 5-8)")
    for qi, q in enumerate(qs):
        qw = f"{rel}.questions[{qi}]"
        register_id(q.get("id"), qw)
        opts = req(q, "options", qw, list) or []
        ci = q.get("correctIndex")
        if not isinstance(ci, int) or not 0 <= ci < len(opts):
            err(qw, "correctIndex out of range")


def check_cases(path):
    rel = str(path.relative_to(ROOT))
    c = load(path)
    if c is None:
        return
    check_nfc(c, rel)
    codes = [x.get("code") for x in c.get("cases", [])]
    if set(codes) != CASES or len(codes) != 7:
        err(rel, f"cases must list all 7 codes exactly once, got {codes}")
    for x in c.get("cases", []):
        for k in ("name", "nameRu"):
            req(x, k, f"{rel}.{x.get('code')}", str)
        req(x, "endings", f"{rel}.{x.get('code')}", list)


def check_drills(path):
    rel = str(path.relative_to(ROOT))
    d = load(path)
    if d is None:
        return
    check_nfc(d, rel)
    drills = d.get("drills", [])
    per_case = {}
    for i, x in enumerate(drills):
        w = f"{rel}.drills[{i}]({x.get('id')})"
        register_id(x.get("id"), w)
        if x.get("case") not in CASES:
            err(w, f"bad case {x.get('case')!r}")
        per_case[x.get("case")] = per_case.get(x.get("case"), 0) + 1
        if str(x.get("lt", "")).count("___") != 1:
            err(w, "drill 'lt' must contain exactly one '___'")
        acc = req(x, "accepted", w, list) or []
        opts = x.get("options", [])
        if opts and not any(a in opts for a in acc):
            err(w, "no accepted answer among options")
        if len(set(opts)) != len(opts):
            err(w, "duplicate options")
        req(x, "lemma", w, str)
        req(x, "ru", w, str)
        if x.get("level") not in LEVELS:
            err(w, "level must be A1/A2/B1")
    if len(drills) < 30:
        err(rel, f"only {len(drills)} drills (need >= 30)")
    for case in CASES:
        if per_case.get(case, 0) < 3:
            warn(rel, f"case {case} has {per_case.get(case, 0)} drills (want >= 3)")


def check_gamification(gid, path):
    rel = str(path.relative_to(ROOT))
    g = load(path)
    if g is None:
        return
    check_nfc(g, rel)
    if gid == "bots":
        pool = g.get("namePool", [])
        if len(pool) < 15:
            err(rel, "namePool needs >= 15 bots")
        for b in pool:
            register_id(b.get("id"), rel + ".namePool")
        if len({b.get("name") for b in pool}) != len(pool):
            err(rel, "duplicate bot names")
        arch = g.get("archetypes", {})
        if set(arch) != {"SPRINTER", "STEADY", "NIGHT_OWL", "WEEKEND_WARRIOR", "RIVAL"}:
            err(rel, f"archetypes must be the 5 from SPEC, got {sorted(arch)}")
        for name, a in arch.items():
            if len(a.get("hourWeights", [])) != 24:
                err(f"{rel}.{name}", "hourWeights needs 24 numbers")
            if len(a.get("weekdayFactor", [])) != 7:
                err(f"{rel}.{name}", "weekdayFactor needs 7 numbers")
            if not a.get("sessionXp"):
                err(f"{rel}.{name}", "sessionXp is empty")
        comp = g.get("groupComposition", {})
        if sum(comp.values()) != 15 or set(comp) != set(arch):
            err(rel, "groupComposition must cover all archetypes and sum to 15")
    elif gid == "leagues":
        ls = g.get("leagues", [])
        if [x.get("tier") for x in ls] != [1, 2, 3, 4, 5, 6]:
            err(rel, "leagues must be tiers 1..6 in order")
        for x in ls:
            lo, hi = x.get("botDailyXp", [0, 0])
            if not 0 < lo < hi:
                err(rel, f"bad botDailyXp for {x.get('id')}")
    elif gid == "achievements":
        a = g.get("achievements", [])
        if len(a) < 12:
            err(rel, "need >= 12 achievements")
        for x in a:
            register_id(x.get("id"), rel)
            t = x.get("tiers", [])
            if len(t) != 3 or not t[0] < t[1] < t[2]:
                err(rel, f"{x.get('id')}: tiers must be 3 ascending numbers")
            if len(x.get("rewardGintarai", [])) != 3:
                err(rel, f"{x.get('id')}: rewardGintarai must have 3 numbers")
    elif gid == "quests":
        for x in g.get("templates", []):
            register_id(x.get("id"), rel)
            if x.get("difficulty") not in ("EASY", "MEDIUM", "HARD"):
                err(rel, f"{x.get('id')}: bad difficulty")
        diffs = {x.get("difficulty") for x in g.get("templates", [])}
        if diffs != {"EASY", "MEDIUM", "HARD"}:
            err(rel, "quest templates must cover EASY, MEDIUM and HARD")
    elif gid == "shop":
        for x in g.get("items", []):
            register_id(x.get("id"), rel)
            if not isinstance(x.get("price"), int) or x["price"] <= 0:
                err(rel, f"{x.get('id')}: price must be a positive int")


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main(argv):
    skip_sha = "--skip-sha" in argv or "--fix-manifest" in argv
    fix = "--fix-manifest" in argv
    mpath = CUR / "manifest.json"
    manifest = load(mpath)
    if manifest is None:
        return report()
    sections = ("modules", "stories", "grammar", "gamification")
    units = []
    for sec in sections:
        for entry in manifest.get(sec, []):
            f = CUR / entry["file"]
            where = f"manifest.{sec}.{entry['id']}"
            if not f.exists():
                err(where, f"file {entry['file']} does not exist")
                continue
            data = load(f)
            if data is not None:
                fv = data.get("version")
                if fv != entry.get("version"):
                    if fix:
                        entry["version"] = fv
                    else:
                        err(where, f"manifest version {entry.get('version')} != file version {fv}")
            digest = sha256(f)
            if fix:
                entry["sha256"] = digest
            elif not skip_sha and entry.get("sha256") != digest:
                err(where, "sha256 mismatch (run with --fix-manifest)")
            if sec == "modules":
                u = check_unit(f, entry["id"])
                if u:
                    units.append((u, str(f.relative_to(ROOT))))
    for u, rel in units:
        check_unit_refs(u, rel)
    for entry in manifest.get("stories", []):
        f = CUR / entry["file"]
        if f.exists():
            check_story(f, entry["id"])
    for entry in manifest.get("grammar", []):
        f = CUR / entry["file"]
        if f.exists():
            (check_cases if entry["id"] == "cases" else check_drills)(f)
    for entry in manifest.get("gamification", []):
        f = CUR / entry["file"]
        if f.exists():
            check_gamification(entry["id"], f)
    listed = {(CUR / e["file"]).resolve() for sec in sections for e in manifest.get(sec, [])}
    for f in CUR.rglob("*.json"):
        if f.name != "manifest.json" and f.resolve() not in listed:
            err(str(f.relative_to(ROOT)), "file is not listed in manifest.json")
    if fix and not errors:
        mpath.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print("manifest.json updated")
    # stats
    per_unit = {}
    for vid, uid in vocab_ids.items():
        per_unit[uid] = per_unit.get(uid, 0) + 1
    print("vocabulary per unit:", dict(sorted(per_unit.items())))
    return report()


def report():
    for w in warnings:
        print(w)
    for e in errors:
        print(e)
    print(f"\n{len(errors)} error(s), {len(warnings)} warning(s)")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
