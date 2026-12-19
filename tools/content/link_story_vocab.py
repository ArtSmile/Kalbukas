#!/usr/bin/env python3
"""Fill `vocabRef` in story tokens whose lemma matches a unit vocabulary item (SPEC.md §3.5).

Run after adding vocabulary or stories, then `validate.py --fix-manifest`.
Existing vocabRef values are kept; tokens without a matching word stay unlinked
(the app creates a user card for them on "Добавить в FSRS").
"""
import json
from pathlib import Path

CUR = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets" / "curriculum"


def main():
    manifest = json.loads((CUR / "manifest.json").read_text(encoding="utf-8"))
    by_lemma = {}
    for entry in manifest["modules"]:
        unit = json.loads((CUR / entry["file"]).read_text(encoding="utf-8"))
        for v in unit.get("vocabulary", []):
            if v["id"].startswith("v."):  # single words only; phrases are not lemmas
                by_lemma.setdefault(v["lt"].lower(), v["id"])
    for entry in manifest["stories"]:
        path = CUR / entry["file"]
        story = json.loads(path.read_text(encoding="utf-8"))
        linked = total = 0
        for line in story["lines"]:
            for tok in line["tokens"]:
                if tok.get("pos") == "PUNCT":
                    continue
                total += 1
                ref = tok.get("vocabRef") or by_lemma.get(str(tok.get("lemma", "")).lower())
                if ref:
                    tok["vocabRef"] = ref
                    linked += 1
        path.write_text(json.dumps(story, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"{entry['id']}: {linked}/{total} word tokens linked to vocabulary")


if __name__ == "__main__":
    main()
