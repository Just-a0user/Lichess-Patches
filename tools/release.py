#!/usr/bin/env python3
"""Releases for Morphe Manager, run by .github/workflows/build.yml on main.

Manager reads patches-bundle.json from main and offers an update when its version changes.

  release.py plan     before the build: picks the version, writes it to gradle.properties and says
                      in $GITHUB_OUTPUT whether there is something to release
  release.py manifest after the build: writes patches-bundle.json and the release notes
"""
import datetime
import json
import os
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REPO = os.environ.get("GITHUB_REPOSITORY", "Just-a0user/Lichess-Patches")
# What ends up in the bundle. A change elsewhere (README, workflows) is no update.
SOURCES = ["patches", "extensions", "gradle", "settings.gradle.kts"]
VERSION = re.compile(r"^version\s*=\s*(\S+)\s*$", re.M)


def git(*args):
    return subprocess.run(["git", *args], cwd=ROOT, check=True, capture_output=True, text=True).stdout.strip()


def version():
    return VERSION.search((ROOT / "gradle.properties").read_text()).group(1)


def notes(wanted):
    """The changelog's text for a version, or None."""
    text = (ROOT / "CHANGELOG.md").read_text()
    entry = re.search(r"^# \[?%s[\]\s].*?\n(.*?)(?=^# |\Z)" % re.escape(wanted), text, re.M | re.S)
    return entry.group(1).strip() if entry else None


def bump(tags):
    """The next free patch version, with a changelog entry made from the commits since the last release."""
    old = version()
    major, minor, patch = (int(part) for part in old.split("-")[0].split("."))
    while True:
        patch += 1
        new = f"{major}.{minor}.{patch}"
        if "v" + new not in tags:
            break
    path = ROOT / "gradle.properties"
    path.write_text(VERSION.sub("version = " + new, path.read_text(), count=1))
    if notes(new) is None:
        subjects = git("log", "--no-merges", "--reverse", "--format=%s", f"v{old}..HEAD", "--", *SOURCES).splitlines()
        lines = "\n".join("* " + subject for subject in subjects)
        path = ROOT / "CHANGELOG.md"
        path.write_text(f"# [{new}](https://github.com/{REPO}/compare/v{old}...v{new}) "
                        f"({datetime.date.today()})\n\n### Changes\n\n{lines}\n\n" + path.read_text())


def plan():
    tags = git("tag", "--list", "v*").split()
    release = True
    if "v" + version() in tags:
        release = subprocess.run(["git", "diff", "--quiet", "v" + version(), "HEAD", "--", *SOURCES],
                                 cwd=ROOT).returncode != 0
        if release:
            bump(tags)
    result = f"release={str(release).lower()}\nversion={version()}\n"
    print(result, end="")
    if "GITHUB_OUTPUT" in os.environ:
        with open(os.environ["GITHUB_OUTPUT"], "a") as output:
            output.write(result)


def manifest():
    current = version()
    text = notes(current) or "Version " + current
    (ROOT / "dist").mkdir(exist_ok=True)
    (ROOT / "dist" / "notes.md").write_text(text + "\n")
    (ROOT / "patches-bundle.json").write_text(json.dumps({
        "created_at": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%S"),
        "description": text,
        "download_url": f"https://github.com/{REPO}/releases/download/v{current}/ChessCoach-Patches-{current}.mpp",
        "signature_download_url": "",
        "version": current,
    }, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    {"plan": plan, "manifest": manifest}[sys.argv[1]]()
