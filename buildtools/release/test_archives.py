"""Exercise the real Ant archive target with an isolated, tiny client ZIP.

STENDHAL_TEST_ANT_JAR may point to ant-launcher.jar when Ant is not on PATH.
STENDHAL_TEST_RAR may point to Rar.exe/rar for checking real RAR output.
"""
import os
from pathlib import Path
import shutil
import stat
import subprocess
import tarfile
import tempfile
import unittest
import xml.etree.ElementTree as ET
from xml.sax.saxutils import quoteattr
import zipfile

ROOT = Path(__file__).resolve().parents[2]
JAVA = shutil.which("java")
RAR = os.environ.get("STENDHAL_TEST_RAR") or shutil.which("rar")


class ReleaseArchiveTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory(prefix="polanie release archives ")
        self.root = Path(self.temporary.name)
        self.build = self.root / "build output"
        self.build.mkdir()
        self.files = {
            "polanieonline-starter.jar": b"starter fixture",
            "polanieonline-starter.exe": b"windows starter fixture",
            "lib/polanieonline.jar": b"client fixture",
            "doc/zażółć/" + "long-directory/" * 7 + "informacje.txt": "Gęślą jaźń".encode(),
        }
        self.write_zip()
        self.project = self.root / "archive-test.xml"
        self.project.write_text(
            '<project><property name="version" value="qa"/>'
            f'<property name="buildroot" location={quoteattr(str(self.build))}/>'
            f'<property name="buildtools" location={quoteattr(str(ROOT / "buildtools"))}/>'
            f'<import file={quoteattr(str(ROOT / "buildtools/ant_modules/release-archives.xml"))}/>'
            '</project>', encoding="utf-8")

    def tearDown(self):
        # Only the TemporaryDirectory created by this test is removed.
        self.temporary.cleanup()

    def write_zip(self):
        with zipfile.ZipFile(self.build / "polanieonline-qa.zip", "w") as archive:
            for name, content in self.files.items():
                archive.writestr(name, content)

    def ant(self, *properties):
        launcher = os.environ.get("STENDHAL_TEST_ANT_JAR")
        command = [JAVA, "-jar", launcher] if launcher else [shutil.which("ant") or "ant"]
        return subprocess.run(command + ["-noinput", "-f", str(self.project), *properties,
                                         "dist_client_archives"],
                              cwd=self.root, capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=120)

    def test_tar_contents_modes_and_optional_real_rar_match_canonical_zip(self):
        result = self.ant()
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        with tarfile.open(self.build / "polanieonline-qa.tar.gz") as archive:
            actual = {entry.name: archive.extractfile(entry).read()
                      for entry in archive.getmembers() if entry.isfile()}
            self.assertEqual(actual, self.files)
            self.assertEqual(stat.S_IMODE(archive.getmember("polanieonline-starter.jar").mode), 0o755)
            self.assertEqual(stat.S_IMODE(archive.getmember("polanieonline-starter.exe").mode), 0o755)
        if RAR:
            destination = self.root / "rar extraction"
            destination.mkdir()
            checked = subprocess.run([RAR, "x", "-cfg-", "-idq", "-y",
                                      str(self.build / "polanieonline-qa.rar"), str(destination) + os.sep],
                                     capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=60)
            self.assertEqual(checked.returncode, 0, checked.stdout + checked.stderr)
            self.assertEqual({str(path.relative_to(destination)).replace("\\", "/"): path.read_bytes()
                              for path in destination.rglob("*") if path.is_file()}, self.files)

    @unittest.skipUnless(RAR, "RAR writer not available")
    def test_repacking_replaces_stale_rar_entries(self):
        self.files["removed.txt"] = b"must not survive next release"
        self.write_zip()
        first = self.ant(f"-Ddist.rar.executable={RAR}", "-Ddist.rar.required=true")
        self.assertEqual(first.returncode, 0, first.stdout + first.stderr)
        del self.files["removed.txt"]
        self.write_zip()
        second = self.ant(f"-Ddist.rar.executable={RAR}", "-Ddist.rar.required=true")
        self.assertEqual(second.returncode, 0, second.stdout + second.stderr)
        with tarfile.open(self.build / "polanieonline-qa.tar.gz") as archive:
            self.assertEqual({entry.name: archive.extractfile(entry).read()
                              for entry in archive.getmembers() if entry.isfile()}, self.files)
        listing = subprocess.run([RAR, "lb", "-cfg-", str(self.build / "polanieonline-qa.rar")],
                                 capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=60)
        self.assertEqual(listing.returncode, 0, listing.stdout + listing.stderr)
        self.assertNotIn("removed.txt", listing.stdout)

    def test_invalid_explicit_rar_tool_fails_clearly(self):
        result = self.ant(f"-Ddist.rar.executable={self.root / 'not-installed.exe'}")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("RAR executable", result.stdout + result.stderr)
        self.assertFalse((self.build / "polanieonline-qa.rar").exists())

    def test_failing_rar_process_does_not_publish_a_fake_archive(self):
        result = self.ant(f"-Ddist.rar.executable={JAVA}")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("RAR process", result.stdout + result.stderr)
        self.assertFalse((self.build / "polanieonline-qa.rar").exists())

    def test_client_distribution_automatically_invokes_extra_archives(self):
        tree = ET.parse(ROOT / "buildtools/ant_modules/dist.xml")
        target = next(item for item in tree.getroot().findall("target")
                      if item.get("name") == "dist_client_binary")
        self.assertTrue(any(call.get("target") == "dist_client_archives"
                            for call in target.findall("antcall")))

    def test_missing_optional_rar_warns_and_required_rar_fails(self):
        compiled = self.ant()
        self.assertEqual(compiled.returncode, 0, compiled.stdout + compiled.stderr)
        environment = dict(os.environ, PATH="")
        # Exercise the portable PATH-only discovery with no installed writer.
        # This helper invocation launches no child process when no tool exists.
        command = [JAVA, "-Dos.name=Linux", "-cp", str(self.build / "release-tools"),
                   "CreateRarArchive", str(self.build / "client-archives-fixture"),
                   str(self.build / "optional.rar"), " "]
        (self.build / "client-archives-fixture").mkdir()
        (self.build / "optional.rar").write_bytes(b"old archive must not remain advertised")
        skipped = subprocess.run(command + ["false"], env=environment,
                                 capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=30)
        self.assertEqual(skipped.returncode, 0, skipped.stdout + skipped.stderr)
        self.assertIn("WARNING: RAR executable unavailable", skipped.stdout)
        self.assertFalse((self.build / "optional.rar").exists())
        required = subprocess.run(command + ["true"], env=environment,
                                  capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=30)
        self.assertNotEqual(required.returncode, 0)
        self.assertIn("RAR executable unavailable", required.stderr)


if __name__ == "__main__":
    unittest.main()
