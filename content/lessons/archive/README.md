# Archived lessons

Files here are not built into the app. They stay for their wording, examples and clip ids, which a
later unit may reuse. Each set below records why it left, so the question is not reopened.

## Reading units of the Wikibooks and Noorani order (`en/letters`, `bn/letters`)

Nine units written on 2026-10-22 and 2026-10-23: ba ta tha, letters by name, short vowels, tanween,
small long vowels, madd and leen, sukoon, shaddah, a whole ayah. They followed the Wikibooks
*Arabic* alphabet pages and the Noorani Qaida's order.

Decision (maintainer, 2026-11-10): the Reading track is the eleven units built on 2026-11-08 from
the Averroes Qaida, `letters` orders 1 to 11. These nine were renumbered to orders 12 to 20 on that
day instead of being removed, so the app showed them after unit 11 as if they were the course's
continuation. They are archived, not deleted, and do not come back: the Averroes plan continues
with Tajweed units (makharij review, the word Allah, kinds of madd, noon and meem sakin, heavy
and light raa, stopping and starting, stop signs), to be written as new files.

Progress made in these units is not carried over to the Averroes units, because the material and
the order differ. `LegacyLessonProgress` no longer maps their ids.

## Tajweed units 11 to 19 (`en/tajweed`, `bn/tajweed`)

Nine units in the order of *Tajweed Made Easy*: where letters are made, heavy and light letters,
noon saakin and tanween, meem saakin, the nasal sound, echo letters, long vowels held longer,
stopping and starting, and stop signs. Decision (maintainer, 2026-11-10): they were replaced by
Tajweed units 12 to 18, written from the Tajweed part of the Averroes Qaida, and they do not come
back. The English and Bangla files both moved here; the Bangla folder `bn/tajweed` is empty until
the new units are translated.

The new units cover the old ones as follows. Old 11 is covered by Reading unit 2 and new 12. Old 12
is covered by new 13 and new 16. Old 13 and old 14 are covered by new 15. Old 15 and old 16 are
covered by Reading units 11 and 9, so no new Tajweed unit replaces them. Old 17 is covered by new
14. Old 18 and old 19 are carried over as new 17 and new 18.

`LegacyLessonProgress` maps the old ids to the new units: a new unit counts as done when every old
unit it replaces was done, so a learner who finished old 13 and 14 has new 15 done. Old 15 and old
16 have no new unit and their progress is not carried over.

## Basics and old grammar (`en/basics`, `bn/basics`, `en/grammar`, `bn/grammar`)

The basics were four short lessons before the first word: reading direction, three-letter roots,
the definite article and attached words. The old grammar was thirteen lessons, each placed after
the set of words that brought its point, from pronoun endings to questions.

Decision (maintainer, 2026-11-10): both sets were replaced by one grammar course of 18 lessons in a
fixed order. Every term is taught before the lesson uses it, and the Arabic grammar terms (ism,
fi'l, harf and their forms) are taught by name. Reading direction moved to the Reading track, so
no grammar lesson replaces it.

Which new lesson covers each old one:

- Basics 2, 3 and 4 are covered by new 13, 2 and 3.
- Old grammar 03 (pronoun endings) by new 07; 04 (noun, verb and particle) by new 01; 05 (he, she
  and they) by new 06; 06 (this and that) and 07 (who and what) by new 08; 08 (in, on and from) by
  new 09; 09 (past tense) by new 14; 10 (present tense) by new 15; 11 (commands) by new 16; 12 (not
  and never) by new 17; 13 (one, two and many) by new 05; 14 (masculine and feminine) by new 04; 15
  (questions) by new 18.
- Basics 1 (reading direction) has no successor in the grammar course. New 10, 11 and 12 replace no
  old lesson.

`LegacyLessonProgress` maps the old ids to the new lessons that cover them: a new lesson counts as
done when every old lesson it covers was done, and new 10, 11 and 12 are never marked done from old
progress. The grammar cards of the old lessons stop coming up, because their lessons are gone.

## The eighteen grammar lessons (`en/grammar-18-lessons`, `bn/grammar-18-lessons`)

One grammar course of 18 longer lessons, written on 2026-11-10, each placed after a word that brought
its subject.

Decision (maintainer, 2026-12-30): grammar is taught within the words, so the lessons were split into
45 small rules, each placed after a set of ten words. Nothing taught was left out. Four statements
were corrected on the way: a double vowel does not always mean "a" (names carry it too), li with al
is not always written as in li-llāhi, maʿa is a naming word and not a ḥarf jarr, and "when" is asked
with "how" and "where".

Which rules cover each lesson is listed in `GrammarRuleSources.kt`, which also carries the progress
over. Six rules are new and replace no lesson: does not; one word, three endings; who the action
falls on; was; what, and that which; done, without saying by whom.
