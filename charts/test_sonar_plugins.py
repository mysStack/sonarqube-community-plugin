"""Local regression tests. Requires Helm, PyYAML, curl, unzip and sha256sum."""

import hashlib
import subprocess
import tempfile
import unittest
import zipfile
from pathlib import Path

import yaml


CHART = Path(__file__).resolve().parent / "sonarqube"
JAR = "sonarqube-community-branch-plugin-26.1.0.jar"
WORKER = "sonarqube-community-worker-plugin-26.1.0.jar"


def render(**overrides):
    result = subprocess.run(
        ["helm", "template", "qg-sonar", str(CHART), "-f", "-",
         "--set", "monitoringPasscodeSecretName=sonar-monitoring,monitoringPasscodeSecretKey=passcode"],
        input=yaml.safe_dump(overrides),
        text=True,
        capture_output=True,
        check=True,
    )
    objects = {doc["metadata"]["name"]: doc for doc in yaml.safe_load_all(result.stdout)
               if doc and doc["kind"] in ("StatefulSet", "Deployment", "ConfigMap")}
    pod = objects["qg-sonar-sonarqube"]["spec"]["template"]["spec"]
    return pod, objects["qg-sonar-sonarqube-install-plugins"]["data"]


def named(items, name):
    return next(item for item in items if item["name"] == name)


