#!/usr/bin/env python3
"""Ranks the written forms of the Quran's words and writes the file the Learn tab ships.

Run with `python3 -I tools/build_learn_words.py --quran quran.sqlite --out word_forms.bin`. The
Gradle task `generateLearnContent` of :feature:learn runs it at build time from the bundled Quran
text pack, so the output is not committed.

Two modes. Without `--dictionary-words` a word's unit is its form (below). With `--dictionary-words
word-lemma.db` (Tarteel QUL's word-lemma file) a word's unit is its QUL dictionary word when QUL
gives it one, so every spelling of one dictionary word shares a rank, and a word with no dictionary
word keeps its form. A joined prefix never makes a unit of its own in either mode; in the second
mode QUL's grouping decides for the words it covers. The QUL file's licence is not confirmed, so the
form-only mode must keep building when the file is absent. The representative word is the same in
both modes.

Why forms and not base words: no base-word (lemma) data with a usable licence was known when the
form rule was written. The Quranic Arabic Corpus is GPL and forbids changes, and QUL's morphology
states no licence. A form is the written word with the vowel marks that tell words apart kept:
fatha, damma, kasra, shadda and dagger alif. Sukun, tanween, madda and the small tajweed signs are
dropped, because the Uthmani text writes them differently by context. So are the vowel of the last
letter (the case ending) and the shadda of the first letter (it comes from the word before). The letter before a pronoun ending and
the ending lose their vowels, so رَبِّكَ, رَبَّكَ and رَبُّكَ ("your Lord" in three cases) are one
form, while مِنْ ("from") and مَنْ ("who") are two. Stop signs and tatweel are dropped, and the alef
wasla is written as a plain alef. Before that, the one-letter words written joined to the front of a
word (وَ "and", فَ "so", بِ "with", لِ and لَ "for" or "indeed", كَ "like") are split off when what
remains, with its vowel marks, appears on its own somewhere in the Quran: وَقَالَ and فَقَالَ count
as قَالَ, لِلنَّاسِ as ٱلنَّاسِ. The vowelled check keeps words whose own first letter is و or ف,
such as وَلِىٌّ (a guardian), which is not وَ + لِى. Two cases are kept whole although the rest
stands alone: a doubled first letter (لَمَّا "when" is not لَ + مَّا) and a pronoun ending after a
preposition (لَهُمْ "for them" is not لَ + هُمْ "they"). Verb forms stay separate forms. Prefix
splitting cut the forms from 14,814 to 13,145 (measured 2026-10-24, with the old key). Measured
2026-11-10 with the form key: 13,879 forms; the 300 commonest cover 55.6% of the Quran and the 1,000
commonest 69.5% (the old key: 56.4% and 70.7%). With the dictionary words (2026-11-10): 5,439
units; the 100 commonest cover 56.1%, the 300 commonest 72.3%, and 70% needs 258 units. The
Kotlin side reads the result through one interface, so base-word data can replace this file later.

File format, version 3, all numbers big-endian. Versions 2 and 3 changed the ranking only; the
layout is the same as version 1:
    4 bytes   magic "AWLW"
    1 byte    format version (3)
    4 bytes   word count (77,429)
    2 bytes   form count (units: forms, or dictionary words and forms)
    114 x 2   ayah count of each surah
    A x 1     word count of each ayah, in reading order (A is the sum of the ayah counts)
    W x 2     form rank (1 is the most frequent) of each word, in reading order
    F x 4     representative word of each form, in rank order: its index among all words, from 0

The representative word of a form is the first occurrence of its commonest spelling among the
words written without a joined prefix (of all the words when none is); the app shows it as the word
and reads its meaning from the installed word-by-word pack. The word-by-word packs are downloads, so
this script does not read them.
"""

import argparse
import collections
import sqlite3
import struct
import sys
import unicodedata
from pathlib import Path

MAGIC = b"AWLW"
FORMAT_VERSION = 3
SURAH_COUNT = 114
MAXIMUM_FORMS = 0xFFFF
MAXIMUM_AYAH_WORDS = 0xFF

# Signs that are not letters and are not combining marks: tatweel, the quarter sign, the sajdah
# sign and the small high waw and yeh (modifier letters).
IGNORED_CODE_POINTS = {0x0640, 0x06DE, 0x06E9, 0x06E5, 0x06E6}
ALEF_WASLA = "ٱ"
ALEF = "ا"
IGNORED_CATEGORIES = {"Mn", "Me", "Cf"}

