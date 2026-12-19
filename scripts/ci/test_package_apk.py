import hashlib
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


class PackageTest(unittest.TestCase):
    def package(self, metadata, debug=False):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            apk = root / 'input.apk'
            apk.write_bytes(b'fixture APK bytes; signature verification is a separate workflow step')
            aapt = root / 'aapt'
            aapt.write_text('#!/usr/bin/env python3\nprint(' + repr(metadata) + ')\n')
            aapt.chmod(0o700)
            command = [sys.executable, str(Path(__file__).with_name('package_apk.py')), str(apk),
                       '--version', '0.0.1', '--aapt', str(aapt), '--output', str(root / 'out')]
            if debug:
                command.append('--debug')
            result = subprocess.run(command, capture_output=True, text=True)
            if result.returncode:
                return result.returncode, result.stderr, None
            name = 'feedometer-v0.0.1' + ('-debug' if debug else '') + '.apk'
            output = root / 'out' / name
            self.assertEqual(output.read_bytes(), apk.read_bytes())
            self.assertEqual(output.with_name(name + '.sha256').read_text(),
                             hashlib.sha256(apk.read_bytes()).hexdigest() + '  ' + name + '\n')
            return 0, '', name

    metadata = "package: name='app.feedometer' versionCode='1' versionName='0.0.1'"

    def test_release_filename_and_portable_checksum(self):
        self.assertEqual(self.package(self.metadata)[2], 'feedometer-v0.0.1.apk')

    def test_debug_filename(self):
        self.assertEqual(self.package(self.metadata + '\napplication-debuggable', True)[2],
                         'feedometer-v0.0.1-debug.apk')

    def test_wrong_metadata_rejected(self):
        for old, new in [('app.feedometer', 'other.package'), ("versionCode='1'", "versionCode='2'"),
                         ('0.0.1', '0.0.2')]:
            with self.subTest(field=old):
                self.assertNotEqual(self.package(self.metadata.replace(old, new))[0], 0)

    def test_debug_cannot_be_published_as_release(self):
        self.assertNotEqual(self.package(self.metadata + '\napplication-debuggable')[0], 0)

    def test_release_cannot_be_labeled_debug(self):
        self.assertNotEqual(self.package(self.metadata, True)[0], 0)


if __name__ == '__main__':
    unittest.main()
