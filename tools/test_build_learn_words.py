"""Tests for the form ranking in build_learn_words.py.

Run: python3 -I -m unittest discover -s tools -p "test_*.py"
"""

import os
import sqlite3
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_learn_words

# Surah 1 has two ayahs and surah 2 has one; the other surahs are empty in the fixture databases,
# so the fixture checks the file layout, not the Quran.
FIXTURE_WORDS = [
    # surah, ayah, position, text
    (1, 1, 1, "بِسْمِ"),
    (1, 1, 2, "ٱللَّهِ"),
    (1, 2, 1, "ٱللَّهَ"),
    (1, 2, 2, "ٱللَّهُ"),
    (2, 1, 1, "ٱللَّهُ"),
    (2, 1, 2, "بِسْمِ"),
]


def write_database(directory, words):
    path = os.path.join(directory, "quran.sqlite")
    quran = sqlite3.connect(path)
    quran.execute(
        "CREATE TABLE word (surah INTEGER, ayah INTEGER, position INTEGER, text_uthmani TEXT)"
    )
    for row in words:
        quran.execute("INSERT INTO word VALUES (?, ?, ?, ?)", row)
    quran.commit()
    quran.close()
    return path


class NormaliseTest(unittest.TestCase):
    def test_vowel_marks_are_removed(self):
        self.assertEqual("بسم", build_learn_words.normalise("بِسْمِ"))

    def test_alef_wasla_becomes_alef(self):
        self.assertEqual("الله", build_learn_words.normalise("ٱللَّهِ"))

    def test_dagger_alef_and_tatweel_are_removed(self):
        self.assertEqual("الرحمن", build_learn_words.normalise("ٱلرَّحْمَـٰنِ"))

    def test_attached_particle_stays_part_of_the_form(self):
        self.assertEqual("ولا", build_learn_words.normalise("وَلَا"))

    def test_small_high_waw_is_removed(self):
        self.assertEqual(build_learn_words.normalise("هُ"), build_learn_words.normalise("هُۥ"))


class BaseSpellingTest(unittest.TestCase):
    """An attached prefix is split off only when the rest appears on its own in the Quran."""

    STANDALONE = {
        "قَالَ", "مَا", "رَبِّ", "ٱلْأَرْضِ", "ٱلنَّاسِ", "لِى", "جَدُّ", "قَدْ", "مَثَلِ", "مَّا",
        "لَّا", "هُمْ", "هُنَّ", "هُوَ",
    }

    def base(self, text):
        return build_learn_words.base_spelling(text, self.STANDALONE)

    def test_and_and_so_are_split_off(self):
        self.assertEqual("قَالَ", self.base("وَقَالَ"))
        self.assertEqual("قَالَ", self.base("فَقَالَ"))
        self.assertEqual("مَا", self.base("وَمَا"))

    def test_with_for_and_like_are_split_off(self):
        self.assertEqual("رَبِّ", self.base("بِرَبِّ"))
        self.assertEqual("قَدْ", self.base("لَقَدْ"))
        self.assertEqual("مَثَلِ", self.base("كَمَثَلِ"))

    def test_two_prefixes_are_split_off(self):
        self.assertEqual("ٱلْأَرْضِ", self.base("وَبِٱلْأَرْضِ"))

    def test_lam_before_the_article_gives_the_word_with_the_article(self):
        # لِلنَّاسِ is لِ + ٱلنَّاسِ; the alef of the article is not written.
        self.assertEqual("ٱلنَّاسِ", self.base("لِلنَّاسِ"))

    def test_a_word_whose_own_first_letter_looks_like_a_prefix_is_kept(self):
        # وَلِىٌّ (a guardian) is not وَ + لِى, and وَجَدَ (he found) is not وَ + جَدُّ: the vowelled
        # rest never appears on its own.
        self.assertEqual("وَلِىٌّ", self.base("وَلِىٌّ"))
        self.assertEqual("وَجَدَ", self.base("وَجَدَ"))

    def test_a_word_with_a_doubled_letter_after_the_first_is_kept(self):
        # لَمَّا (when) and كَلَّا (no indeed) are words of their own; a joined prefix never stands
        # before a doubled letter.
        self.assertEqual("لَمَّا", self.base("لَمَّا"))
        self.assertEqual("كَلَّا", self.base("كَلَّا"))

    def test_lam_before_a_pronoun_ending_is_kept(self):
        # لَهُمْ is "for them": هُمْ there is an attached ending, not the word "they".
        self.assertEqual("لَهُمْ", self.base("لَهُمْ"))
        self.assertEqual("لَهُنَّ", self.base("لَهُنَّ"))

    def test_the_lam_of_emphasis_before_he_is_split_off(self):
        self.assertEqual("هُوَ", self.base("لَهُوَ"))

    def test_a_word_without_a_prefix_is_kept(self):
        self.assertEqual("قَالَ", self.base("قَالَ"))


