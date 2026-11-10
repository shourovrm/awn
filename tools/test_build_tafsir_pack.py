"""Tests for the cleaning, legacy font check and grouping in build_tafsir_pack.py.

Run: python3 -I -m unittest discover -s tools -p "test_*.py"
"""

import os
import sys
import unicodedata
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_tafsir_pack


class CleaningTest(unittest.TestCase):
    def test_paragraph_breaks_become_lines(self):
        raw = "<p>First paragraph.</p><p>Second   paragraph.</p>"
        self.assertEqual("First paragraph.\nSecond paragraph.", build_tafsir_pack.clean_english(raw))

    def test_other_tags_go_and_entities_are_read(self):
        self.assertEqual("Tom & Jerry", build_tafsir_pack.clean_english("<p>Tom &amp; <b>Jerry</b></p>"))

    def test_a_surviving_entity_stops_the_build(self):
        with self.assertRaises(ValueError):
            build_tafsir_pack.clean_english("<p>&amp;lt;</p>")

    def test_the_english_ayah_number_of_quranenc_goes(self):
        self.assertEqual("I begin.", build_tafsir_pack.clean_english("1. I begin."))

    def test_an_english_text_without_a_number_is_kept(self):
        self.assertEqual("I begin.", build_tafsir_pack.clean_english("I begin."))

    def test_the_bangla_ayah_number_goes(self):
        self.assertEqual("আল্লাহ তিনি।", build_tafsir_pack.clean_bangla("<p>২৫৫. আল্লাহ তিনি।</p>"))

    def test_a_range_of_ayah_numbers_goes(self):
        self.assertEqual("আমরা বলি।", build_tafsir_pack.clean_bangla("৫৪-৫৫. আমরা বলি।"))

    def test_two_ayah_numbers_in_a_row_go(self):
        self.assertEqual("হে রাসূল!", build_tafsir_pack.clean_bangla("৪৯. ৫০. হে রাসূল!"))

    def test_a_bangla_text_without_its_number_stops_the_build(self):
        with self.assertRaises(ValueError):
            build_tafsir_pack.clean_bangla("আল্লাহ তিনি।")

    def test_a_direction_mark_inside_a_word_goes(self):
        self.assertEqual("চিহ্ন", build_tafsir_pack.clean_bangla("<p>১. চি‎হ্ন</p>"))

    def test_a_decomposed_vowel_sign_is_composed(self):
        decomposed = unicodedata.normalize("NFD", "ো")
        self.assertEqual("ো", build_tafsir_pack.clean_bangla(f"<p>১. {decomposed}</p>"))

    def test_punctuation_inside_a_bangla_word_stays(self):
        self.assertEqual("কুর‘আন", build_tafsir_pack.clean_bangla("<p>১. কুর‘আন</p>"))


class RepairTest(unittest.TestCase):
    # Each rule on the example word that the build tool's comment names.
    def test_each_rule_repairs_its_example_word(self):
        cases = [
            ("নি¤েœাক্ত", "নিম্নোক্ত"),
            ("দ্ব›েদ্ব", "দ্বন্দ্বে"),
            ("সত্তে¡ও", "সত্ত্বেও"),
            ("ত্রæটি", "ত্রুটি"),
            ("কর্মকাÐ", "কর্মকাণ্ড"),
            ("ভ‚মিকা", "ভূমিকা"),
            ("ভ্রƒক্ষেপ", "ভ্রূক্ষেপ"),
            ("আহŸান", "আহ্বান"),
            ("মহত্ত¡", "মহত্ত্ব"),
            ("সান্ত¦না", "সান্ত্বনা"),
            ("¯্রষ্টা", "স্রষ্টা"),
            ("দ্ব›দ্ব", "দ্বন্দ্ব"),
            ("ন¤্র", "নম্র"),
            ("যতœবান", "যত্নবান"),
            ("সূ²", "সূক্ষ্ম"),
            ("গøানি", "গ্লানি"),
            ("ফেরেশÍা", "ফেরেশ্তা"),
            ("নিñিদ্র", "নিশ্ছিদ্র"),
        ]
        for old, new in cases:
            with self.subTest(old=old):
                self.assertEqual(new, build_tafsir_pack.repair_legacy_font(old))

    def test_the_three_whole_words_are_fixed(self):
        self.assertEqual("তীক্ষ্ণ", build_tafsir_pack.repair_legacy_font("তী²"))
        self.assertEqual("পূর্বোল্লিখিত", build_tafsir_pack.repair_legacy_font("পূর্বোল্লিøখিত"))
        self.assertEqual("শাস্তি", build_tafsir_pack.repair_legacy_font("শাস্তিÍ"))

    def test_a_whole_word_fix_runs_before_the_rules(self):
        # The rule for ² alone would give তীক্ষ্ম, which is not the word.
        self.assertNotEqual("তীক্ষ্ম", build_tafsir_pack.repair_legacy_font("তী²"))

    def test_a_vowel_sign_is_matched_before_the_symbol_alone(self):
        # Matching ¤ alone first would give নিমেœাক্ত, and matching ¡ alone would give সত্ত্ে্বও.
        self.assertEqual("নিম্নোক্ত", build_tafsir_pack.repair_legacy_font("নি¤েœাক্ত"))
        self.assertEqual("সত্ত্বেও", build_tafsir_pack.repair_legacy_font("সত্তে¡ও"))

    def test_a_punctuated_whole_word_is_fixed(self):
        self.assertEqual("তীক্ষ্ণ।", build_tafsir_pack.repair_legacy_font("তী²।"))

    def test_the_bangla_cleaning_repairs_the_text(self):
        self.assertEqual("কর্মকাণ্ড", build_tafsir_pack.clean_bangla("<p>১. কর্মকাÐ</p>"))


