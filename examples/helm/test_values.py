"""Render both overlays with the official chart. No cluster or agent downloads."""
from pathlib import Path
import os
import subprocess
import sys
import tempfile
import unittest

import yaml

CHART = sys.argv.pop(1)
HERE = Path(__file__).parent
WORKER = "sonarqube-community-worker-plugin-26.1.0.jar"
BRANCH = "sonarqube-community-branch-plugin-26.1.0.jar"


def render(example, *args):
    result = subprocess.run([
        "helm", "template", "sonar", CHART, "-f", HERE / example,
        "--set", "monitoringPasscodeSecretName=monitoring,monitoringPasscodeSecretKey=passcode",
        *args,
    ], check=True, text=True, stdout=subprocess.PIPE)
    docs = yaml.safe_load_all(result.stdout)
    workload = next(d for d in docs if d and d["kind"] in ("Deployment", "StatefulSet"))
    pod = workload["spec"]["template"]["spec"]
    app = pod["containers"][0]
    init = next(c for c in pod["initContainers"] if c["name"] == "install-community-agents")
    return app, init


class OfficialChartTest(unittest.TestCase):
    def check_agents(self, app, init, branch):
        self.assertEqual(app["image"], "sonarqube:26.1.0.118079-community")
        env = {e["name"]: e.get("value") for e in app["env"]}
        self.assertEqual(len(env), len(app["env"]))
        self.assertEqual(env["SQ_CE_WORKERS"], "2")
        for side in ("web", "ce"):
            opts = env[f"SONAR_{side.upper()}_JAVAADDITIONALOPTS"].split()
            expected = [f"-javaagent:/opt/sonarqube/agents/{WORKER}"]
            if branch:
                expected.insert(0, f"-javaagent:/opt/sonarqube/extensions/plugins/{BRANCH}={side}")
            self.assertEqual(opts, expected)
        self.assertEqual(init["workingDir"], init["volumeMounts"][0]["mountPath"])
        mounts = {m["mountPath"]: m for m in app["volumeMounts"]
                  if m["name"] == init["volumeMounts"][0]["name"]}
        self.assertEqual(mounts["/opt/sonarqube/agents"]["subPath"], "agents")
        self.assertTrue(all(m["readOnly"] for m in mounts.values()))
        self.assertEqual(len(mounts), 3 if branch else 1)
        if branch:
            self.assertEqual(mounts["/opt/sonarqube/web"]["subPath"], "web")
            self.assertEqual(mounts[f"/opt/sonarqube/extensions/plugins/{BRANCH}"]["subPath"], BRANCH)
        self.assertEqual("sonarqube-webapp.zip" in str(init), branch)
        self.assertIn("https://gh-proxy.com/https://github.com", str(init))
        subprocess.run(init["command"][:1] + ["-n", "-c", init["args"][0]], check=True)

    def test_worker_only(self):
        self.check_agents(*render("values-worker.yaml"), False)

    def test_branch_and_other_plugins(self):
        app, init = render("values-worker-branch.yaml", "--set", "deploymentType=Deployment",
                           "--set", "plugins.install[0]=https://example.org/other.jar",
                           "--set", "persistence.enabled=true,prometheusExporter.enabled=true",
                           "--set", "jvmOpts=-Xmx1g,jvmCeOpts=-Xmx2g")
        self.check_agents(app, init, True)
        env = {e["name"]: e.get("value") for e in app["env"]}
        for key, heap in [("SONAR_WEB_JAVAOPTS", "-Xmx1g"), ("SONAR_CE_JAVAOPTS", "-Xmx2g")]:
            self.assertIn(heap, env[key])
            self.assertIn("jmx_prometheus_javaagent.jar", env[key])

    def test_invalid_download_stops_init(self):
        for example in ("values-worker.yaml", "values-worker-branch.yaml"):
            _, init = render(example)
            with tempfile.TemporaryDirectory() as folder:
                root = Path(folder)
                curl = root / "curl"
                curl.write_text('#!/bin/sh\nwhile [ "$1" != -o ]; do shift; done\nprintf invalid > "$2"\n')
                curl.chmod(0o755)
                result = subprocess.run(init["command"] + init["args"], cwd=root,
                                        env={"PATH": folder + ":" + os.defpath}, capture_output=True)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn(b"FAILED", result.stdout + result.stderr)
                self.assertFalse((root / "agents" / WORKER).exists())


if __name__ == "__main__":
    unittest.main(verbosity=2)