# The joined one-letter words, each with the vowel it is written with.
PREFIXES = ("وَ", "فَ", "بِ", "لِ", "لَ", "كَ")
# لِ before the article drops the article's alef: لِ + ٱلنَّاسِ is written لِلنَّاسِ.
LAM_BEFORE_ARTICLE = "لِل"
SHADDA = "\u0651"
FATHA = "\u064E"
DAMMA = "\u064F"
KASRA = "\u0650"
DAGGER_ALIF = "\u0670"
# The marks that tell words apart. Sukun, tanween, madda and the small tajweed signs are left out
# because the Uthmani text writes them differently by context.
KEPT_MARKS = {FATHA, DAMMA, KASRA, SHADDA, DAGGER_ALIF}
# Pronoun endings, unvowelled. A word with at least two letters before one of them loses the vowels
# of the letter before the ending and of the ending itself, so the three cases of "your Lord" match.
PRONOUN_ENDINGS = ("كما", "هما", "كم", "هم", "هن", "كن", "نا", "ها", "ك", "ه")
MINIMUM_LETTERS_BEFORE_ENDING = 2
# After لَ, لِ or بِ these are pronoun endings (لَهُمْ "for them"), not the words "they" or "them".
PRONOUN_ENDING_FORMS = {"هم", "هن", "هما"}
PREPOSITIONS_BEFORE_ENDINGS = ("لَ", "لِ", "بِ")


def letters_with_marks(text):
    """Returns [letter, marks] for each letter of [text], with the marks written on it.

    Tatweel, stop signs and the other ignored code points are dropped, and the alef wasla is written
    as alef. A mark belongs to the letter before it.
    """
    letters = []
    for character in text:
        if ord(character) in IGNORED_CODE_POINTS or character.isspace():
            continue
        if unicodedata.category(character) in IGNORED_CATEGORIES:
            if letters:
                letters[-1][1].append(character)
            continue
        letters.append([ALEF if character == ALEF_WASLA else character, []])
    return letters


def normalise(text):
    """Returns [text] as its letters only: no marks, and the alef wasla written as alef."""
    return "".join(letter for letter, _ in letters_with_marks(text))


def kept_marks(marks):
    """Returns the marks of [marks] that tell words apart (see KEPT_MARKS)."""
    return [mark for mark in marks if mark in KEPT_MARKS]


def pronoun_ending_start(unvowelled):
    """Returns the index of the first letter of a pronoun ending in [unvowelled], or None."""
    for ending in PRONOUN_ENDINGS:
        start = len(unvowelled) - len(ending)
        if unvowelled.endswith(ending) and start >= MINIMUM_LETTERS_BEFORE_ENDING:
            return start
    return None


def form_key(base):
    """Returns the form of [base]: its letters with the marks that tell words apart.

    The shadda of the first letter is dropped, since it comes from merging with the word before.
    The last letter keeps only its shadda, since its vowel is the case ending. The letter before a
    pronoun ending and the ending keep only their shadda.
    """
    letters = [[letter, kept_marks(marks)] for letter, marks in letters_with_marks(base)]
    if not letters:
        return ""
    first, last = letters[0], letters[-1]
    first[1] = [mark for mark in first[1] if mark != SHADDA]
    last[1] = [mark for mark in last[1] if mark == SHADDA]
    start = pronoun_ending_start(normalise(base))
    if start is not None:
        for letter in letters[start - 1 :]:
            letter[1] = [mark for mark in letter[1] if mark == SHADDA]
    return "".join(letter + "".join(sorted(marks)) for letter, marks in letters)


def read_words(quran_database):
    """Returns (ayah_counts, words) in reading order.

    `ayah_counts[surah - 1]` is the number of ayahs of the surah and every word is a tuple
    (surah, ayah, position, text).
    """
    quran = sqlite3.connect(quran_database)
    words = list(
        quran.execute(
            "SELECT surah, ayah, position, text_uthmani FROM word ORDER BY surah, ayah, position"
        )
    )
    ayah_counts = [0] * SURAH_COUNT
    for surah, ayah, _, _ in words:
        ayah_counts[surah - 1] = max(ayah_counts[surah - 1], ayah)
    return ayah_counts, words


