#!/usr/bin/env python3
"""Require execution evidence for critical JVM suites; no Android device claims."""
from pathlib import Path
import argparse
import xml.etree.ElementTree as ET

REQUIRED = {
    "ProviderPolicyTest", "PexelsIntegrationTest", "MediaIntegrityRegressionTest",
    "ProjectBackupTest", "ProjectAudioStoreTest", "CreativeSettingsTest",
    "CrossDissolvePolicyTest", "StudioProxyPolicyTest", "ExportPolicyTest",
    "UniversalAssetsTest", "ScienceCatalogTest", "ArchiveCatalogTest",
    "OpenverseImagesTest", "OpenverseAudioTest", "ImageVideoPolicyTest",
    "HeritageCatalogTest", "SourceDirectoryTest", "AssetReferenceTest",
    "Phase4RegressionTest", "CatalogDiagnosticsTest", "MediaIngestionTest", "CommonsImageImportTest", "MixedTimelineTest", "UrlVideoPolicyTest", "UrlRemoteRangePolicyTest", "PublisherMediaManifestTest", "SharedMediaLinkTest", "HlsVodPolicyTest", "HlsExportPolicyTest", "HlsRangePolicyTest", "SpeedExportPolicyTest", "BrowserMediaPolicyTest", "DashVodPolicyTest", "BrowserPrivacyPolicyTest", "AudioExtractionPolicyTest", "LocalFilterPolicyTest", "LocalConversionPolicyTest",
}

def verify(directory, required=REQUIRED):
    found = {}
    for path in sorted(directory.glob("TEST-*.xml")):
        suite = ET.parse(path).getroot()
        name = suite.attrib.get("name", "").rsplit(".", 1)[-1]
        if name not in required:
            continue
        if name in found:
            raise ValueError("Duplicate required suite: " + name)
        tests, failures, errors, skipped = (int(suite.attrib.get(k, "0")) for k in ("tests","failures","errors","skipped"))
        if tests <= 0 or failures or errors or skipped:
            raise ValueError("Required suite did not fully pass: " + name)
        cases = suite.findall("testcase")
        if len(cases) != tests or any(c.find(tag) is not None for c in cases for tag in ("failure","error","skipped")):
            raise ValueError("Incomplete testcase evidence: " + name)
        found[name] = tests
    missing = required - found.keys()
    if missing:
        raise ValueError("Missing required suites: " + ", ".join(sorted(missing)))
    return found

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("directory", type=Path)
    args = parser.parse_args()
    found = verify(args.directory)
    print("Critical regression suites: PASS")
    for name, tests in sorted(found.items()):
        print(f"{name}: {tests} passed")
    print("Required suites:", len(found))
    print("Required test cases:", sum(found.values()))
    print("Scope: JVM test report evidence only. Live API, device, performance and public release not verified.")

if __name__ == "__main__":
    main()
