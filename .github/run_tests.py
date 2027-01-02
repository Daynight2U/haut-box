"""Retry Robolectric dependency downloads only when all test failures are I/O errors."""

from pathlib import Path
import subprocess
import time
import xml.etree.ElementTree as ET


def download_failures_only(reports):
    found = False
    for report in reports.glob("TEST-*.xml"):
        for failure in ET.parse(report).iter():
            if failure.tag not in ("failure", "error"):
                continue
            trace = failure.text or ""
            if "MavenArtifactFetcher" not in trace or not any(
                cause in trace for cause in ("java.io.IOException", "Caused by: java.net.")
            ):
                return False
            found = True
    return found


def main():
    reports = Path("app/build/test-results/testDebugUnitTest")
    for attempt in range(3):
        result = subprocess.run(["./gradlew", "testDebugUnitTest", "--no-daemon"])
        if result.returncode == 0 or attempt == 2 or not download_failures_only(reports):
            return result.returncode
        delay = 10 * (attempt + 1)
        print(f"::warning::Robolectric dependency download failed. Retrying in {delay}s.", flush=True)
        time.sleep(delay)


if __name__ == "__main__":
    raise SystemExit(main())