def parse_location(location):
    """Returns (surah, ayah, position) of a QUL location written "surah:ayah:word"."""
    parts = location.split(":")
    if len(parts) != 3 or not all(part.isdigit() for part in parts):
        raise ValueError(f"QUL location {location!r} is not written surah:ayah:word.")
    return tuple(int(part) for part in parts)


def is_ayah_end(key, last_positions):
    """True for the location one past the last word of its ayah: QUL counts the ayah-end sign."""
    surah, ayah, position = key
    return (surah, ayah) in last_positions and position == last_positions[(surah, ayah)] + 1


def read_dictionary_words(dictionary_database, words):
    """Returns {(surah, ayah, position): dictionary word id} for each Quran word QUL gives one.

    A location that is not a word of the Quran text is an error, except the ayah-end position (see
    is_ayah_end), which is skipped. A word with two dictionary words is an error too.
    """
    positions = {word[:3] for word in words}
    last_positions = {}
    for surah, ayah, position, _ in words:
        last_positions[(surah, ayah)] = max(last_positions.get((surah, ayah), 0), position)
    dictionary_words = {}
    uri = Path(dictionary_database).resolve().as_uri() + "?mode=ro"
    database = sqlite3.connect(uri, uri=True)
    for lemma_id, location in database.execute("SELECT lemma_id, word_location FROM lemma_words"):
        key = parse_location(location)
        if is_ayah_end(key, last_positions):
            continue
        if key not in positions:
            raise ValueError(f"QUL location {location!r} is not a word of the Quran text.")
        if key in dictionary_words:
            raise ValueError(f"QUL gives the word at {location!r} two dictionary words.")
        dictionary_words[key] = lemma_id
    database.close()
    return dictionary_words


def base_spelling(text, spellings):
    """Returns [text] without its joined one-letter words, or [text] itself.

    A prefix is split off only when the rest, after any further split, is in [spellings] (every
    vowelled spelling that stands as a word in the Quran).
    """
    for rest in prefix_rests(text):
        base = base_spelling(rest, spellings)
        if base in spellings:
            return base
    return text


def prefix_rests(text):
    """The possible texts left after one joined one-letter word, longest prefix first."""
    rests = []
    if text.startswith(LAM_BEFORE_ARTICLE):
        rests.append(ALEF_WASLA + text[len("لِ"):])
    for prefix in PREFIXES:
        if text.startswith(prefix) and is_possible_rest(prefix, text[len(prefix):]):
            rests.append(text[len(prefix):])
    return rests


def marks_after_first_letter(text):
    """The combining marks written on the first letter of [text], in any order."""
    marks = []
    for character in text[1:]:
        if unicodedata.category(character) != "Mn":
            break
        marks.append(character)
    return marks


def is_possible_rest(prefix, rest):
    """False when [prefix] cannot be a joined word in front of [rest].

    A doubled first letter means the letter before belongs to the word (لَمَّا, كَلَّا), and a
    pronoun after a preposition is an ending (لَهُمْ).
    """
    if len(rest) < 2 or SHADDA in marks_after_first_letter(rest):
        return False
    is_ending = prefix in PREPOSITIONS_BEFORE_ENDINGS and normalise(rest) in PRONOUN_ENDING_FORMS
    return not is_ending


def base_spellings(words):
    """Returns the base spelling of each word (see base_spelling)."""
    spellings = {word[3] for word in words}
    return [base_spelling(word[3], spellings) for word in words]


def units_of_words(words, bases, dictionary_words):
    """Returns the unit of each word: its dictionary word when it has one, else its form.

    A dictionary word and a form are kept apart even when their texts match. [bases] holds each
    word's base spelling.
    """
    units = []
    for index, word in enumerate(words):
        dictionary_word = dictionary_words.get(word[:3])
        if dictionary_word is None:
            units.append(("form", form_key(bases[index])))
        else:
            units.append(("dictionary word", dictionary_word))
    return units


def rank_units(unit_of_word):
    """Returns the units by rank, the most words first.

    Equal counts are ordered by the first appearance in reading order, so the order is stable.
    """
    counts = collections.Counter(unit_of_word)
    first_index = {}
    for index, unit in enumerate(unit_of_word):
        first_index.setdefault(unit, index)
    return sorted(counts, key=lambda unit: (-counts[unit], first_index[unit]))


