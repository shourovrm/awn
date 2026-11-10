#!/usr/bin/env python3
"""Build awn-data/next/roots.sqlite, the Arabic word roots of the "Word roots" download.

The roots and the dictionary words (QUL's lemmas) come from Tarteel's QUL morphology files, which are
opened read-only from awn-data/raw/qul/morphology/. Words are keyed (surah, ayah, position) like
quran.sqlite, and a dictionary word's sample is drawn from quran.sqlite's text_uthmani.

QUL counts the ayah-end sign as one more word of the ayah (position = word count + 1). docs/packs.md
says every word-keyed table drops that sign, so those locations are dropped too. Any other location
that is not a word of quran.sqlite stops the build. A word with two roots, or two lemmas, also stops it.

Tables:
  root(id, letters)                    letters with single spaces, for example "ر ح م"
  dictionary_word(id, root_id, occurrences, sample_surah, sample_ayah, sample_position)
                                       one row per lemma used by the Quran; root_id is the root most of
                                       its words have (null when none has one); the sample is the first
                                       word, in reading order, of its commonest spelling
  word(surah, ayah, position, root_id, dictionary_word_id), WITHOUT ROWID
                                       one row per Quran word that has a root or a lemma
  pack_info(key, value)                format_version and source

The licence of the QUL files is not confirmed, so the pack is built into the workspace and not published.

Usage: python3 tools/build_roots_pack.py
"""

import collections
import os
import sqlite3
import sys
from contextlib import closing

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import data_paths
import quran_com

PACK_FILE = "roots.sqlite"
SOURCE = "Tarteel QUL morphology, word-root and word-lemma (qul.tarteel.ai)"

SCHEMA = """
CREATE TABLE root (id INTEGER PRIMARY KEY, letters TEXT NOT NULL);
CREATE TABLE dictionary_word (
    id INTEGER PRIMARY KEY, root_id INTEGER, occurrences INTEGER NOT NULL,
    sample_surah INTEGER NOT NULL, sample_ayah INTEGER NOT NULL, sample_position INTEGER NOT NULL
);
CREATE INDEX dictionary_word_root ON dictionary_word (root_id);
CREATE TABLE word (
    surah INTEGER NOT NULL, ayah INTEGER NOT NULL, position INTEGER NOT NULL,
    root_id INTEGER, dictionary_word_id INTEGER,
    PRIMARY KEY (surah, ayah, position)
) WITHOUT ROWID;
CREATE INDEX word_root ON word (root_id);
CREATE TABLE pack_info (key TEXT PRIMARY KEY, value TEXT NOT NULL);
"""


def read_rows(path, query):
    """Returns the rows of `query`. The file is opened read-only, so a QUL database is never written."""
    with closing(sqlite3.connect(f"file:{path}?mode=ro", uri=True)) as connection:
        return connection.execute(query).fetchall()


def normalised_letters(letters):
    """Single spaces between the letters: QUL spaces them irregularly ("ث   و   ي" is "ث و ي")."""
    normalised = " ".join(letters.split())
    if not normalised:
        raise ValueError(f"A root has no letters: '{letters}'")
    return normalised


def parse_location(location):
    """Returns (surah, ayah, position) of a QUL word_location such as "41:24:4"."""
    parts = location.split(":")
    if len(parts) != 3 or not all(part.isdigit() for part in parts):
        raise ValueError(f"word_location '{location}' is not surah:ayah:word")
    return tuple(int(part) for part in parts)


def quran_word_texts(rows):
    """Maps each Quran word key to its text_uthmani, from rows of (surah, ayah, position, text)."""
    return {(surah, ayah, position): text for surah, ayah, position, text in rows}


def ayah_word_counts(quran_words):
    """Maps (surah, ayah) to the number of spoken words in that ayah."""
    return collections.Counter((surah, ayah) for surah, ayah, _ in quran_words)


def word_key_of(location, quran_words, ayah_sizes):
    """Returns the word key of a QUL location, or None when the location is the ayah-end sign."""
    surah, ayah, position = parse_location(location)
    key = (surah, ayah, position)
    if key in quran_words:
        return key
    if ayah_sizes.get((surah, ayah)) == position - 1:
        return None
    raise ValueError(f"{location} is not a word of the Quran text")


def keyed_pairs(rows, quran_words, ayah_sizes):
    """Returns (owner id, word key) for each (owner id, word_location) row, without the ayah-end signs."""
    pairs = []
    for owner, location in rows:
        key = word_key_of(location, quran_words, ayah_sizes)
        if key is not None:
            pairs.append((owner, key))
    return pairs


