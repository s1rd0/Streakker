import hashlib
import tempfile
import unittest
from pathlib import Path
from unittest.mock import call, patch

import publish
from plan import Plan


class Releases(unittest.TestCase):
    def setUp(self):
        self.build = Plan("Stable", 23, "1.10.0-alpha.1")
        self.sha = "a" * 40
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        apk = Path(folder.name) / "Streakker.apk"
        apk.write_bytes(b"fixture")
        self.digest = hashlib.sha256(apk.read_bytes()).hexdigest()
        self.asset = dict(name=apk.name, size=apk.stat().st_size, state="uploaded",
                          digest=f"sha256:{self.digest}",
                          browser_download_url=f"{publish.WEB}/releases/download/v1.10.0-alpha.1/Streakker.apk")
        self.draft = dict(id=45, tag_name="v1.10.0-alpha.1", target_commitish=self.sha, assets=[],
                          author={"login": "github-actions[bot]"}, draft=True, prerelease=True,
                          body=f"{self.digest}\n<!-- streakker-build:23 -->")
        self.uploaded = dict(self.draft, assets=[self.asset])
        self.public = dict(self.uploaded, draft=False, html_url=f"{publish.WEB}/releases/tag/v1.10.0-alpha.1")
        for key, value in (("APK", apk), ("git", lambda *_: "b" * 40)):
            p = patch.object(publish, key, value)
            p.start()
            self.addCleanup(p.stop)

    @patch("publish.api")
    @patch("publish.subprocess.run")
    def test_signed_alpha_has_metadata_and_only_goes_live_after_verification(self, upload, api):
        api.side_effect = [[], self.draft, self.uploaded, self.public, {"object": {"sha": self.sha}}]
        publish.release(self.build, self.sha, self.digest)
        creation = api.call_args_list[1].kwargs
        self.assertTrue(creation["draft"] and creation["prerelease"])
        self.assertEqual(creation["name"], "Streakker 1.10.0 Alpha 1")
        self.assertIn("<!-- streakker-build:23 -->", creation["body"])
        self.assertIn(self.digest, creation["body"])
        self.assertIn(self.asset["browser_download_url"], creation["body"])
        upload.assert_called_once()
        api.assert_any_call("releases/45", "PATCH", draft=False, prerelease=True, make_latest="false")
        self.assertEqual(api.call_args_list[-1], call("git/ref/tags/v1.10.0-alpha.1"))

    @patch("publish.api")
    def test_wrong_digest_prevents_publication(self, api):
        api.return_value = [dict(self.uploaded, assets=[dict(self.asset, digest="sha256:" + "0" * 64)])]
        with self.assertRaises(RuntimeError):
            publish.release(self.build, self.sha, self.digest)
        self.assertEqual(api.call_count, 1)

    @patch("publish.api")
    def test_maintainer_draft_and_existing_public_tag_are_protected(self, api):
        for other in (dict(self.draft, author={"login": "maintainer"}),
                      dict(self.public, target_commitish="b" * 40)):
            api.reset_mock()
            api.return_value = [other]
            with self.assertRaises(RuntimeError):
                publish.release(self.build, self.sha, self.digest)
            self.assertEqual(api.call_count, 1)

    @patch("publish.api")
    def test_promote_each_tier_only_as_far_as_tested(self, api):
        api.return_value = {"object": {"sha": self.sha}}
        for tier, branches in (("Master", []), ("Nightly", ["Nightly"]), ("Stable", ["Nightly", "Stable"])):
            api.reset_mock()
            publish.advance(Plan(tier, 23, self.build.name), self.sha)
            self.assertEqual(api.call_args_list, [
                call(f"git/refs/heads/{name}", "PATCH", sha=self.sha, force=False) for name in branches
            ])

    @patch("publish.advance")
    @patch("publish.release", side_effect=RuntimeError("upload failed"))
    @patch("publish.candidate")
    def test_failed_release_never_moves_the_branches(self, candidate, release, advance):
        candidate.return_value = self.build
        with patch.dict(publish.os.environ, {
            "GITHUB_REPOSITORY": publish.REPO, "GITHUB_REF": "refs/heads/Master",
            "GITHUB_SHA": "b" * 40, "TIER": self.build.tier, "CODE": str(self.build.code),
            "VERSION": self.build.name, "SIGNED_DIGEST": self.digest,
        }), self.assertRaisesRegex(RuntimeError, "upload failed"):
            publish.main()
        release.assert_called_once()
        advance.assert_not_called()
