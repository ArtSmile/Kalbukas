# Voice and language data / Голоса и языковые данные

**The Lithuanian voices in this app are AI-synthesised speech, not human recordings.**
**Литовские голоса в приложении синтезированы ИИ — это не записи живых людей.**

All bundled Lithuanian audio clips (`assets/audio/`) were generated offline, before the app was
built, with the voices below. The voice models themselves are not part of the app.

## Voices

- **Ingutė (`lt_LT-ingute-medium`), Robertas & Claude, grown from Reginutė.**
  Default voice for lessons, vocabulary, flashcards, tapped words, and Rūta in stories.
  https://huggingface.co/RobertasTa/lt_LT-ingute-medium (revision
  `147be51ddaed8514f36d0d71e5e304693d60b3a9`).
  Licence: NewGenLTU Open RAIL-D License 1.0 — full text in `LICENSE-VOICE`. Its use-based
  restrictions (Attachment A) apply to every use of the voice and of the audio it produced.

- **Reginutė (`lt_LT-reginute1-medium`), Robertas Tarasevičius.**
  Dialogue voice for Padavėja, Pardavėja, and Praeivė in stories.
  https://huggingface.co/RobertasTa/lt_LT-reginute1-medium (revision
  `c87b150528bb396338952d12947065eb8e1663c8`).
  Licence: CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/).

- **Supertonic 3 (`Supertone/supertonic-3`), preset voices `M2` and `M3`.**
  Male voices for story narration (`Pasakotojas` — `M2`) and the tourist role (`Turistas` — `M3`).
  https://huggingface.co/Supertone/supertonic-3 (revision
  `3cadd1ee6394adea1bd021217a0e650ede09a323`).
  Licence: BigScience Open RAIL-M License — full text in `LICENSE-SUPERTONIC`. Its use-based
  restrictions apply to every use of the model and of the audio it produced.

## Upstream works

- **LIEPA corpus** (2013–2015) — Vilnius University, with the Institute of the Lithuanian
  Language, the Lithuanian University of Educational Sciences and Šiauliai University;
  published as `meldynamics/liepa-tts` — licensed under CC BY 4.0.
- **Stress (pitch accent) dictionary** used to phonemize the text for Piper voices, derived from
  `svogunas/g2p-lt-lexicon` by Arūnas Smaliukas (https://github.com/svogunas/g2p-lt-lexicon)
  and from the LIEPA annotations — licensed under CC BY 4.0. Changes: the sources were merged
  and re-encoded as (word, vowel group, accent mark) with manual corrections.

## Tools (build time only, not distributed with the app)

- Piper TTS (`piper-tts` 1.9.2, GPL-3.0-or-later) with its built-in Lithuanian phonemizer and
  espeak-ng; Supertonic 3 Python SDK (`supertonic` 1.3.1); Opus encoding with ffmpeg/libopus.

## Fonts (Modern theme)

- **Playfair Display** (variable font) — The Playfair Display Project Authors
  (https://github.com/google/fonts/tree/main/ofl/playfairdisplay).
  Licence: SIL Open Font License 1.1 (OFL-1.1).
- **Onest** (variable font) — The Onest Project Authors
  (https://github.com/simpals/onest).
  Licence: SIL Open Font License 1.1 (OFL-1.1).
