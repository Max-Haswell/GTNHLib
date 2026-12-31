import os
import subprocess
import tempfile
import unittest
from pathlib import Path

import release_version


class ReleaseVersionTest(unittest.TestCase):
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

    def test_first_push_is_v1(self):
        commit = self.commit("Initial")
        self.assertEqual(release_version.select_tag("branch", "arena/test", commit), "v1")

    def test_skip_release_wording_does_not_suppress_a_new_release(self):
        self.commit("Initial")
        self.git("tag", "-a", "v1", "-m", "v1")
        commit = self.commit("Service fix [skip release]", "Release-Note: Исправление")
        self.assertEqual(release_version.select_tag("branch", "arena/test", commit), "v2")

    def test_existing_annotated_tag_at_head_is_reused(self):
        commit = self.commit("Initial")
        self.git("tag", "-a", "v1", "-m", "v1")
        self.assertEqual(release_version.select_tag("branch", "arena/test", commit), "v1")
        tag_object = self.git("rev-parse", "v1")
        self.assertEqual(release_version.select_tag("branch", "arena/test", tag_object), "v1")

    def test_highest_numeric_tag_is_used(self):
        self.commit("Initial")
        self.git("tag", "v9")
        self.commit("Next")
        self.git("tag", "v10")
        commit = self.commit("Latest")
        self.assertEqual(release_version.select_tag("branch", "main", commit), "v11")

    def test_highest_tag_at_same_commit_is_reused(self):
        commit = self.commit("Initial")
        self.git("tag", "v2")
        self.git("tag", "v10")
        self.assertEqual(release_version.select_tag("branch", "main", commit), "v10")

    def test_numeric_tag_event_is_preserved(self):
        commit = self.commit("Initial")
        self.git("tag", "v7")
        self.assertEqual(release_version.select_tag("tag", "v7", commit), "v7")

    def test_internal_version_is_the_release_number(self):
        self.assertEqual(release_version.internal_version_for_tag("v1"), "1.0.0")
        self.assertEqual(release_version.internal_version_for_tag("v18"), "18.0.0")
        with self.assertRaises(ValueError):
            release_version.internal_version_for_tag("0.12.31")

    def test_sync_mod_version_rewrites_only_the_mod_version_line(self):
        properties = self.root / "gradle.properties"
        properties.write_text("other = keep\nmodVersion = 0.12.31\nversionPattern = v?[0-9]+\n", encoding="utf-8")
        release_version.sync_mod_version(properties, "v18")
        self.assertEqual(
            properties.read_text(encoding="utf-8"),
            "other = keep\nmodVersion = 18.0.0\nversionPattern = v?[0-9]+\n",
        )

    def test_sync_mod_version_requires_a_mod_version_line(self):
        properties = self.root / "gradle.properties"
        properties.write_text("other = keep\n", encoding="utf-8")
        with self.assertRaises(ValueError):
            release_version.sync_mod_version(properties, "v18")

    def test_non_fork_tag_events_are_ignored(self):
        commit = self.commit("Initial")
        for tag in ("v0", "v1.0.0", "v2-rc", "release-2"):
            with self.subTest(tag=tag):
                self.assertIsNone(release_version.select_tag("tag", tag, commit))


if __name__ == "__main__":
    unittest.main()
