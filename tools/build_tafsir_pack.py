#!/usr/bin/env python3
"""Build the Al-Mukhtasar tafsir packs, English and Bangla, from the QuranEnc downloads named in PACKS.

QuranEnc's files (awn-data/raw/quranenc/<key>/sura_<n>.json, as https://quranenc.com/api/v1/translation/sura/<key>/<n>
answered) hold one row per ayah, so an entry covers one ayah. Both packs come from QuranEnc, the Tafsir Center's own
distributor. The Bangla text was typed in an old Bangla font and converted badly, so a few letters came out as other
symbols; repair_legacy_font restores them, and the build stops when a symbol survives the repair.

Output: awn-data/next/tafsir/<pack id>.sqlite with table translation(surah, ayah, ayah_from, ayah_to,
text) and pack_info(key, value), shaped like the translation packs (docs/packs.md), and
<pack id>.TERMS.md beside it. Each ayah of a group has a row with the group's text, ayah_from and
ayah_to. The build stops when an ayah has no text, a group spans two surahs, an ayah is covered twice,
or a tag or an entity survives the cleaning, or a Bangla row keeps a stray symbol of the old font.

The licence of the text is not confirmed, so the packs stay in the workspace; the manifest entry says
publishable "no".

Usage: python3 tools/build_tafsir_pack.py
"""

import datetime
import glob
import hashlib
import html
import json
import os
import re
import sqlite3
import sys
import unicodedata
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import data_paths
import quran_com

QURANENC = "quranenc"
SOURCE_URLS = {QURANENC: "https://quranenc.com"}
SOURCE_NAMES = {QURANENC: "QuranEnc, key"}
RAW_FOLDERS = {QURANENC: "quranenc"}
TAFSIR_FOLDER = "tafsir"
PARAGRAPH_BREAK = re.compile(r"</?p>")
ANY_TAG = re.compile(r"</?[A-Za-z][^>]*>")
ENTITY = re.compile(r"&(?:#[0-9]+|#x[0-9a-fA-F]+|[A-Za-z][A-Za-z0-9]*);")
# "২৫৫." or "৫৪-৫৫." or "৪৯. ৫০." at the start of an entry (the last form is a group that starts with two ayahs).
LEADING_AYAH_NUMBERS = re.compile(r"(?:[0-9০-৯]+(?:\s*[-–]\s*[0-9০-৯]+)?\.\s*)+")
# A direction mark inside চিহ্ন in one row: invisible, not a letter.
DIRECTION_MARK = "‎"
# A word of the text: a run of characters that is neither space nor punctuation.
WORD_TOKEN = re.compile(r"[^\s।,;:“”\"'()]+")
# Each rule replaces the old-font symbols with the letters they stood for. Longer patterns come first: a vowel sign
# typed before the symbol moves behind the joined letters, so it must be matched before the symbol alone.
REPAIR_RULES = [
    ("¤েœা", "ম্নো"),  # নি¤েœাক্ত is নিম্নোক্ত
    ("›েদ্ব", "ন্দ্বে"),  # দ্ব›েদ্ব is দ্বন্দ্বে
    ("ে¡", "্বে"),  # সত্তে¡ও is সত্ত্বেও
    ("æ", "ু"),  # ত্রæটি is ত্রুটি
    ("Ð", "ণ্ড"),  # কর্মকাÐ is কর্মকাণ্ড
    ("‚", "ূ"),  # ভ‚মিকা is ভূমিকা
    ("ƒ", "ূ"),  # ভ্রƒক্ষেপ is ভ্রূক্ষেপ
    ("Ÿ", "্ব"),  # আহŸান is আহ্বান
    ("¡", "্ব"),  # মহত্ত¡ is মহত্ত্ব
    ("¦", "্ব"),  # সান্ত¦না is সান্ত্বনা
    ("¯", "স"),  # ¯্রষ্টা is স্রষ্টা
    ("›", "ন্"),  # দ্ব›দ্ব is দ্বন্দ্ব
    ("¤", "ম"),  # ন¤্র is নম্র
    ("œ", "্ন"),  # যতœবান is যত্নবান
    ("²", "ক্ষ্ম"),  # সূ² is সূক্ষ্ম
    ("ø", "্ল"),  # গøানি is গ্লানি
    ("Í", "্ত"),  # ফেরেশÍা is ফেরেশ্তা
    ("ñ", "শ্ছ"),  # নিñিদ্র is নিশ্ছিদ্র
]
# Whole words the rules would garble, so they are fixed before the rules run.
WHOLE_WORD_FIXES = {
    "তী²": "তীক্ষ্ণ",  # the rule alone would give তীক্ষ্ম
    "পূর্বোল্লিøখিত": "পূর্বোল্লিখিত",
    "শাস্তিÍ": "শাস্তি",
}
# The symbols the old Bangla font wrote in place of letters: every stray character of a repair rule.
LEGACY_FONT_CHARACTERS = "".join(sorted({c for old, _ in REPAIR_RULES for c in old if not "ঀ" <= c <= "৿"}))


