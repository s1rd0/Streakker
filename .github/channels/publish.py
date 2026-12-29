"""Publish a verified, signed build before advancing the tested branches."""
import hashlib
import json
import os
import subprocess
from pathlib import Path

from plan import Plan, candidate, git

REPO = "s1rd0/Streakker"
WEB = f"https://github.com/{REPO}"
APK = Path("Streakker.apk")


def api(path, method="GET", **data):
    args = ["gh", "api", "--method", method, f"repos/{REPO}/{path}"]
    return json.loads(subprocess.check_output(
        args + (["-H", "Content-Type: application/json", "--input", "-"] if data else []),
        input=json.dumps(data).encode() if data else None,
    ))


def display(version):
    number, suffix = version.split("-")
    tier, index = suffix.split(".")
    return f"{number} {tier.title()} {index}"


def notes(build, digest):
    tag = "v" + build.name
    preview = build.tier != "Stable"
    guide = f"{WEB}/blob/{tag}/docs"
    previous = git("rev-parse", "origin/Stable")
    text = [
        '<p align="center"><picture>',
        f'<source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/{REPO}/{tag}/docs/streakker-dark.svg">',
        f'<img src="https://raw.githubusercontent.com/{REPO}/{tag}/docs/streakker-light.svg" width="220" alt="Streakker">',
        '</picture></p>',
        '',
        f"**[Download Streakker {display(build.name)} for Android 8.0+]({WEB}/releases/download/{tag}/{APK.name})**"
        f" · [English guide]({guide}/guide.md) · [Instrukcja po polsku]({guide}/guide.pl.md)",
        '',
    ]
    if preview:
        text += [f"**{build.tier} preview.** This build may have bugs. Switching to Stable will offer an update only when its build number is higher.", ""]
    else:
        text += ["This preview passed the full Stable test suite. You may still encounter bugs.", ""]
    info = Path("docs/releases", build.name + ".md")
    if info.exists():
        text += [info.read_text(encoding="utf-8").strip(), ""]
    text += [
        f"[Changes since the last stable release]({WEB}/compare/{previous}...{tag})",
        "",
        f"{build.tier} · Android build {build.code} · Signed with the same development key as 1.9.3.",
        "",
        f"**APK SHA-256** `{digest}`",
        f"<!-- streakker-build:{build.code} -->",
    ]
    return "\n".join(text)


def release(build, sha, digest):
    tag = "v" + build.name
    # Stable is a testing channel. Its current Alpha and Beta releases are prereleases too.
    preview = "-" in build.name
    found = [r for r in api("releases?per_page=30") if r["tag_name"] == tag]
    if found:
        result, = found
        if result["prerelease"] != preview:
            raise RuntimeError("The tag is already in use for a different build")
        if result["draft"]:
            # Only resume our own incomplete, unpublished upload. Never repurpose a maintainer's draft.
            if (result["author"]["login"] != "github-actions[bot]" or
                    f"<!-- streakker-build:{build.code} -->" not in result["body"]):
                raise RuntimeError("A different draft owns this tag")
            if not result["assets"]:
                result = api(f"releases/{result['id']}", "PATCH",
                             target_commitish=sha, body=notes(build, digest))
        if result["target_commitish"] != sha:
            raise RuntimeError("The tag is already in use for a different commit")
    else:
        result = api("releases", "POST", tag_name=tag, target_commitish=sha,
                     name="Streakker " + display(build.name), draft=True, prerelease=preview,
                     body=notes(build, digest))
    rid = result["id"]
    if result["draft"] and not result["assets"]:
        url = f"https://uploads.github.com/repos/{REPO}/releases/{rid}/assets?name={APK.name}"
        subprocess.run(["gh", "api", "--silent", "--method", "POST", url, "--input", str(APK),
                        "-H", "Content-Type: application/vnd.android.package-archive"], check=True)
        result = api(f"releases/{rid}")
    asset, = result["assets"]
    if (asset["name"] != APK.name or asset["state"] != "uploaded"
            or asset["size"] != APK.stat().st_size or asset["digest"] != f"sha256:{digest}"
            or digest not in result["body"] or f"<!-- streakker-build:{build.code} -->" not in result["body"]):
        raise RuntimeError("GitHub asset does not match the signed APK")
    if result["draft"]:
        result = api(f"releases/{rid}", "PATCH", draft=False, prerelease=preview,
                     make_latest="false" if preview else "true")
    if (result["draft"] or result["prerelease"] != preview or
            result["assets"][0]["browser_download_url"] != f"{WEB}/releases/download/{tag}/{APK.name}"):
        raise RuntimeError("Release is not ready")
    if api(f"git/ref/tags/{tag}")["object"]["sha"] != sha:
        raise RuntimeError("Tag does not point to the tested commit")
    print(result["html_url"])


def advance(build, sha):
    # No force pushes. Each channel advances only after the APK is publicly available.
    for branch in {"Master": (), "Nightly": ("Nightly",), "Stable": ("Nightly", "Stable")}[build.tier]:
        updated = api(f"git/refs/heads/{branch}", "PATCH", sha=sha, force=False)
        if updated["object"]["sha"] != sha:
            raise RuntimeError("Branch update failed")
        print(branch, sha)


def main():
    sha = os.environ["GITHUB_SHA"]
    build = Plan(os.environ["TIER"], int(os.environ["CODE"]), os.environ["VERSION"])
    if (os.environ["GITHUB_REPOSITORY"] != REPO or os.environ["GITHUB_REF"] != "refs/heads/Master"
            or git("rev-parse", "HEAD") != sha or candidate() != build):
        raise RuntimeError("The release plan has changed")
    digest = hashlib.sha256(APK.read_bytes()).hexdigest()
    if digest != os.environ["SIGNED_DIGEST"]:
        raise RuntimeError("APK changed after signing")
    release(build, sha, digest)
    advance(build, sha)


if __name__ == "__main__":
    main()
