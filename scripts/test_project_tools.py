"""Exercise destructive cleanup and archive boundaries using temporary fixtures."""
import contextlib
import io
from pathlib import Path
import tempfile
import unittest
import zipfile

import project_tools as tools


class ProjectToolsTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def put(self, relative, text="fixture"):
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)
        return path

    def test_clean_preserves_credentials_state_and_source(self):
        disposable = self.put("frontend/reliability-dashboard/node_modules/example/index.js")
        keep = [self.put(p) for p in (
            ".env", ".local/access.txt", ".local/workspace-tests.log",
            "terraform/terraform.tfstate", "terraform/.terraform.lock.hcl",
            "backend/reliability-platform/src/main/Application.java",
        )]
        with contextlib.redirect_stdout(io.StringIO()):
            tools.clean(self.root)
            self.assertTrue(disposable.exists())
            tools.clean(self.root, apply=True)
            tools.clean(self.root, apply=True)
        self.assertFalse(disposable.exists())
        self.assertTrue(all(p.exists() for p in keep))

    def test_symlink_ancestor_is_not_cleaned_or_packaged(self):
        external = self.root / "outside"
        external.mkdir()
        (external / "m2").mkdir()
        marker = external / "m2" / "keep"
        marker.write_text("keep")
        (self.root / ".local").symlink_to(external, target_is_directory=True)
        (self.root / "backend").symlink_to(external, target_is_directory=True)
        with contextlib.redirect_stdout(io.StringIO()):
            tools.clean(self.root, apply=True)
            archive = tools.package(self.root)
        self.assertTrue(marker.exists())
        with zipfile.ZipFile(archive) as contents:
            self.assertEqual(contents.namelist(), [])

    def test_archive_excludes_private_and_generated_files(self):
        keep = ["README.md", ".env.example", "terraform/.terraform.lock.hcl",
                "frontend/reliability-dashboard/package-lock.json", "scripts/start-local.sh"]
        omit = [".env", ".local/access.txt", "kubernetes/secrets.local.yaml", ".github/modernize/java-upgrade/hooks/session.json",
                "terraform/terraform.tfstate", "terraform/terraform.tfstate.backup",
                "terraform/private.auto.tfvars.json", "terraform/plan.tfplan",
                "terraform/.terraform/provider", "backend/reliability-platform/target/app.jar",
                "frontend/reliability-dashboard/node_modules/dependency/index.js",
                "docs/private.key", "docs/debug.log"]
        for name in keep + omit:
            self.put(name)
        with contextlib.redirect_stdout(io.StringIO()):
            archive = tools.package(self.root)
        with zipfile.ZipFile(archive) as contents:
            self.assertIsNone(contents.testzip())
            self.assertEqual(set(contents.namelist()), {"cloudproject/" + p for p in keep})


if __name__ == "__main__":
    unittest.main()
