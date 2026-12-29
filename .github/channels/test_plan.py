import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from plan import Plan, candidate, changes, git, plan, should_publish


class Channels(unittest.TestCase):
    def test_previews_and_promotions(self):
        self.assertEqual(plan(1, 1, 1, "v1.9.3"), Plan("Master", 15, "1.10.0-master.15"))
        self.assertEqual(plan(3, 3, 3, "v1.9.3"), Plan("Nightly", 17, "1.10.0-nightly.17"))
        self.assertEqual(plan(8, 2, 8, "v1.9.3").tier, "Master")
        self.assertEqual(plan(9, 3, 9, "v1.9.3"), Plan("Stable", 23, "1.10.0-alpha.1"))
        self.assertEqual(plan(10, 1, 1, "v1.10.0-alpha.1"), Plan("Master", 24, "1.10.0-master.24"))
        self.assertEqual(plan(21, 4, 12, "v1.10.0-alpha.1"), Plan("Stable", 35, "1.10.0-alpha.2"))

    def test_beta_starts_at_one_and_cannot_revert_silently(self):
        self.assertEqual(plan(18, 3, 9, "v1.10.0-alpha.3", "beta").name, "1.10.0-beta.1")
        self.assertEqual(plan(27, 3, 9, "v1.10.0-beta.1", "beta").name, "1.10.0-beta.2")
        with self.assertRaises(ValueError):
            plan(36, 3, 9, "v1.10.0-beta.2", "alpha")

    def test_reject_unknown_base_or_divergent_branches(self):
        with self.assertRaises(ValueError):
            plan(8, 6, 3, "v1.9.3")
        with self.assertRaises(ValueError):
            plan(8, 1, 3, "v1.10.0-master.16")

    def test_real_history_ignores_docs_tests_and_merged_side_commits(self):
        with tempfile.TemporaryDirectory() as repo, patch.dict(os.environ, {"GIT_CONFIG_NOSYSTEM": "1"}):
            original = os.getcwd()
            os.chdir(repo)
            try:
                git("init", "-q", "-b", "Master")
                git("config", "user.name", "Channel test")
                git("config", "user.email", "test@example.invalid")
                git("config", "commit.gpgsign", "false")

                def commit(name):
                    path = Path(name)
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_text(name)
                    git("add", name)
                    git("commit", "-qm", name)

                commit("app/src/main/base")
                git("tag", "v1.9.3")
                for tier in ("Stable", "Nightly"):
                    git("update-ref", f"refs/remotes/origin/{tier}", "HEAD")
                commit("docs/readme.md")
                commit("app/src/test/a")
                self.assertEqual(changes("v1.9.3"), 0)
                self.assertFalse(should_publish("v1.9.3", False))
                self.assertFalse(should_publish(None, True))
                git("switch", "-qc", "feature")
                commit("app/src/main/a")
                commit("app/src/main/b")
                git("switch", "-q", "Master")
                git("merge", "--no-ff", "-qm", "One change", "feature")
                self.assertEqual(changes("v1.9.3"), 1)
                for n in range(2, 10):
                    commit(f"app/src/main/change{n}")
                    build = candidate()
                    self.assertEqual(build.code, 14 + n)
                    if n % 3 == 0:
                        self.assertEqual(build.tier, "Stable" if n == 9 else "Nightly")
                        git("update-ref", "refs/remotes/origin/Nightly", "HEAD")
                    else:
                        self.assertEqual(build.tier, "Master")
                git("tag", "v1.10.0-alpha.1")
                git("update-ref", "refs/remotes/origin/Stable", "HEAD")
                self.assertFalse(should_publish(None, True))
                commit("app/build.gradle.kts")
                self.assertEqual(candidate().name, "1.10.0-master.24")
                self.assertTrue(should_publish("HEAD~1", False))
                commit("app/src/androidTest/fix")
                self.assertFalse(should_publish("HEAD~1", False))
                self.assertFalse(should_publish(None, False))
                self.assertTrue(should_publish(None, True))
                git("tag", "v1.10.0-master.24")
                commit("docs/readme.pl.md")
                self.assertFalse(should_publish(None, True))
            finally:
                os.chdir(original)
