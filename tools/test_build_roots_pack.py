"""Tests for build_roots_pack.py.

Run: python3 -I -m unittest discover -s tools -p "test_*.py"
"""

import collections
import os
import sqlite3
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_roots_pack

# Ayah 1:1 has three words and ayah 1:2 has two; the word texts are chosen so one spelling repeats.
QURAN_WORDS = {
    (1, 1, 1): "رَبِّ",
    (1, 1, 2): "ٱلْعَـٰلَمِينَ",
    (1, 1, 3): "رَبِّ",
    (1, 2, 1): "ٱلرَّحْمَـٰنِ",
    (1, 2, 2): "ٱلرَّحِيمِ",
}
AYAH_SIZES = collections.Counter({(1, 1): 3, (1, 2): 2})


class NormalisedLettersTest(unittest.TestCase):
    def test_irregular_spaces_become_single_spaces(self):
        self.assertEqual("ث و ي", build_roots_pack.normalised_letters("ث   و   ي"))

    def test_a_root_without_letters_stops_the_build(self):
        with self.assertRaises(ValueError):
            build_roots_pack.normalised_letters("  ")


class WordKeyTest(unittest.TestCase):
    def test_a_location_of_a_word_gives_its_key(self):
        self.assertEqual((1, 2, 2), build_roots_pack.word_key_of("1:2:2", QURAN_WORDS, AYAH_SIZES))

    def test_the_position_after_the_last_word_is_the_ayah_end_sign(self):
        self.assertIsNone(build_roots_pack.word_key_of("1:2:3", QURAN_WORDS, AYAH_SIZES))

    def test_any_other_location_that_is_not_a_word_stops_the_build(self):
        with self.assertRaises(ValueError):
            build_roots_pack.word_key_of("1:2:5", QURAN_WORDS, AYAH_SIZES)

    def test_a_location_in_an_unknown_ayah_stops_the_build(self):
        with self.assertRaises(ValueError):
            build_roots_pack.word_key_of("9:9:1", QURAN_WORDS, AYAH_SIZES)

    def test_a_malformed_location_stops_the_build(self):
        with self.assertRaises(ValueError):
            build_roots_pack.parse_location("1:2")


class OwnerByWordTest(unittest.TestCase):
    def test_a_word_with_two_roots_stops_the_build(self):
        pairs = [(5, (1, 1, 1)), (6, (1, 1, 1))]
        with self.assertRaises(ValueError):
            build_roots_pack.owner_by_word(pairs, "root")

    def test_the_same_owner_twice_is_one_owner(self):
        pairs = [(5, (1, 1, 1)), (5, (1, 1, 1))]
        self.assertEqual({(1, 1, 1): 5}, build_roots_pack.owner_by_word(pairs, "root"))


class DictionaryWordTest(unittest.TestCase):
    def test_the_sample_is_the_first_word_of_the_commonest_spelling(self):
        keys = [(1, 1, 1), (1, 1, 2), (1, 1, 3)]
        row = build_roots_pack.dictionary_word_row(7, keys, QURAN_WORDS, {})
        self.assertEqual((7, None, 3, 1, 1, 1), row)

    def test_the_root_is_the_one_most_words_have_and_the_lower_id_on_a_tie(self):
        root_of_word = {(1, 1, 1): 9, (1, 1, 2): 4, (1, 1, 3): 9}
        self.assertEqual(9, build_roots_pack.lemma_root([(1, 1, 1), (1, 1, 2), (1, 1, 3)], root_of_word))
        self.assertEqual(4, build_roots_pack.lemma_root([(1, 1, 2), (1, 1, 1)], root_of_word))

    def test_a_lemma_none_of_whose_words_has_a_root_has_no_root(self):
        self.assertIsNone(build_roots_pack.lemma_root([(1, 2, 1)], {}))


class JoinTest(unittest.TestCase):
    def test_each_word_with_a_root_or_a_lemma_gets_one_row_and_the_ends_are_dropped(self):
        root_pairs = build_roots_pack.keyed_pairs(
            [(3, "1:1:1"), (3, "1:1:3"), (3, "1:2:3")], QURAN_WORDS, AYAH_SIZES)
        lemma_pairs = build_roots_pack.keyed_pairs(
            [(7, "1:1:1"), (8, "1:2:1")], QURAN_WORDS, AYAH_SIZES)
        rows = build_roots_pack.word_rows(
            build_roots_pack.owner_by_word(root_pairs, "root"),
            build_roots_pack.owner_by_word(lemma_pairs, "lemma"))
        self.assertEqual([(1, 1, 1, 3, 7), (1, 1, 3, 3, None), (1, 2, 1, None, 8)], rows)

    def test_the_dictionary_word_rows_are_sorted_by_lemma_id(self):
        lemma_pairs = [(8, (1, 2, 1)), (7, (1, 1, 1)), (7, (1, 1, 3))]
        rows = [
            build_roots_pack.dictionary_word_row(lemma, keys, QURAN_WORDS, {})
            for lemma, keys in sorted(build_roots_pack.keys_by_lemma(lemma_pairs).items())
        ]
        self.assertEqual([(7, None, 2, 1, 1, 1), (8, None, 1, 1, 2, 1)], rows)


class WritePackTest(unittest.TestCase):
    def test_the_file_holds_the_tables_and_the_format_version(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "roots.sqlite")
            build_roots_pack.write_pack(
                path,
                [(3, "ر ح م")],
                [(7, 3, 2, 1, 1, 1)],
                [(1, 1, 1, 3, 7)],
            )
            with sqlite3.connect(path) as connection:
                letters = connection.execute("SELECT letters FROM root WHERE id = 3").fetchone()[0]
                sample = connection.execute(
                    "SELECT sample_surah, sample_ayah, sample_position FROM dictionary_word WHERE id = 7"
                ).fetchone()
                word = connection.execute("SELECT root_id, dictionary_word_id FROM word").fetchone()
                info = dict(connection.execute("SELECT key, value FROM pack_info").fetchall())
            self.assertEqual("ر ح م", letters)
            self.assertEqual((1, 1, 1), sample)
            self.assertEqual((3, 7), word)
            self.assertEqual("1", info["format_version"])


if __name__ == "__main__":
    unittest.main()
