"""Offline dry runs. No credentials, network, or real gcloud commands."""
import contextlib
import io
import json
from pathlib import Path
import subprocess
import unittest
from unittest.mock import patch

import deploy


class DeployTest(unittest.TestCase):
    def test_new_then_existing(self):
        for existing in (False, True):
            with self.subTest(existing=existing):
                calls = []
                secret = "dummy" * 7

                def run(cmd, **opts):
                    self.assertEqual(cmd[:4], ["gcloud", "--quiet", "--project", "example-project"])
                    self.assertNotIn(secret, " ".join(cmd))
                    args = cmd[4:]
                    calls.append(args)
                    result = ""
                    status = 0
                    if not opts["check"]:
                        status = 0 if existing else 1
                    elif args[:2] == ["projects", "describe"]:
                        result = "123456789"
                    elif args[0] == "billing":
                        result = "True"
                    elif args[:3] == ["run", "services", "describe"]:
                        result = json.dumps({"spec":{"template":{"spec":{"containers":[{"env":[
                            {"name":"PK_INVITES","value":hashes},{"name":"PK_TOTAL","value":"30"},
                            {"name":"PK_PER_INVITE","value":"1"},{"name":"PK_BUCKET","value":"pocketkb-usage-123456789"}
                        ]}]}}}}) if "--format=json" in args else "images"
                    elif args[:3] == ["storage", "buckets", "describe"]:
                        result = json.dumps({"projectNumber": "123456789", "iamConfiguration": {
                            "publicAccessPrevention": "enforced"}})
                    elif args[:2] == ["storage", "cp"]:
                        self.assertIn("--if-generation-match=0", args)
                        self.assertEqual(json.loads(opts["input"])["used"], {})
                    elif args[:3] == ["secrets", "create", deploy.API_SECRET]:
                        self.assertEqual(opts["input"], secret)
                    elif args[:3] == ["secrets", "versions", "access"]:
                        result = json.dumps(["a"*32, "b"*32])
                    elif args[:2] == ["run", "deploy"]:
                        root = Path(args[args.index("--source")+1])
                        self.assertEqual({p.relative_to(root).as_posix() for p in root.rglob("*") if p.is_file()},
                            {"Dockerfile", "opening-image.js", "cloud-run/quota.js", "cloud-run/service.js"})
                        self.assertIn("--set-secrets=GEMINI_API_KEY=pocketkb-gemini:latest", args)
                        self.assertNotIn("PK14.", str(args))
                    return subprocess.CompletedProcess(cmd, status, result)

                hashes = ".".join(f"{x:064x}" for x in range(30))
                with patch("subprocess.run", side_effect=run), patch("builtins.input", return_value="example-project"), \
                        patch("getpass.getpass", return_value=secret) as key, patch("pathlib.Path.read_text", return_value=hashes), \
                        contextlib.redirect_stdout(io.StringIO()) as output:
                    deploy.deploy("example-project")
                self.assertEqual(key.call_count, int(not existing))
                self.assertNotIn(secret, output.getvalue())
                self.assertTrue(any("PK_PER_INVITE=1," in str(a) and hashes in str(a) for a in calls))
                self.assertEqual(sum(a[:2] == ["storage", "cp"] for a in calls), int(not existing))
                self.assertEqual(sum(a[:2] == ["run", "deploy"] for a in calls), 1)

    def test_no_billing_stops_before_writes(self):
        with patch("subprocess.run", side_effect=[subprocess.CompletedProcess([], 0, v)
                                                   for v in ["123456789", "False"]]) as run:
            with self.assertRaisesRegex(RuntimeError, "帳單"):
                deploy.deploy("example-project")
            self.assertEqual(run.call_count, 2)


if __name__ == "__main__":
    unittest.main()
