import tempfile
import unittest
from pathlib import Path
from verify_release_policy import verify_source, verify_badging

SOURCE = """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
<uses-permission android:name="android.permission.INTERNET"/>
<uses-permission android:name="android.permission.RECORD_AUDIO"/>
<uses-feature android:name="android.hardware.microphone" android:required="false"/>
<application android:allowBackup="false" android:usesCleartextTraffic="false">
<activity android:name=".MainActivity" android:exported="true"/>
</application></manifest>"""
APK = """uses-permission: name='android.permission.INTERNET'
uses-permission: name='android.permission.RECORD_AUDIO'
uses-permission: name='android.permission.WAKE_LOCK'
"""

class ReleasePolicyTest(unittest.TestCase):
    def check(self, source):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "manifest.xml"
            path.write_text(source, encoding="utf-8")
            return verify_source(path)
    def test_baseline(self):
        self.assertEqual(2, len(self.check(SOURCE)))
        self.assertEqual(3, len(verify_badging(APK)))
    def test_source_flags_and_permissions(self):
        for changed in (
            SOURCE.replace('allowBackup="false"', 'allowBackup="true"'),
            SOURCE.replace('usesCleartextTraffic="false"', 'usesCleartextTraffic="true"'),
            SOURCE.replace('required="false"', 'required="true"'),
            SOURCE.replace('</application>', '<service android:name=".Unexpected" android:exported="true"/></application>'),
            SOURCE.replace('</manifest>', '<uses-permission android:name="android.permission.CAMERA"/></manifest>'),
        ):
            with self.assertRaises(ValueError):
                self.check(changed)
    def test_apk_denylist_and_missing(self):
        with self.assertRaises(ValueError):
            verify_badging(APK + "uses-permission: name='android.permission.MANAGE_EXTERNAL_STORAGE'\n")
        with self.assertRaises(ValueError):
            verify_badging(APK.replace("android.permission.RECORD_AUDIO", "android.permission.ACCESS_FINE_LOCATION"))
        with self.assertRaises(ValueError):
            verify_badging("")
if __name__ == "__main__":
    unittest.main()