def plain_text(raw):
    """The paragraphs of a raw text, one per line: <p> breaks become newlines, other tags go, entities are read."""
    text = html.unescape(ANY_TAG.sub("", PARAGRAPH_BREAK.sub("\n", raw)))
    lines = [" ".join(line.split()) for line in text.split("\n")]
    return "\n".join(line for line in lines if line)


def assert_no_markup(text):
    if ANY_TAG.search(text) or ENTITY.search(text):
        raise ValueError(f"markup survived the cleaning: {text[:80]!r}")
    return text


def drop_ayah_numbers(text):
    """Removes the ayah number(s) that open an entry, if it has them: QuranEnc's English rows do, QUL's do not."""
    match = LEADING_AYAH_NUMBERS.match(text)
    if match is None:
        return text
    return text[match.end():].strip()


def strip_ayah_numbers(text):
    """Removes the ayah number(s) that open a Bangla entry. Every entry opens with one, so a missing one means the source changed."""
    if LEADING_AYAH_NUMBERS.match(text) is None:
        raise ValueError(f"the Bangla text opens without an ayah number: {text[:40]!r}")
    return drop_ayah_numbers(text)


def clean_english(raw):
    return assert_no_markup(drop_ayah_numbers(plain_text(raw)))


def repair_legacy_font(text):
    """Restores the letters the old Bangla font lost: the whole words first, then the rules in order."""
    text = WORD_TOKEN.sub(lambda match: WHOLE_WORD_FIXES.get(match.group(0), match.group(0)), text)
    for old, new in REPAIR_RULES:
        text = text.replace(old, new)
    return text


def clean_bangla(raw):
    # Some rows write ো as ে and া; composing keeps one spelling for each vowel sign.
    text = unicodedata.normalize("NFC", assert_no_markup(strip_ayah_numbers(plain_text(raw))))
    return repair_legacy_font(text.replace(DIRECTION_MARK, ""))


def has_legacy_character(text):
    return any(character in LEGACY_FONT_CHARACTERS for character in text)


def check_legacy_characters(pack, rows):
    """Stops the build when a row still holds a stray symbol of the old Bangla font after the repair."""
    affected = [row for row in rows if has_legacy_character(row[4])]
    if not affected:
        return
    surah, ayah, *_ = affected[0]
    raise ValueError(
        f"{pack['id']}: {len(affected)} rows still carry characters of the old Bangla font, e.g. ayah {surah}:{ayah}"
    )


PACKS = [
    {
        "id": "en_mukhtasar",
        "source": QURANENC,
        "source_id": "english_mokhtasar",
        "language": "en",
        "language_name": "English",
        "name": "Tafsir Al-Mukhtasar (English)",
        "clean": clean_english,
        "cleaning": "The pack removes the ayah number, extra spaces and direction marks; no word is changed.",
    },
    {
        "id": "bn_mukhtasar",
        "source": QURANENC,
        "source_id": "bengali_mokhtasar",
        "language": "bn",
        "language_name": "Bangla",
        "name": "Tafsir Al-Mukhtasar (Bangla)",
        "clean": clean_bangla,
        "cleaning": (
            "The pack removes the ayah number, extra spaces and direction marks. The letters lost in the font "
            "conversion were restored by the rules in tools/build_tafsir_pack.py, and QuranEnc is to be told."
        ),
    },
]


def source_label(pack):
    return f"{SOURCE_NAMES[pack['source']]} {pack['source_id']}"


def raw_folder(pack):
    return str(data_paths.raw() / RAW_FOLDERS[pack["source"]] / str(pack["source_id"]))


def read_documents(folder, pattern):
    documents = []
    for path in sorted(glob.glob(os.path.join(folder, pattern))):
        with open(path, encoding="utf-8") as handle:
            documents.append(json.load(handle))
    return documents


def quranenc_entries(documents):
    """QuranEnc answers one sura per call with one row per ayah; each row is an entry of one ayah."""
    entries = []
    for document in documents:
        for row in document["result"]:
            entries.append({"verses": [f"{row['sura']}:{row['aya']}"], "text": row["translation"]})
    return entries


def parse_verse_key(key):
    surah, ayah = key.split(":")
    return int(surah), int(ayah)


def entry_rows(entry, clean):
    """One (surah, ayah, ayah_from, ayah_to, text) row for each ayah the entry covers."""
    keys = [parse_verse_key(key) for key in entry["verses"]]
    surahs = {surah for surah, _ in keys}
    if len(surahs) != 1:
        raise ValueError(f"an entry spans surahs {sorted(surahs)}: {entry['verses']}")
    text = clean(entry["text"])
    if not text:
        raise ValueError(f"{entry['verses']} has no text after cleaning")
    ayahs = [ayah for _, ayah in keys]
    surah = surahs.pop()
    return [(surah, ayah, min(ayahs), max(ayahs), text) for ayah in ayahs]


def pack_rows(entries, clean):
    rows = []
    for entry in entries:
        rows.extend(entry_rows(entry, clean))
    return rows


def check_no_repeats(rows):
    counts = Counter((surah, ayah) for surah, ayah, *_ in rows)
    repeated = sorted(key for key, count in counts.items() if count > 1)
    if repeated:
        raise ValueError(f"ayahs covered by more than one entry: {repeated[:20]}")


