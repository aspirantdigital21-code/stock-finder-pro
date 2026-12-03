#!/usr/bin/env python3
"""Internal candidate checks; not a vulnerability scan or public release approval."""
import argparse
import re
from pathlib import Path
import xml.etree.ElementTree as ET

ANDROID = "{http://schemas.android.com/apk/res/android}"
EXPECTED_SOURCE = {"android.permission.INTERNET", "android.permission.RECORD_AUDIO"}
BLOCKED = {
    "android.permission.MANAGE_EXTERNAL_STORAGE", "android.permission.READ_EXTERNAL_STORAGE",
    "android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.READ_MEDIA_IMAGES",
    "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO",
    "android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION",
    "android.permission.ACCESS_BACKGROUND_LOCATION", "android.permission.READ_CONTACTS",
    "android.permission.READ_SMS", "android.permission.CAMERA",
    "android.permission.REQUEST_INSTALL_PACKAGES", "android.permission.QUERY_ALL_PACKAGES",
    "android.permission.SYSTEM_ALERT_WINDOW", "android.permission.FOREGROUND_SERVICE_MICROPHONE",
}

def require(condition, message):
    if not condition:
        raise ValueError(message)

def verify_source(path):
    manifest = ET.parse(path).getroot()
    app = manifest.find("application")
    require(app is not None, "Missing application manifest")
    require(app.get(ANDROID + "allowBackup") == "false", "Backup must remain disabled")
    require(app.get(ANDROID + "usesCleartextTraffic") == "false", "Cleartext must remain disabled")
    require(app.get(ANDROID + "debuggable") != "true", "Do not hard-code debuggable in source")
    perms = {p.get(ANDROID + "name") for p in manifest if p.tag.startswith("uses-permission")}
    require(perms == EXPECTED_SOURCE, "Source permission set changed; explicit review required")
    microphone = [x for x in manifest.findall("uses-feature") if x.get(ANDROID + "name") == "android.hardware.microphone"]
    require(len(microphone) == 1 and microphone[0].get(ANDROID + "required") == "false", "Microphone must remain optional")
    for child in app:
        if child.tag not in {"activity", "activity-alias", "service", "receiver", "provider"}:
            continue
        if child.get(ANDROID + "exported") == "true":
            require(child.tag == "activity" and child.get(ANDROID + "name") == ".MainActivity", "Unexpected exported source component")
    return perms

def verify_badging(text):
    perms = set(re.findall(r"^uses-permission(?:-sdk-23)?: name='([^']+)'", text, flags=re.MULTILINE))
    require(EXPECTED_SOURCE <= perms, "APK missing expected permissions")
    require(not (BLOCKED & perms), "APK contains disallowed permissions: " + ", ".join(sorted(BLOCKED & perms)))
    return perms

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--manifest", type=Path, required=True)
    parser.add_argument("--badging", type=Path)
    args = parser.parse_args()
    source = verify_source(args.manifest)
    print("Source manifest policy: PASS")
    print("Source permissions:", ", ".join(sorted(source)))
    if args.badging:
        actual = verify_badging(args.badging.read_text(encoding="utf-8"))
        print("APK permission guard: PASS")
        print("APK permissions (including dependency-added permissions):")
        for permission in sorted(actual):
            print(" -", permission)
        print("Additional permissions for human review:", ", ".join(sorted(actual-source)) or "none")
    print("Scope: source manifest flags and selected APK permission denylist only.")
    print("Not a full merged-component, runtime security or vulnerability audit.")
    print("Public distribution: NOT APPROVED; device and provider gates outstanding.")

if __name__ == "__main__":
    main()
