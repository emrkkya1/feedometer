import subprocess
import tempfile
from pathlib import Path
import unittest
from release_version import detect, parse_version, read_version, should_release, version_code


class VersionTest(unittest.TestCase):
    def test_first_release_code(self):
        self.assertEqual(version_code("0.0.1"), 1)
        self.assertEqual(version_code("2.3.4"), 2_003_004)

    def test_reject_invalid_versions(self):
        for value in ["0.0.0", "01.0.0", "1.0", "v1.0.0", "1.0.0-beta", "2000.0.0", "0.1000.0", "0.0.1000", "1.2.3\n", "1.2.-1"]:
            with self.subTest(value=value), self.assertRaises(ValueError):
                parse_version(value)

    def test_single_source(self):
        self.assertEqual(read_version("android.useAndroidX=true\nfeedometerVersion=0.0.1\n"), "0.0.1")
        for text in ["", "feedometerVersion=0.0.1\nfeedometerVersion=0.0.2"]:
            with self.assertRaises(ValueError): read_version(text)

    def test_initial_push_publishes(self):
        self.assertTrue(should_release("0.0.1", None, False))

    def test_unchanged_does_not_publish(self):
        self.assertFalse(should_release("0.0.1", "0.0.1", False))

    def test_bump_publishes(self):
        self.assertTrue(should_release("0.0.2", "0.0.1", False))

    def test_no_duplicate_or_overwrite(self):
        self.assertFalse(should_release("0.0.2", "0.0.1", True))
        self.assertFalse(should_release("0.0.2", "0.0.2", True, True))

    def test_manual_retry(self):
        self.assertTrue(should_release("0.0.1", "0.0.1", False, True))

    def test_decrease_fails(self):
        with self.assertRaises(ValueError): should_release("0.0.1", "0.0.2", False)

    def test_whole_push_predecessor_and_tag_lookup(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            def git(*args):
                return subprocess.check_output(["git", *args], cwd=root, text=True, stderr=subprocess.DEVNULL).strip()
            git("init", "-b", "main")
            git("config", "user.name", "emrkkya1")
            git("config", "user.email", "0817emrekaya@gmail.com")
            (root / "gradle.properties").write_text("feedometerVersion=0.0.1\n")
            git("add", "."); git("commit", "-m", "initial")
            before = git("rev-parse", "HEAD")
            (root / "gradle.properties").write_text("feedometerVersion=0.0.2\n")
            git("commit", "-am", "bump")
            (root / "note.txt").write_text("second commit in same push")
            git("add", "."); git("commit", "-m", "follow-up")
            self.assertEqual(detect(root, before), ("0.0.2", True))
            git("tag", "v0.0.2")
            self.assertEqual(detect(root, before), ("0.0.2", False))


if __name__ == "__main__": unittest.main()
