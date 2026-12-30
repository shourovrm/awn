# Awn lessons

These files are the lessons of the Learn tab. The app is built from them: `tools/build_learn_content.py` reads this folder and writes the lesson data that ships in the APK. English is the source text; other languages translate it.

## Licence

The lesson text in this folder is licensed under Creative Commons Attribution-ShareAlike 4.0 (CC BY-SA 4.0), https://creativecommons.org/licenses/by-sa/4.0/. Reuse needs a credit to Awn and the same licence for the result. The Quran words and ayahs that the lessons point to are not part of this licence; the app draws them from its own Quran text.

## Layout

```
content/lessons/<language>/<course>/NN-slug.md
```

- `<language>`: `en`, `bn`. A lesson has the same file name and the same `id` in every language.
- `<course>`: `grammar` (45 small rules in eight parts and one fixed order: a rule is due when the rule before it is done and the user has met as many sets of ten words as its `after_set` says), `letters` (the Reading track: parts 1 to 11 in the order of the Averroes Qaida, each split into short lessons; part 1 is split so far, from the letters to shaddah and ghunnah), `tajweed` (the Tajweed track: the rules of reciting, units 12 to 18).
- `NN`: the order in the course; grammar rules have no number in the file name, and `part` and `order` place them; in Reading the part, and `NN-NN` the part and the lesson once a part is split. A gap is allowed; the course runs in `order`.
- `archive/<language>/<course>/`: lessons taken out of the app, kept for their text and clip ids. The build does not read them. `archive/README.md` says what each set was and why it left; do not move a file back without reading it.

## File format

A file starts with YAML front matter between `---` lines, then the body.

| Key | Meaning |
|---|---|
| `id` | the course, a hyphen and the file name without `.md` (`letters-03-short-vowels`), the same in every language |
| `title` | the title on the path and above the first screen |
| `part` | the number of the part the lesson belongs to: a part of the Qaida in Reading, a group of rules in Grammar |
| `part_title` | the name of a part that has several lessons, the same in each of them; a part of one lesson takes the lesson's title |
| `order` | the position in the course, or in the part when the lesson has one |
| `appears_after` | when the lesson comes, in words, for a reviewer |
| `after_set` | grammar rules only: how many sets of ten words the user has met before the rule comes |
| `reference` | the source the lesson follows, with a link |
| `licence` | the licence of the source and of the text |
| `examples` | every word key (`surah:ayah:word`) and ayah key (`surah:ayah`) the body uses |
| `reviewed_by` | the reviewer's name once the file is checked, else empty |
| `version` | the date of the last change |
| `translated_from`, `source_version`, `translation_reviewed_by` | translations only |

The body is a list of screens. Each screen starts with a heading and holds paragraphs separated by blank lines.

- `## Screen N: Title` is a reading screen.
- `## Check: Title` is a question after the reading screens, and `## Answer: Title` is the explanation shown once the user has answered. A lesson may end with several Check and Answer pairs; nothing else may follow them. A check has `question:`, an optional `ayah:` (shown with the words around it), an optional `highlight:` (a word key marked in the ayah), a bullet list of options and `answer:` (the option number, from 1). Options appear in the order written.
- `## Grid: Title` is a teaching grid, read right to left, five cells to a row. Each line is one cell: `- Arabic | transliteration | clip id`. The Arabic is written as it is drawn (no `[[ ]]`), the transliteration is in the file's language and has no Arabic, and the clip id looks like `qaida-04/012`. A tap on a cell plays its sound; Play all plays the cells in order.
- `## Practice: Title` is one item of the unit's practice set; the app draws 10 at random from all the Practice items of the unit on each visit. It has the lines of a Check (`question:`, optional `ayah:` and `highlight:`, options, `answer:`) and a required `explain:` line, shown after the answer, and an optional `clip:` that plays after the answer. A `clip:` value is a recorded clip id (several joined by `+`) or a Quran word `S:A:P`, or a stretch `S:A:P-Q` of words P to Q of one ayah; a Quran clip plays with the user's reciter and its words count in `examples`. Practice items and Listen questions take either kind, while Grid cells and `pairs:` take recorded clip ids only. An option written as `[[بَ]]` alone shows as a large tile.
- `## Quiz: Title` is a card of one to three questions, asked one at a time after the teaching page before it. Each question starts with a `### Kind` line and ends with an `explain:` line, shown after the answer. The kinds:

| Kind | Lines |
|---|---|
| `### Pick` | `question:`, option bullets, `answer:` (the option number, from 1) |
| `### Listen` | `clip:` (played by a round button), option bullets, `answer:` |
| `### Name` | `show: [[ع]]` (the letter, large), option bullets (the names), `answer:` |
| `### Order` | `question:`, `items:` in the right order (the app shuffles them) |
| `### Sort` | `question:`, two or more `group: Label \| [[ا]] [[م]]` lines |
| `### Match` | `question:`, two or more `pair: [[ب]] \| text` lines |
| `### Find` | `question:`, `items:`, `answer:` (the items that fit, at least one) |

