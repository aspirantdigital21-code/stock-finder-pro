import tempfile
import unittest
from pathlib import Path
from verify_regression_suites import verify

class RegressionEvidenceTest(unittest.TestCase):
    def check(self, xml, required={"Sample"}):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder)
            (path / "TEST-Sample.xml").write_text(xml, encoding="utf-8")
            return verify(path, required)
    def test_pass(self):
        self.assertEqual({"Sample": 1}, self.check('<testsuite name="example.Sample" tests="1" failures="0" errors="0" skipped="0"><testcase name="ok"/></testsuite>'))
    def test_missing_or_incomplete(self):
        for xml in (
            '<testsuite name="other" tests="1"><testcase/></testsuite>',
            '<testsuite name="Sample" tests="0"/>',
            '<testsuite name="Sample" tests="1" skipped="1"><testcase><skipped/></testcase></testsuite>',
            '<testsuite name="Sample" tests="1" failures="1"><testcase><failure/></testcase></testsuite>',
            '<testsuite name="Sample" tests="1" errors="1"><testcase><error/></testcase></testsuite>',
            '<testsuite name="Sample" tests="2"><testcase/></testsuite>',
        ):
            with self.assertRaises(ValueError):
                self.check(xml)
if __name__ == "__main__":
    unittest.main()
