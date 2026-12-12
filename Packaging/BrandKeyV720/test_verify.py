"""Run with a local, private Brand Key package as the only argument."""
import sys
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from verify import verify

archive = None


class BaselineTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if archive is None:
            raise unittest.SkipTest("Run test_verify.py with the private ZIP path")
        cls.data = archive.read_bytes()

    def test_actual_package(self):
        result = verify(self.data)
        self.assertEqual(len(result['classes']), 5)
        self.assertEqual(result['manifest'], 203)

    def test_swapped_parts(self):
        with self.assertRaisesRegex(ValueError, 'Wrong baseline'):
            verify(self.data[25000000:] + self.data[:25000000])

    def test_truncated(self):
        with self.assertRaisesRegex(ValueError, 'length'):
            verify(self.data[:-1])

    def test_runtime_changed_after_extraction(self):
        verify(self.data)
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            with ZipFile(archive) as package:
                package.extractall(root)
            (root / 'Tool Xiang/Runtime.dat').write_bytes(b'changed')
            with self.assertRaisesRegex(ValueError, 'Changed: Tool Xiang/Runtime.dat'):
                verify(self.data, root)


if __name__ == '__main__':
    archive = Path(sys.argv.pop(1))
    unittest.main()