class SonarPluginsTest(unittest.TestCase):
    def test_branch_agents_from_env(self):
        defaults = yaml.safe_load((CHART / "values.yaml").read_text())
        self.assertEqual(defaults["jvmOpts"], "")
        self.assertEqual(defaults["jvmCeOpts"], "")
        for side in ("web", "ce"):
            key = f"SONAR_{side.upper()}_JAVAOPTS"
            agent = f"-javaagent:/opt/sonarqube/extensions/plugins/{JAR}={side}"
            self.assertEqual([e["value"] for e in defaults["env"] if e["name"] == key], [agent])

    def test_webapp_and_java_agents(self):
        pod, data = render()
        installer = named(pod["initContainers"], "install-plugins")
        server = named(pod["containers"], "sonarqube")
        self.assertEqual(named(pod["volumes"], "web-dir")["emptyDir"], {})
        for container in (installer, server):
            mount = named(container["volumeMounts"], "web-dir")
            self.assertEqual(mount["mountPath"], "/opt/sonarqube/web")
        for process in ("web", "ce"):
            key = f"SONAR_{process.upper()}_JAVAOPTS"
            opts = [e["value"] for e in server["env"] if e["name"] == key]
            self.assertEqual(len(opts), 1)
            self.assertEqual(opts[0].split().count(f"-javaagent:/opt/sonarqube/extensions/plugins/{JAR}={process}"), 1)
        self.assertIn("overflow-fix.js", data)

    def test_worker_mount_and_env(self):
        pod, data = render()
        server = named(pod["containers"], "sonarqube")
        installer = named(pod["initContainers"], "install-plugins")
        mount = next(v for v in server["volumeMounts"] if v["mountPath"] == "/opt/sonarqube/agents")
        self.assertTrue(mount["readOnly"])
        self.assertEqual(mount["subPath"], "extensions/agents")
        self.assertTrue(any(v["name"] == mount["name"] and v.get("subPath") == "extensions"
                            for v in installer["volumeMounts"]))
        proxy = "https://gh-proxy.com/https://github.com/mysStack/sonarqube-community-plugin"
        self.assertIn(f"{proxy}/releases/download/v26.1.0/{WORKER}", data["install_plugins.sh"])
        self.assertIn(f"extensions/agents/{WORKER}", data["install_plugins.sh"])
        self.assertNotIn(f"extensions/plugins/{WORKER}", data["install_plugins.sh"])
        self.assertEqual(named(server["env"], "SQ_CE_WORKERS")["value"], "2")
        for process in ("WEB", "CE"):
            key = f"SONAR_{process}_JAVAOPTS"
            opts = named(server["env"], key)["value"]
            self.assertEqual(opts.split().count(f"-javaagent:/opt/sonarqube/agents/{WORKER}"), 1)
            self.assertNotIn(WORKER, named(installer["env"], key)["value"])

    def test_worker_disabled_preserves_branch_plugin(self):
        pod, data = render(plugins={"worker": {"enabled": False}})
        server = named(pod["containers"], "sonarqube")
        for side in ("web", "ce"):
            key = f"SONAR_{side.upper()}_JAVAOPTS"
            opts = [e["value"] for e in server["env"] if e["name"] == key]
            self.assertEqual(opts, [f"-javaagent:/opt/sonarqube/extensions/plugins/{JAR}={side}"])
        self.assertNotIn("SQ_CE_WORKERS", str(server))
        self.assertNotIn("/agents", str(server["volumeMounts"]))
        self.assertNotIn(WORKER, str((pod, data)))
        self.assertIn(JAR, data["install_plugins.sh"])
        self.assertIn("overflow-fix.js", data)

    def test_unrelated_plugins_do_not_replace_webapp(self):
        pod, data = render(plugins={"install": ["https://example.org/another.jar"]}, env=[])
        self.assertNotIn("web-dir", [v["name"] for v in pod["volumes"]])
        self.assertNotIn("sonarqube-webapp.zip", data["install_plugins.sh"])
        self.assertIn("extensions/plugins/another.jar", data["install_plugins.sh"])
        self.assertIn(WORKER, data["install_plugins.sh"])

    def test_branch_agent_and_install_must_match(self):
        for override in ({"env": []}, {"plugins": {"install": []}}):
            with self.subTest(override=override):
                with self.assertRaises(subprocess.CalledProcessError) as error:
                    render(**override)
                self.assertIn("branch agent", error.exception.stderr)

    def test_worker_only_and_custom_options(self):
        pod, data = render(deploymentType="Deployment", persistence={"enabled": False},
                           sonarqubeFolder="/custom", plugins={"install": [], "worker": {"count": 10}},
                           env=[{"name": "SONAR_WEB_JAVAOPTS", "value": "-Xmx1g"}],
                           sonarProperties={"sonar.ce.javaOpts": "-Xmx2g"})
        server = named(pod["containers"], "sonarqube")
        self.assertIn("install-plugins", [c["name"] for c in pod["initContainers"]])
        self.assertNotIn("web-dir", [v["name"] for v in pod["volumes"]])
        self.assertNotIn("sonarqube-webapp.zip", data["install_plugins.sh"])
        self.assertEqual(named(server["env"], "SQ_CE_WORKERS")["value"], "10")
        for process, memory in (("WEB", "1g"), ("CE", "2g")):
            opts = named(server["env"], f"SONAR_{process}_JAVAOPTS")["value"]
            self.assertEqual(opts, f"-Xmx{memory} -javaagent:/custom/agents/{WORKER}")

    def test_worker_count_and_extra_jvm_options(self):
        env = yaml.safe_load((CHART / "values.yaml").read_text())["env"]
        env.append({"name": "SONAR_WEB_JAVAADDITIONALOPTS", "value": "-Dexample=true"})
        pod, _ = render(env=env, plugins={"worker": {"count": 4}})
        settings = named(pod["containers"], "sonarqube")["env"]
        self.assertEqual([e["value"] for e in settings if e["name"] == "SQ_CE_WORKERS"], ["4"])
        self.assertEqual(named(settings, "SONAR_WEB_JAVAADDITIONALOPTS")["value"], "-Dexample=true")
        for side in ("web", "ce"):
            opts = named(settings, f"SONAR_{side.upper()}_JAVAOPTS")["value"]
            self.assertEqual(opts.split(), [
                f"-javaagent:/opt/sonarqube/extensions/plugins/{JAR}={side}",
                f"-javaagent:/opt/sonarqube/agents/{WORKER}",
            ])

    def test_reject_duplicate_worker_in_additional_options(self):
        agent = f"-javaagent:/opt/sonarqube/agents/{WORKER}"
        for side in ("web", "ce"):
            key = f"SONAR_{side.upper()}_JAVAADDITIONALOPTS"
            prop = f"sonar.{side}.javaAdditionalOpts"
            for override in ({"env": [{"name": key, "value": agent}]}, {"sonarProperties": {prop: agent}}):
                with self.subTest(override=override):
                    with self.assertRaises(subprocess.CalledProcessError) as error:
                        render(**override)
                    self.assertIn("manual Worker", error.exception.stderr)

    def test_worker_validation(self):
        for override, message in (
            ({"plugins": {"worker": {"count": 0}}}, "count"),
            ({"plugins": {"worker": {"count": 11}}}, "count"),
            ({"plugins": {"worker": {"count": 1.5}}}, "count"),
            ({"plugins": {"worker": {"version": "26.2.0"}}}, "plugins.worker.version"),
            ({"image": {"tag": "26.3.0.1-community"}}, "plugins.worker.version"),
            ({"plugins": {"worker": {"url": "https://example.org/old.jar"}}}, "plugins.worker.url"),
            ({"plugins": {"worker": {"sha256": "invalid"}}}, "plugins.worker.sha256"),
            ({"plugins": {"install": [f"https://example.org/{WORKER}"]}}, "plugins.worker"),
            ({"env": [{"name": "SQ_CE_WORKERS", "value": "3"}]}, "SQ_CE_WORKERS"),
            ({"env": [{"name": "SONAR_WEB_JAVAOPTS", "value": f"-javaagent:/opt/sonarqube/agents/{WORKER}"}]},
             "manual Worker"),
        ):
            with self.subTest(override=override):
                with self.assertRaises(subprocess.CalledProcessError) as error:
                    render(**override)
                self.assertIn(message, error.exception.stderr)

    def test_worker_cache_upgrade_and_rollback(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            script = root / "install_plugins.sh"
            cache = root / "extensions/agents"

            def install(version, payload, *, corrupt=False):
                jar = root / f"sonarqube-community-worker-plugin-{version}.jar"
                jar.write_bytes(b"corrupt" if corrupt else payload)
                worker = {"version": version, "url": jar.as_uri(),
                          "sha256": hashlib.sha256(payload).hexdigest()}
                pod, data = render(sonarqubeFolder=directory, plugins={"install": [], "worker": worker},
                                   env=[])
                server = named(pod["containers"], "sonarqube")
                for process in ("WEB", "CE"):
                    opts = named(server["env"], f"SONAR_{process}_JAVAOPTS")["value"]
                    self.assertEqual(opts, f"-javaagent:{root}/agents/{jar.name}")
                script.write_text(data["install_plugins.sh"])
                result = subprocess.run(["sh", str(script)], capture_output=True)
                jar.unlink()
                return result.returncode

            self.assertEqual(install("26.1.0", b"first"), 0)
            self.assertEqual((cache / WORKER).read_bytes(), b"first")
            self.assertEqual(install("26.1.1", b"second"), 0)
            self.assertEqual(install("26.1.0", b"first", corrupt=True), 0)
            self.assertNotEqual(install("26.1.0", b"replacement", corrupt=True), 0)
            self.assertEqual((cache / WORKER).read_bytes(), b"first")
            self.assertFalse(list(cache.glob("*.tmp.*")))
            self.assertFalse((root / "extensions/plugins" / WORKER).exists())

    def test_switches(self):
        pod, data = render(plugins={"webapp": {"enabled": False}})
        self.assertNotIn("web-dir", [v["name"] for v in pod["volumes"]])
        self.assertNotIn("unzip", data["install_plugins.sh"])
        self.assertIn(JAR, data["install_plugins.sh"])
        _, data = render(plugins={"webapp": {"overflowFix": False}})
        self.assertNotIn("overflow-fix.js", data)
        self.assertNotIn("overflow-fix", data["install_plugins.sh"])

    def test_install_reuse_and_reject_corrupt_download(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            jar = root / JAR
            jar.write_bytes(b"test jar")
            archive = root / "sonarqube-webapp.zip"
            with zipfile.ZipFile(archive, "w") as bundle:
                bundle.writestr("index.html", "<head>\n</head>\n")
                bundle.writestr("js/main.js", "test")
                bundle.writestr("css/main.css", "test")
            digest = hashlib.sha256(archive.read_bytes()).hexdigest()
            plugins = {
                "install": [jar.as_uri()],
                "worker": {"enabled": False},
                "checksums": {JAR: hashlib.sha256(jar.read_bytes()).hexdigest()},
                "webapp": {"url": archive.as_uri(), "sha256": digest},
            }
            _, data = render(sonarqubeFolder=directory, plugins=plugins)
            for filename, content in data.items():
                (root / filename).write_text(content)
            cmd = ["sh", str(root / "install_plugins.sh")]
            subprocess.run(cmd, check=True, capture_output=True)
            cached = root / "extensions" / archive.name
            installed = root / "extensions" / "plugins" / JAR
            self.assertEqual(installed.read_bytes(), jar.read_bytes())
            jar.unlink()
            archive.unlink()
            index = root / "web" / "index.html"
            index.unlink()
            subprocess.run(cmd, check=True, capture_output=True)
            self.assertEqual(index.read_text().count("WEB_CONTEXT/js/overflow-fix.js"), 1)
            self.assertTrue((root / "web/js/overflow-fix.js").is_file())

            plugins["webapp"]["sha256"] = "0" * 64
            archive.write_bytes(b"corrupt download")
            _, data = render(sonarqubeFolder=directory, plugins=plugins)
            (root / "install_plugins.sh").write_text(data["install_plugins.sh"])
            self.assertNotEqual(subprocess.run(cmd, capture_output=True).returncode, 0)
            self.assertEqual(hashlib.sha256(cached.read_bytes()).hexdigest(), digest)
            self.assertFalse(list(root.rglob("*.tmp.*")))


if __name__ == "__main__":
    unittest.main()