def representative_indexes(words, bases, unit_of_word, order):
    """Returns the representative word index of each unit, in rank order.

    Only words written without a joined prefix can represent a unit, so the app shows قَالَ, not
    وَقَالَ, for the form قال. A unit whose words all carry a prefix (possible for a dictionary
    word) takes its commonest spelling from all of them.
    """
    indexes_of_unit = collections.defaultdict(list)
    unprefixed_indexes_of_unit = collections.defaultdict(list)
    for index, unit in enumerate(unit_of_word):
        indexes_of_unit[unit].append(index)
        if words[index][3] == bases[index]:
            unprefixed_indexes_of_unit[unit].append(index)
    representatives = []
    for unit in order:
        indexes = unprefixed_indexes_of_unit[unit] or indexes_of_unit[unit]
        spelling_counts = collections.Counter(words[index][3] for index in indexes)
        best_count = max(spelling_counts.values())
        # The earliest word of the commonest spelling decides a tie between spellings.
        representatives.append(
            next(index for index in indexes if spelling_counts[words[index][3]] == best_count)
        )
    return representatives


def encode(ayah_counts, words, unit_of_word, order, representatives):
    """Returns the bytes of the file described in the module docstring."""
    if len(order) > MAXIMUM_FORMS:
        raise ValueError(f"{len(order)} units do not fit in two bytes.")
    rank_of_unit = {unit: rank for rank, unit in enumerate(order, start=1)}
    words_of_ayah = collections.Counter((word[0], word[1]) for word in words)
    ayah_keys = sorted(words_of_ayah)
    if sum(ayah_counts) != len(ayah_keys):
        raise ValueError("The ayah counts of the surahs do not match the ayahs of the words.")
    buffer = bytearray()
    buffer += MAGIC
    buffer += struct.pack(">BIH", FORMAT_VERSION, len(words), len(order))
    buffer += struct.pack(">114H", *ayah_counts)
    for key in ayah_keys:
        count = words_of_ayah[key]
        if count > MAXIMUM_AYAH_WORDS:
            raise ValueError(f"Ayah {key} has {count} words; the file allows {MAXIMUM_AYAH_WORDS}.")
        buffer += struct.pack(">B", count)
    for unit in unit_of_word:
        buffer += struct.pack(">H", rank_of_unit[unit])
    for index in representatives:
        buffer += struct.pack(">I", index)
    return bytes(buffer)


def decode(data):
    """Reads a file back: returns (ayah_counts, words_per_ayah, form_ranks, representatives)."""
    if data[:4] != MAGIC:
        raise ValueError("Not a word forms file.")
    version, word_count, form_count = struct.unpack_from(">BIH", data, 4)
    if version != FORMAT_VERSION:
        raise ValueError(f"Unsupported word forms version {version}.")
    offset = 4 + 7
    ayah_counts = struct.unpack_from(">114H", data, offset)
    offset += 2 * SURAH_COUNT
    ayah_total = sum(ayah_counts)
    words_per_ayah = list(data[offset : offset + ayah_total])
    offset += ayah_total
    form_ranks = struct.unpack_from(f">{word_count}H", data, offset)
    offset += 2 * word_count
    representatives = struct.unpack_from(f">{form_count}I", data, offset)
    offset += 4 * form_count
    if offset != len(data):
        raise ValueError("The word forms file has trailing bytes.")
    return list(ayah_counts), words_per_ayah, list(form_ranks), list(representatives)


def build(quran_database, dictionary_database=None):
    """Returns the file bytes; without [dictionary_database] every unit is a form."""
    ayah_counts, words = read_words(quran_database)
    bases = base_spellings(words)
    dictionary_words = {}
    if dictionary_database is not None:
        dictionary_words = read_dictionary_words(dictionary_database, words)
    units = units_of_words(words, bases, dictionary_words)
    order = rank_units(units)
    representatives = representative_indexes(words, bases, units, order)
    return encode(ayah_counts, words, units, order, representatives)


def main(arguments):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--quran", required=True, type=Path)
    parser.add_argument("--out", required=True, type=Path)
    parser.add_argument(
        "--dictionary-words",
        type=Path,
        help="QUL's word-lemma.db: a word's unit becomes its dictionary word where QUL gives one.",
    )
    options = parser.parse_args(arguments)
    data = build(options.quran, options.dictionary_words)
    options.out.parent.mkdir(parents=True, exist_ok=True)
    options.out.write_bytes(data)
    print(f"Wrote {options.out} ({len(data)} bytes).")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
