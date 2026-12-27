"""Resolve the checked-in release track without changing the Android build code."""
import re
import sys
from pathlib import Path

CONFIG = Path(__file__).resolve().parents[1] / "release-version.txt"


def version_name(track: str, build: str) -> str:
    if not re.fullmatch(r"[1-9][0-9]{0,8}", build):
        raise ValueError("Invalid Android build code")
    if track == "stable":
        return f"0.2.{build}"
    if re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+-beta\.[1-9][0-9]*", track) and len(track) <= 64:
        return track
    raise ValueError("Expected stable or a version such as 0.3.0-beta.1")


if __name__ == "__main__":
    try:
        if len(sys.argv) != 2:
            raise ValueError("Usage: release_version.py BUILD_CODE")
        print(version_name(CONFIG.read_text(encoding="utf-8").strip(), sys.argv[1]))
    except (ValueError, OSError) as exc:
        sys.exit(str(exc))
