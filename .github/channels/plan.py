"""Compute ordered Android builds from the first-parent history of Master."""
import os
import re
import subprocess
from dataclasses import dataclass

BASE = "v1.9.3"
BASE_CODE = 14
NIGHTLY_CHANGES = 3
STABLE_CHANGES = 9
STABLE_TAG = re.compile(r"v(\d+)\.(\d+)\.(\d+)(?:-(alpha|beta)\.([1-9]\d*))?")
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


def plan(revision, nightly_gap, stable_gap, previous, stage="alpha"):
    if not 0 <= nightly_gap <= stable_gap <= revision:
        raise ValueError("Check ancestry of the three channels")
    match = STABLE_TAG.fullmatch(previous)
    if not match:
        raise ValueError("Stable must have a version tag")
    major, minor, patch = map(int, match.groups()[:3])
    old_stage, old_number = match.groups()[3:]
    if stage not in ("alpha", "beta") or (old_stage == "beta" and stage == "alpha"):
        raise ValueError("Keep the current stage or advance from alpha to beta")
    if old_stage:
        version = f"{major}.{minor}.{patch}"
    else:
        version = "1.10.0" if previous == BASE else f"{major}.{minor}.{patch+1}"
    code = BASE_CODE + revision
    if stable_gap >= STABLE_CHANGES:
        serial = int(old_number) + 1 if old_stage == stage else 1
        return Plan("Stable", code, f"{version}-{stage}.{serial}")
    tier = "Nightly" if nightly_gap >= NIGHTLY_CHANGES else "Master"
    return Plan(tier, code, f"{version}-{tier.lower()}.{code}")


def candidate():
    git("merge-base", "--is-ancestor", "origin/Stable", "origin/Nightly")
    tags = git("tag", "--points-at", "origin/Stable").splitlines()
    stable, = [v for v in tags if STABLE_TAG.fullmatch(v)]
    stage = os.environ.get("STABLE_STAGE") or ("beta" if "-beta." in stable else "alpha")
    return plan(changes(BASE), changes("origin/Nightly"), changes("origin/Stable"), stable, stage)


def should_publish(before, resume):
    if before:
        return changes(before) > 0
    if not resume or not changes(BASE):
        return False
    # A maintainer can recover after a test-only fix, but a second manual
    # dispatch must never reuse the same version code for a different build.
    last_app = git("log", "--first-parent", "-1", "--format=%H", "--", *APP)
    return not git("tag", "--contains", last_app, "--merged", "HEAD", "--list", "v*")


if __name__ == "__main__":
    build = candidate()
    # A docs-only push can validate the scripts but never creates an APK release.
    before = os.environ.get("BEFORE")
    publish = should_publish(before, os.environ.get("PUBLISH_PENDING") == "true")
    full = build.tier == "Stable" or not publish or not before
    print(build, "publish", publish, "full tests", full)
    with open(os.environ["GITHUB_OUTPUT"], "a") as out:
        for key, value in vars(build).items():
            print(f"{key}={value}", file=out)
        print(f"publish={str(publish).lower()}", file=out)
        print(f"full={str(full).lower()}", file=out)