- Grid, Practice and Quiz screens may come anywhere after the first reading screen, between the Check and Answer pairs; a Check is still followed at once by its Answer. Translations keep the same clip ids and question kinds as English.
- `letters: [[ا]] alif; [[ب]] bā` is a grid of letters, five to a row from the right, each with its name under it. It is silent, so it looks like a Grid but plays nothing; where the sounds exist, use a `## Grid` screen instead.
- `reveal: [[ث]] thā; [[و]] wāw` is the same grid as `letters:`, but each name shows only when its letter is tapped.
- `groups:` then lines `- [[ا]] [[م]] | caption` is a set of cards, each with the letters drawn with the same stroke and a caption.
- `pairs:` then lines `- [[ت]] [[ط]] | caption | clip id` shows two letters to compare, with a caption. The clip id is optional; a tap plays it.
- `letter: [[ب]] | clip id` draws the one letter a page is about, large; a tap plays it. The letters of these lines are the ones the app counts as known once the lesson is done, so each letter has one such line in the course.
- `compare:` then lines `- [[ب]] | bā | One dot below | clip id` lists letters under each other with their name and what to look for; a tap plays the letter.
- Captions hold no Arabic; letters in these blocks are written as `[[ ]]` fragments.
- `words: ghunnah` followed by lines `- {{2:6:1}} | inna | 2` is a set of word tiles, two to a row. Each line names one to six neighbouring words of one ayah, in reading order, as Quran word keys: `- {{2:8:3}} {{2:8:4}} | may-yaqūlu | 3-4` names two, for a rule that joins them. Three or more words are a phrase, drawn as one wide tile on its own row. Each line then holds a caption in the file's language (a transliteration or a meaning, no Arabic) and, optionally, the letters to colour, counted from the right from 1 (`2`, `2-3` or `1, 4`); vowel marks belong to their letter; the count runs across all the words of the line. The word after `words:` names the colour: a tajweed rule (`ghunnah`, `qalqalah`, `madd`, `ikhfa`, `idgham`, `iqlab`, `heavy`, `silent`) or `ending` for grammar; without it the letters take the accent colour. A tap plays the word with the user's reciter; the surah name under it opens the ayah in the Quran. A translation colours the same letters.
- `mouth: throat` is the side view of the head with the named areas filled in: any of `throat`, `tongue`, `lips`, `nose`, `open_mouth` separated by spaces, or `none` for the labels only. The labels come from the app's strings, so a translation repeats the same line. The drawing is traced from Neutral Sagittal Section.svg (Richard Wright and Dan McCloy, CC0).
- `tip: text` is a short aside drawn on a soft fill, for something the reader can try.
- `- item` is a bullet; `| a | b |` rows are a table (header row, then `|---|`).
- `{{2:3:7}}` stands for the Quran word 2:3:7, drawn in the reader's script. `{{2:3}}` alone in a paragraph stands for the ayah, drawn with the reader's translation.
- `[[هُمْ]]` is a typed Arabic fragment that is not a Quran word: one letter, an ending, a root, a letter shape. Arabic outside `{{ }}` and `[[ ]]` is an error.

The build fails when a key does not exist in the Quran text, when `examples` and the keys used in the body differ, when a translation has other screens or keys than the English file, or when front matter is missing.

## Rules for the text

- A paragraph starts with one fact the reader can check, then a quantity, a worked example or the mechanism.
- Every term is defined in the sentence where it first appears.
- An example comes before the rule it shows.
- No sentence announces the text, no sentence claims something about all of Arabic, no list of three for rhythm.
- A heading names its subject. It is never "Example" or "Rule".
- The text follows a reference; it does not quote it, and no source line appears on a lesson screen.
- A hint line is written only when the label cannot be understood without it.

## References

| Course | Source | Licence | Used for |
|---|---|---|---|
| Grammar | William Wright, *A Grammar of the Arabic Language*, 1859 (translated from Caspari). Scan: https://commons.wikimedia.org/wiki/File:A_Grammar_of_the_Arabic_Language_(IA_agrammararabicl00wriggoog).pdf | Public domain. The Commons file page carries the tag `PD-old-100-expired`. | Order, facts and examples |
| Grammar, letters, basics | Wikibooks, *Arabic*. https://en.wikibooks.org/wiki/Arabic | CC BY-SA 4.0 | Order, facts and examples |
| Letters | Qari Noor Muhammad, *Al-Qaida An-Nooraniyya* (Noorani Qaida). Copy: https://archive.org/details/noorani-qaida_202011 | Used for non-commercial purposes (maintainer's decision, 2026-10-23) | Order of the units and practice items |
| Letters, tajweed | Averroes Qaida, printed booklet, no publisher or date stated | Followed for order and examples; all wording is the project's own | Reading parts 1 to 11, Tajweed units 12 to 16 |
| Letters (audio) | Islamic Home Schooling Academy of New Zealand, Noorani Qaida lessons 1 to 17. https://www.youtube.com/channel/UCX766Oi2anGGIkIgMJXu9ng | CC BY (YouTube licence field, checked 2026-10-23) | Letter and practice recordings |

The references are credited in each file's front matter, here and on the app's Sources page, and nowhere on a lesson screen. A file whose wording stays close to a Wikibooks page stays under CC BY-SA 4.0, as this whole folder does.

Not used: Quranic Arabic Corpus (GPL; its data header forbids changes), QUL morphology (no licence stated), Madinah Arabic, Understand Quran Academy and Bayyinah (all rights reserved).

## Proposing a correction

Open an issue or a pull request that changes the file for the language concerned. Say which screen, what the text says now and what it should say. For an Arabic example, give the word key. A reviewer who has checked a file adds their name to `reviewed_by` (or `translation_reviewed_by` for a translation). Bangla files need a native reader before they are marked reviewed.