class FormKeyTest(unittest.TestCase):
    """Words written alike with different vowels are different forms; case endings are not."""

    def key(self, text):
        return build_learn_words.form_key(text)

    def test_from_and_who_are_different_forms(self):
        self.assertNotEqual(self.key("مِنْ"), self.key("مَنْ"))

    def test_inna_and_in_are_different_forms(self):
        self.assertNotEqual(self.key("إِنَّ"), self.key("إِنْ"))

    def test_ala_with_and_without_dagger_alif_is_one_form(self):
        self.assertEqual(self.key("عَلَى"), self.key("عَلَىٰ"))

    def test_your_lord_in_three_cases_is_one_form(self):
        self.assertEqual(self.key("رَبِّكَ"), self.key("رَبَّكَ"))
        self.assertEqual(self.key("رَبِّكَ"), self.key("رَبُّكَ"))

    def test_book_in_three_cases_is_one_form(self):
        self.assertEqual(self.key("كِتَابُ"), self.key("كِتَابَ"))
        self.assertEqual(self.key("كِتَابُ"), self.key("كِتَابِ"))

    def test_sent_down_and_was_sent_down_are_different_forms(self):
        self.assertNotEqual(self.key("أَنزَلَ"), self.key("أُنزِلَ"))

    def test_a_first_letter_shadda_is_dropped(self):
        # مِّن is مِنْ with the shadda of merging with the word before.
        self.assertEqual(self.key("مِنْ"), self.key("مِّن"))


class FileTest(unittest.TestCase):
    def build_fixture(self):
        with tempfile.TemporaryDirectory() as directory:
            return build_learn_words.build(write_database(directory, FIXTURE_WORDS))

    def test_forms_are_ranked_by_count_then_first_appearance(self):
        _, _, form_ranks, _ = build_learn_words.decode(self.build_fixture())
        # الله appears four times and بسم twice, so الله is rank 1.
        self.assertEqual([2, 1, 1, 1, 1, 2], form_ranks)

    def test_ayah_and_surah_counts_describe_the_reading_order(self):
        ayah_counts, words_per_ayah, _, _ = build_learn_words.decode(self.build_fixture())
        self.assertEqual([2, 1], ayah_counts[:2])
        self.assertEqual(0, sum(ayah_counts[2:]))
        self.assertEqual([2, 2, 2], words_per_ayah)

    def test_representative_is_the_first_word_of_the_commonest_spelling(self):
        _, _, _, representatives = build_learn_words.decode(self.build_fixture())
        # الله: the spelling ٱللَّهُ (two words) beats ٱللَّهِ and ٱللَّهَ (one word each); its first
        # word is index 3.
        self.assertEqual(3, representatives[0])
        # بسم has one spelling, so its first word wins.
        self.assertEqual(0, representatives[1])

    def test_a_prefixed_word_shares_the_rank_of_its_base_and_is_not_its_representative(self):
        words = [
            (1, 1, 1, "قَالَ"),
            (1, 1, 2, "وَقَالَ"),
            (1, 2, 1, "وَقَالَ"),
            (1, 2, 2, "وَقَالَ"),
            (2, 1, 1, "مَا"),
        ]
        with tempfile.TemporaryDirectory() as directory:
            data = build_learn_words.build(write_database(directory, words))
        _, _, form_ranks, representatives = build_learn_words.decode(data)
        self.assertEqual([1, 1, 1, 1, 2], form_ranks)
        # وَقَالَ is the commoner spelling, but the word shown for the form is the bare قَالَ.
        self.assertEqual(0, representatives[0])

    def test_an_unknown_file_is_refused(self):
        with self.assertRaises(ValueError):
            build_learn_words.decode(b"nope" + bytes(20))

    def test_the_file_carries_format_version_3(self):
        self.assertEqual(3, self.build_fixture()[4])