def owner_by_word(pairs, label):
    """Maps each word key to its one owner. A word with two owners stops the build."""
    owners = {}
    for owner, key in pairs:
        if owners.setdefault(key, owner) != owner:
            raise ValueError(f"{key} has two {label} ids: {owners[key]} and {owner}")
    return owners


def keys_by_lemma(lemma_pairs):
    """Maps each lemma id to the sorted word keys that carry it."""
    grouped = collections.defaultdict(set)
    for lemma, key in lemma_pairs:
        grouped[lemma].add(key)
    return {lemma: sorted(keys) for lemma, keys in grouped.items()}


def lemma_root(keys, root_of_word):
    """The root most of the lemma's words have, the lower id on a tie; None when none has a root."""
    counts = collections.Counter(root_of_word[key] for key in keys if key in root_of_word)
    if not counts:
        return None
    most = max(counts.values())
    return min(root for root, count in counts.items() if count == most)


def sample_key(keys, quran_words):
    """The first word, in reading order, of the commonest spelling among the lemma's words."""
    spellings = collections.Counter(quran_words[key] for key in keys)
    most = max(spellings.values())
    commonest = {spelling for spelling, count in spellings.items() if count == most}
    return next(key for key in keys if quran_words[key] in commonest)


def dictionary_word_row(lemma, keys, quran_words, root_of_word):
    """One row of dictionary_word for lemma `lemma`, whose words are the sorted `keys`."""
    surah, ayah, position = sample_key(keys, quran_words)
    return (lemma, lemma_root(keys, root_of_word), len(keys), surah, ayah, position)


def root_rows(roots):
    """Rows of the root table from (id, arabic_trilateral) rows of QUL's roots table."""
    return [(root_id, normalised_letters(letters)) for root_id, letters in roots]


def word_rows(root_of_word, lemma_of_word):
    """One row per Quran word that has a root or a lemma: (surah, ayah, position, root, lemma)."""
    keys = sorted(set(root_of_word) | set(lemma_of_word))
    return [key + (root_of_word.get(key), lemma_of_word.get(key)) for key in keys]


def write_pack(path, roots, dictionary_words, words):
    if os.path.exists(path):
        # Remove first: a hard-linked copy in an older data folder must not be written through.
        os.remove(path)
    with closing(sqlite3.connect(path)) as connection:
        connection.executescript(SCHEMA)
        connection.executemany("INSERT INTO root VALUES (?, ?)", roots)
        connection.executemany("INSERT INTO dictionary_word VALUES (?, ?, ?, ?, ?, ?)", dictionary_words)
        connection.executemany("INSERT INTO word VALUES (?, ?, ?, ?, ?)", words)
        connection.executemany("INSERT INTO pack_info VALUES (?, ?)", [
            ("format_version", "1"),
            ("source", SOURCE),
        ])
        connection.commit()


def main():
    quran_words = quran_word_texts(
        read_rows(quran_com.sqlite_path("quran", "quran.sqlite"),
                  "SELECT surah, ayah, position, text_uthmani FROM word"))
    ayah_sizes = ayah_word_counts(quran_words)
    root_database = data_paths.raw() / "qul" / "morphology" / "word-root" / "word-root.db"
    lemma_database = data_paths.raw() / "qul" / "morphology" / "word-lemma" / "word-lemma.db"
    roots = read_rows(root_database, "SELECT id, arabic_trilateral FROM roots")
    root_pairs = keyed_pairs(
        read_rows(root_database, "SELECT root_id, word_location FROM root_words"), quran_words, ayah_sizes)
    lemma_pairs = keyed_pairs(
        read_rows(lemma_database, "SELECT lemma_id, word_location FROM lemma_words"), quran_words, ayah_sizes)
    root_of_word = owner_by_word(root_pairs, "root")
    lemma_of_word = owner_by_word(lemma_pairs, "lemma")
    dictionary_words = [
        dictionary_word_row(lemma, keys, quran_words, root_of_word)
        for lemma, keys in sorted(keys_by_lemma(lemma_pairs).items())
    ]
    words = word_rows(root_of_word, lemma_of_word)
    pack_path = os.path.join(data_paths.workspace(), PACK_FILE)
    write_pack(pack_path, root_rows(roots), dictionary_words, words)
    print(f"roots: {len(roots)} rows; dictionary_word: {len(dictionary_words)} rows; "
          f"word: {len(words)} rows; {os.path.getsize(pack_path)} bytes")


if __name__ == "__main__":
    main()