def expected_ayahs():
    with sqlite3.connect(quran_com.sqlite_path("quran", "quran.sqlite")) as connection:
        return set(connection.execute("SELECT surah, ayah FROM ayah"))


def check_coverage(rows):
    """Every one of the 6,236 ayahs has exactly one row, and no row names an ayah that does not exist."""
    covered = {(surah, ayah) for surah, ayah, *_ in rows}
    missing = sorted(expected_ayahs() - covered)
    extra = sorted(covered - expected_ayahs())
    if missing or extra:
        raise ValueError(f"{len(missing)} ayahs without text {missing[:10]}, {len(extra)} unknown {extra[:10]}")


def download_day(folder, pattern):
    """QuranEnc's files carry no date, so the day their download wrote them stands in for it."""
    paths = glob.glob(os.path.join(folder, pattern))
    days = {datetime.date.fromtimestamp(os.path.getmtime(path)).isoformat() for path in paths}
    if len(days) != 1:
        raise ValueError(f"expected the files in {folder} to be written on one day, found {sorted(days)}")
    return days.pop()


def read_entries(pack):
    """The entries of a pack's source, and the day they were retrieved."""
    folder = raw_folder(pack)
    return quranenc_entries(read_documents(folder, "sura_*.json")), download_day(folder, "sura_*.json")


def write_pack(path, rows, info):
    # Remove first: a hard-linked copy of an older folder must not be written through.
    if os.path.exists(path):
        os.remove(path)
    connection = sqlite3.connect(path)
    connection.execute(
        "CREATE TABLE translation (surah INTEGER NOT NULL, ayah INTEGER NOT NULL, ayah_from INTEGER NOT NULL,"
        " ayah_to INTEGER NOT NULL, text TEXT NOT NULL, PRIMARY KEY (surah, ayah))"
    )
    connection.execute("CREATE TABLE pack_info (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
    connection.executemany("INSERT INTO pack_info VALUES (?, ?)", [("format_version", "1")] + info)
    connection.executemany("INSERT INTO translation VALUES (?, ?, ?, ?, ?)", sorted(rows))
    connection.commit()
    connection.close()


def source_lines(pack, retrieved):
    return [
        f"Source: QuranEnc ({SOURCE_URLS[QURANENC]}), key {pack['source_id']} "
        "(Al-Mukhtasar, Tafsir Center for Quranic Studies, Riyadh).",
        f"Retrieved: {retrieved}, from the sura files in awn-data/raw/quranenc/{pack['source_id']}.",
        "Licence: QuranEnc's terms, quoted below. Publishing needs the maintainer's approval (publishable is no).",
        "",
        "QuranEnc's terms (https://quranenc.com/en/home/about, Terms and Policies), quoted:",
        "> Contents of the translations can be downloaded and re-published, with the following terms and conditions:",
        "> 1. No modification, addition, or deletion of the content.",
        "> 2. Clearly referring to the publisher and the source (QuranEnc.com).",
        "> 3. Mentioning the version number when re-publishing the translation.",
        "> 4. Keeping the transcript information inside the document.",
        "> 5. Notifying the source (QuranEnc.com) of any note on the translation.",
        "> 6. Updating the translation according to the latest version issued from the source (QuranEnc.com).",
        "> 7. Inappropriate advertisements must not be included when displaying translations of the meanings of the Noble Quran.",
        "",
        pack["cleaning"],
    ]


def write_terms(path, pack, retrieved, row_count):
    terms_path = path[: -len(".sqlite")] + ".TERMS.md"
    lines = [
        f"# {pack['name']}",
        "",
        *source_lines(pack, retrieved),
        f"Rows: {row_count}, one per ayah; a group of ayahs has its text on each of its ayahs with ayah_from and ayah_to.",
        "",
    ]
    if os.path.exists(terms_path):
        os.remove(terms_path)
    with open(terms_path, "w", encoding="utf-8") as handle:
        handle.write("\n".join(lines) + "\n")


def sha256_of_file(path):
    with open(path, "rb") as handle:
        return hashlib.sha256(handle.read()).hexdigest()


def build(pack):
    entries, retrieved = read_entries(pack)
    rows = pack_rows(entries, pack["clean"])
    check_no_repeats(rows)
    check_coverage(rows)
    if pack["language"] == "bn":
        check_legacy_characters(pack, rows)
    folder = os.path.join(data_paths.workspace(), TAFSIR_FOLDER)
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, pack["id"] + ".sqlite")
    write_pack(
        path,
        rows,
        [
            ("source", source_label(pack)),
            ("resource_name", pack["name"]),
            ("author", "Tafsir Center for Quranic Studies, Riyadh (Al-Mukhtasar)"),
            ("language", pack["language_name"]),
            ("retrieved", retrieved),
        ],
    )
    write_terms(path, pack, retrieved, len(rows))
    print(
        f"{pack['id']}: {len(rows)} rows, {os.path.getsize(path)} bytes, sha256 {sha256_of_file(path)}"
    )


def main():
    for pack in PACKS:
        build(pack)


if __name__ == "__main__":
    main()