# Dictionary words: lemma 7 is قال (say), lemma 8 and the forms of من are not in the dictionary.
DICTIONARY_WORDS = [
    (1, 1, 1, "قَالَ"),
    (1, 1, 2, "وَقَالَ"),
    (1, 2, 1, "قَالُوا"),
    (1, 2, 2, "مِنْ"),
    (2, 1, 1, "مَنْ"),
    (2, 1, 2, "مِنْ"),
]
DICTIONARY_ROWS = [
    (7, "1:1:1"),
    (7, "1:1:2"),
    (7, "1:2:1"),
]


def write_dictionary_database(directory, rows):
    path = os.path.join(directory, "word-lemma.db")
    database = sqlite3.connect(path)
    database.execute("CREATE TABLE lemma_words (lemma_id INTEGER, word_location TEXT)")
    for row in rows:
        database.execute("INSERT INTO lemma_words VALUES (?, ?)", row)
    database.commit()
    database.close()
    return path


def build_with_dictionary(words, rows):
    with tempfile.TemporaryDirectory() as directory:
        quran = write_database(directory, words)
        dictionary = write_dictionary_database(directory, rows)
        return build_learn_words.build(quran, dictionary)


class DictionaryWordsTest(unittest.TestCase):
    def test_spellings_of_one_dictionary_word_share_a_unit(self):
        _, _, form_ranks, _ = build_learn_words.decode(
            build_with_dictionary(DICTIONARY_WORDS, DICTIONARY_ROWS)
        )
        # The three words of lemma 7 are one unit, the commonest of the list. The forms of من
        # follow: مِنْ twice, then مَنْ once.
        self.assertEqual([1, 1, 1, 2, 3, 2], form_ranks)

    def test_a_word_without_a_dictionary_word_keeps_its_form_unit(self):
        _, _, form_ranks, _ = build_learn_words.decode(
            build_with_dictionary(DICTIONARY_WORDS, DICTIONARY_ROWS)
        )
        self.assertEqual(2, form_ranks[3])
        self.assertNotEqual(form_ranks[0], form_ranks[3])

    def test_a_prefixed_word_follows_its_dictionary_word(self):
        # وَقَالَ is lemma 7 as well, so it counts towards the unit and does not start one.
        _, _, form_ranks, _ = build_learn_words.decode(
            build_with_dictionary(DICTIONARY_WORDS, DICTIONARY_ROWS)
        )
        self.assertEqual(form_ranks[0], form_ranks[1])

    def test_a_dictionary_word_of_prefixed_words_only_takes_its_commonest_spelling(self):
        words = [
            (1, 1, 1, "وَقَالَ"),
            (1, 1, 2, "وَقَالَ"),
            (1, 2, 1, "فَقَالَ"),
            (2, 1, 1, "قَالَ"),
        ]
        rows = [(7, "1:1:1"), (7, "1:1:2"), (7, "1:2:1")]
        _, _, form_ranks, representatives = build_learn_words.decode(
            build_with_dictionary(words, rows)
        )
        self.assertEqual([1, 1, 1, 2], form_ranks)
        # The commonest spelling of lemma 7 is وَقَالَ, first at word 0.
        self.assertEqual(0, representatives[0])

    def test_a_location_one_past_the_last_word_of_its_ayah_is_skipped(self):
        rows = DICTIONARY_ROWS + [(7, "2:1:3")]
        ayah_counts, words_per_ayah, form_ranks, _ = build_learn_words.decode(
            build_with_dictionary(DICTIONARY_WORDS, rows)
        )
        self.assertEqual(6, len(form_ranks))
        self.assertEqual([2, 2, 2], words_per_ayah[:3])

    def test_a_location_that_is_not_a_word_of_the_quran_fails(self):
        rows = DICTIONARY_ROWS + [(7, "9:9:9")]
        with self.assertRaisesRegex(ValueError, "9:9:9"):
            build_with_dictionary(DICTIONARY_WORDS, rows)

    def test_a_malformed_location_fails(self):
        rows = DICTIONARY_ROWS + [(7, "1:1")]
        with self.assertRaisesRegex(ValueError, "surah:ayah:word"):
            build_with_dictionary(DICTIONARY_WORDS, rows)

    def test_a_word_with_two_dictionary_words_fails(self):
        rows = DICTIONARY_ROWS + [(8, "1:1:1")]
        with self.assertRaisesRegex(ValueError, "two dictionary words"):
            build_with_dictionary(DICTIONARY_WORDS, rows)


if __name__ == "__main__":
    unittest.main()