class LegacyFontTest(unittest.TestCase):
    def bangla_pack(self):
        return {"id": "bn_test"}

    def test_a_row_still_holding_a_stray_symbol_stops_the_build(self):
        rows = [(2, 12, 12, 12, "কর্মকাÐ")]
        with self.assertRaises(ValueError) as failure:
            build_tafsir_pack.check_legacy_characters(self.bangla_pack(), rows)
        self.assertIn("1 rows still carry characters of the old Bangla font, e.g. ayah 2:12", str(failure.exception))

    def test_a_repaired_row_passes_the_check(self):
        rows = [(1, 1, 1, 1, "আল্লাহ")]
        build_tafsir_pack.check_legacy_characters(self.bangla_pack(), rows)

    def test_every_stray_symbol_of_the_rules_stops_the_build(self):
        for symbol in build_tafsir_pack.LEGACY_FONT_CHARACTERS:
            with self.subTest(symbol=symbol):
                with self.assertRaises(ValueError):
                    build_tafsir_pack.check_legacy_characters(self.bangla_pack(), [(1, 1, 1, 1, f"আ{symbol}")])

    def test_the_bangla_pack_comes_from_quranenc(self):
        bangla = next(pack for pack in build_tafsir_pack.PACKS if pack["id"] == "bn_mukhtasar")
        self.assertEqual(build_tafsir_pack.QURANENC, bangla["source"])
        self.assertEqual("bengali_mokhtasar", bangla["source_id"])


class GroupingTest(unittest.TestCase):
    def entry(self, verses, text):
        return {"verses": verses, "text": text}

    def test_a_single_ayah_has_its_own_bounds(self):
        rows = build_tafsir_pack.entry_rows(self.entry(["1:1"], "<p>Text</p>"), build_tafsir_pack.clean_english)
        self.assertEqual([(1, 1, 1, 1, "Text")], rows)

    def test_a_group_repeats_its_text_on_each_ayah_with_the_group_bounds(self):
        rows = build_tafsir_pack.entry_rows(
            self.entry(["2:3", "2:4"], "<p>Shared</p>"), build_tafsir_pack.clean_english
        )
        self.assertEqual([(2, 3, 3, 4, "Shared"), (2, 4, 3, 4, "Shared")], rows)

    def test_an_entry_across_two_surahs_stops_the_build(self):
        with self.assertRaises(ValueError):
            build_tafsir_pack.entry_rows(self.entry(["1:7", "2:1"], "<p>x</p>"), build_tafsir_pack.clean_english)

    def test_an_entry_without_text_stops_the_build(self):
        with self.assertRaises(ValueError):
            build_tafsir_pack.entry_rows(self.entry(["1:1"], "<p> </p>"), build_tafsir_pack.clean_english)

    def test_an_ayah_covered_twice_stops_the_build(self):
        rows = [(1, 1, 1, 1, "a"), (1, 1, 1, 1, "b")]
        with self.assertRaises(ValueError):
            build_tafsir_pack.check_no_repeats(rows)

    def test_pack_rows_reads_every_entry(self):
        entries = [
            self.entry(["1:1"], "<p>one</p>"),
            self.entry(["1:2", "1:3"], "<p>two</p>"),
        ]
        rows = build_tafsir_pack.pack_rows(entries, build_tafsir_pack.clean_english)
        self.assertEqual(
            [(1, 1, 1, 1, "one"), (1, 2, 2, 3, "two"), (1, 3, 2, 3, "two")],
            rows,
        )

    def test_a_quranenc_document_gives_one_entry_per_row(self):
        document = {
            "result": [
                {"sura": "1", "aya": "1", "translation": "1. I begin."},
                {"sura": "1", "aya": "2", "translation": "2. Praise."},
            ]
        }
        self.assertEqual(
            [
                {"verses": ["1:1"], "text": "1. I begin."},
                {"verses": ["1:2"], "text": "2. Praise."},
            ],
            build_tafsir_pack.quranenc_entries([document]),
        )


if __name__ == "__main__":
    unittest.main()
