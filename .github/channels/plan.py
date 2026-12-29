"""Compute ordered Android builds from the first-parent history of Master."""
import os
import re
import subprocess
from dataclasses import dataclass

BASE = "v1.9.3"
BASE_CODE = 14
NIGHTLY_CHANGES = 3
STABLE_CHANGES = 9
APP = ("app/src/main", "app/build.gradle.kts", "build.gradle.kts", "settings.gradle.kts",
       "gradle.properties", "gradle/wrapper", "gradle/libs.versions.toml")


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def changes(base, head="HEAD"):
    git("merge-base", "--is-ancestor", base, head)
    return int(git("rev-list", "--first-parent", "--count", f"{base}..{head}", "--", *APP))


@dataclass(frozen=True)
class Plan:
    tier: str
    code: int
    name: str


def plan(revision, nightly_gap, stable_gap, previous):
    if not 0 <= nightly_gap <= stable_gap <= revision:
        raise ValueError("Check ancestry of the three channels")
    match = re.fullmatch(r"v(\d+)\.(\d+)\.(\d+)", previous)
    if not match:
        raise ValueError("Stable must have a version tag")
    major, minor, patch = map(int, match.groups())
    version = "1.10.0" if previous == BASE else f"{major}.{minor}.{patch+1}"
    code = BASE_CODE + revision
    if stable_gap >= STABLE_CHANGES:
        return Plan("Stable", code, version)
    tier = "Nightly" if nightly_gap >= NIGHTLY_CHANGES else "Master"
    return Plan(tier, code, f"{version}-{tier.lower()}.{code}")


def candidate():
    git("merge-base", "--is-ancestor", "origin/Stable", "origin/Nightly")
    tags = git("tag", "--points-at", "origin/Stable").splitlines()
    stable, = [v for v in tags if re.fullmatch(r"v\d+\.\d+\.\d+", v)]
    return plan(changes(BASE), changes("origin/Nightly"), changes("origin/Stable"), stable)


if __name__ == "__main__":
    build = candidate()
    # A docs-only push can validate the scripts but never creates an APK release.
    before = os.environ.get("BEFORE")
    publish = bool(before and changes(before))
    full = build.tier == "Stable" or not publish
    print(build, "publish", publish, "full tests", full)
    with open(os.environ["GITHUB_OUTPUT"], "a") as out:
        for key, value in vars(build).items():
            print(f"{key}={value}", file=out)
        print(f"publish={str(publish).lower()}", file=out)
        print(f"full={str(full).lower()}", file=out)
