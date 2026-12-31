import json
import os
import subprocess
import tempfile
import unittest
from pathlib import Path

import release_notes


class ReleaseNotesTest(unittest.TestCase):
    def setUp(self):
        self.original = Path.cwd()
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        os.chdir(self.root)
        self.git("init", "-q")
        self.git("config", "user.name", "Release test")
        self.git("config", "user.email", "release@example.test")

    def tearDown(self):
        os.chdir(self.original)
        self.temp.cleanup()

    def git(self, *args):
        return subprocess.check_output(["git", *args], text=True, stderr=subprocess.PIPE).strip()

    def commit(self, subject, body=None):
        args = ["commit", "-q", "--allow-empty", "-m", subject]
        if body:
            args.extend(["-m", body])
        self.git(*args)
        return self.git("rev-parse", "HEAD")

    def test_russian_layout_and_links(self):
        notes = release_notes.render(
            "v2", "Example/GTNHLib", "https://github.com/", [("1234567890abcdef", "Исправление")]
        )
        self.assertIn("### Внесённые изменения\n\n| # | Описание изменения | Коммит |", notes)
        self.assertIn("| 1 | Исправление | [`1234567`](https://github.com/Example/GTNHLib/commit/1234567890abcdef) |", notes)
        self.assertIn("|\n\n---\n\n### Установка\n\n1. Скачайте [**GTNHLib-v2.jar**]", notes)
        self.assertNotIn("\n## ", notes)
        self.assertIn("из раздела с файлами релиза ниже", notes)
        self.assertIn("https://github.com/Example/GTNHLib/releases/download/v2/GTNHLib-v2.jar", notes)
        self.assertIn("2. Установите Minecraft **1.7.10** с **Forge 10.13.4.1614**", notes)
        self.assertIn("UniMixins 0.1.23 или новее", notes)
        self.assertIn("https://github.com/Max-Haswell/UniMixins/tree/arena%2F0cecca00-unimixins", notes)
        self.assertNotIn("LegacyModdingMC", notes)
        self.assertIn("3. Поместите `GTNHLib-v2.jar` в папку `mods`", notes)

    def test_range_trailer_and_skipped_marker(self):
        base = self.commit("Initial")
        self.git("tag", "-a", "v1", "-m", "v1")
        change = self.commit("Internal wording [skip release]", "Release-Note: Исправление | интерфейса")
        other = self.commit("Another change [skip release]")
        self.git("tag", "v2")
        changes = release_notes.changes_for("v2", other, self.root / "none")
        self.assertEqual(changes, [(change, "Исправление | интерфейса"), (other, "Another change")])
        self.assertNotIn(base, [sha for sha, _ in changes])
        self.assertIn(r"Исправление \| интерфейса", release_notes.render("v2", "a/b", "https://github.com", changes))

    def test_multiple_trailers_expand_to_multiple_changes(self):
        self.commit("Initial")
        self.git("tag", "-a", "v1", "-m", "v1")
        bundled = self.commit(
            "Bundled fixes",
            "Release-Notes: Первое изменение\nRelease-Note: Второе изменение\nRelease-Notes: Третье изменение",
        )
        self.git("tag", "v2")
        changes = release_notes.changes_for("v2", bundled, self.root / "none")
        self.assertEqual(
            changes,
            [
                (bundled, "Первое изменение"),
                (bundled, "Второе изменение"),
                (bundled, "Третье изменение"),
            ],
        )

    def test_first_release_falls_back_to_tag_commit(self):
        self.commit("Upstream history")
        current = self.commit("First release")
        self.git("tag", "v3")
        self.assertEqual(release_notes.changes_for("v3", current, self.root / "none"), [(current, "First release")])

    def test_curated_order_and_descriptions(self):
        first = self.commit("First")
        second = self.commit("Second")
        self.git("tag", "v2")
        curated = self.root / "curated"
        curated.mkdir()
        (curated / "v2.json").write_text(
            json.dumps([{"commit": second, "description": "Второе"}, {"commit": first[:7], "description": "Первое"}]),
            encoding="utf-8",
        )
        self.assertEqual(release_notes.changes_for("v2", second, curated), [(second, "Второе"), (first, "Первое")])

    def test_curated_release_can_reference_its_own_tag(self):
        self.commit("Base")
        self.git("tag", "v1")
        current = self.commit("Release automation")
        self.git("tag", "v2")
        curated = self.root / "curated"
        curated.mkdir()
        (curated / "v2.json").write_text(
            json.dumps([{"commit": "v2", "description": "Автоматическая публикация"}]),
            encoding="utf-8",
        )
        self.assertEqual(
            release_notes.changes_for("v2", current, curated),
            [(current, "Автоматическая публикация")],
        )

    def test_previous_tag_is_numeric_and_reachable(self):
        self.commit("Base")
        self.git("tag", "v1")
        self.commit("Main")
        self.git("tag", "v2")
        main = self.git("symbolic-ref", "--short", "HEAD")
        self.git("checkout", "-q", "-b", "side")
        self.commit("Side")
        self.git("tag", "v9")
        self.git("checkout", "-q", main)
        current = self.commit("Next")
        self.git("tag", "v3-rc")
        self.git("tag", "v10")
        self.assertEqual(release_notes.previous_tag("v10", current), "v2")


if __name__ == "__main__":
    unittest.main()
