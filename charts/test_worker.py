"""Offline smoke tests for the standalone chart (Helm 3 and PyYAML)."""
from pathlib import Path
import hashlib
import os
import subprocess
import tempfile
import unittest

import yaml

ROOT = Path(__file__).resolve().parent
EXAMPLE = yaml.safe_load((ROOT / "worker.yaml").read_text())["plugins"]["worker"]
JAR = f"sonarqube-community-worker-plugin-{EXAMPLE['version']}.jar"


def render(*args, enabled=True, reject=False):
    cmd = ["helm", "template", "sonar", str(ROOT / "sonarqube"),
           "--set", "monitoringPasscodeSecretName=monitoring,monitoringPasscodeSecretKey=passcode"]
    if enabled:
        cmd.extend(["--set", "plugins.worker.enabled=true"])
    result = subprocess.run([*cmd, *args], capture_output=True, text=True)
    if reject:
        if result.returncode == 0:
            raise AssertionError(f"unexpectedly accepted {args}")
        return result.stderr
    if result.returncode:
        raise AssertionError(result.stderr)
    docs = [d for d in yaml.safe_load_all(result.stdout) if d]
    pod = next(d for d in docs if d["kind"] in ("StatefulSet", "Deployment"))["spec"]["template"]["spec"]
    init = {c["name"]: c for c in pod.get("initContainers", [])}
    return pod["containers"][0], init


def values(container):
    return {e["name"]: e["value"] for e in container["env"] if "value" in e}


class WorkerTest(unittest.TestCase):
    def test_default_off(self):
        app, init = render(enabled=False)
        self.assertNotIn("install-worker", init)
        self.assertNotIn("SQ_CE_WORKERS", values(app))
        self.assertNotIn("worker-agents", str(app))
        self.assertNotIn(JAR, str(app))

    def test_example_and_defaults(self):
        app, init = render("-f", str(ROOT / "worker.yaml"), enabled=False)
        self.assertEqual((app, init), render())
        self.assertTrue(app["image"].endswith(":26.1.0.118079-community"))
        self.assertNotIn("install-plugins", init)
        install = init["install-worker"]
        self.assertEqual(values(install)["WORKER_URL"], EXAMPLE["url"])
        self.assertEqual(values(install)["WORKER_SHA256"], EXAMPLE["sha256"])
        self.assertEqual(values(install)["WORKER_JAR"], JAR)
        mount = next(m for m in app["volumeMounts"] if m["mountPath"] == "/opt/sonarqube/agents")
        self.assertTrue(mount["readOnly"])
        for key in ("name", "subPath"):
            self.assertEqual(mount[key], install["volumeMounts"][0][key])
        self.assertEqual(values(app)["SQ_CE_WORKERS"], "2")
        for side in ("WEB", "CE"):
            self.assertEqual(values(app)[f"SONAR_{side}_JAVAOPTS"], f"-javaagent:/opt/sonarqube/agents/{JAR}")
        self.assertNotIn("SQ_CE_WORKERS", str(init))

    def test_existing_plugins_and_pvc(self):
        agent = "-javaagent:/opt/sonarqube/extensions/plugins/branch.jar"
        app, init = render("--set", "persistence.enabled=true,prometheusExporter.enabled=true",
                           "--set", "plugins.install[0]=https://example.org/branch.jar",
                           "--set", f"jvmOpts={agent}=web,jvmCeOpts={agent}=ce")
        self.assertIn("install-plugins", init)
        self.assertIn("worker-agents", str(init["init-fs"]["volumeMounts"]))
        for side in ("web", "ce"):
            opts = values(app)[f"SONAR_{side.upper()}_JAVAOPTS"]
            self.assertIn(f"{agent}={side}", opts)
            self.assertIn("jmx_prometheus_javaagent.jar", opts)
            self.assertEqual(opts.count(JAR), 1)

    def test_deployment_and_options(self):
        app, _ = render("--set", "deploymentType=Deployment,plugins.worker.count=10",
                        "--set", "env[0].name=SONAR_WEB_JAVAOPTS,env[0].value=-Xmx1g",
                        "--set", r"sonarProperties.sonar\.ce\.javaOpts=-Xmx2g")
        self.assertEqual(values(app)["SQ_CE_WORKERS"], "10")
        self.assertTrue(values(app)["SONAR_WEB_JAVAOPTS"].startswith("-Xmx1g -javaagent:"))
        self.assertTrue(values(app)["SONAR_CE_JAVAOPTS"].startswith("-Xmx2g -javaagent:"))

    def test_reject_incompatible_settings(self):
        for arg, expected in [
            ("plugins.worker.count=0", "count"), ("plugins.worker.count=11", "count"),
            ("plugins.worker.sha256=invalid", "sha256"), ("plugins.worker.version=26.2.0", "version"),
            ("plugins.worker.version=26.1.1", "filename"), ("image.tag=latest", "Community"),
            ("env[0].name=SQ_CE_WORKERS", "SQ_CE_WORKERS"),
            (f"jvmOpts=-javaagent:/agents/{JAR}", "manual worker"),
            (f"plugins.install[0]=https://example.org/{JAR}", "manual worker"),
            ("ingress-nginx.enabled=true", "external controller"),
            ("plugins.webapp.enabled=true", "plugins.webapp"),
            ("plugins.checksums[0]=example", "plugins.checksums"),
        ]:
            with self.subTest(arg=arg):
                self.assertIn(expected, render("--set", arg, reject=True))

    def test_download_verify_and_cache(self):
        _, init = render()
        install = init["install-worker"]
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            curl = root / "curl"
            curl.write_text('#!/bin/sh\nwhile [ "$1" != --output ]; do shift; done\nprintf test > "$2"\n')
            curl.chmod(0o755)
            env = dict(values(install), PATH=directory + ":" + os.defpath)

            def run():
                return subprocess.run(install["command"], cwd=root, env=env, capture_output=True).returncode

            jar = root / JAR
            jar.write_bytes(b"old")
            self.assertNotEqual(run(), 0)
            self.assertEqual(jar.read_bytes(), b"old")
            self.assertFalse(list(root.glob(".worker.*")))
            env["WORKER_SHA256"] = hashlib.sha256(b"test").hexdigest()
            self.assertEqual(run(), 0)
            self.assertEqual(jar.read_bytes(), b"test")
            curl.write_text("#!/bin/sh\nexit 1\n")
            self.assertEqual(run(), 0)


if __name__ == "__main__":
    unittest.main(verbosity=2)
