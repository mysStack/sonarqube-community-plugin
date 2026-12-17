# SonarQube Community 单实例 Helm Chart

适配 Community `26.1.0.118079` 和 Worker Agent `26.1.0`。Chart 已包含完整模板，无需额外下载依赖、修改官方模板或编译 Java。Worker 默认关闭。启用后仍然只运行一个 SonarQube 实例。

## 快速验证

从含有此 Chart 的分支获取代码。在仓库根目录使用 Helm 3 渲染。示例引用的监控 Secret 只在实际安装时需要。

```bash
git clone --depth 1 --branch feature/ce-workers-26.1 https://github.com/mysStack/sonarqube-community-plugin.git
cd sonarqube-community-plugin
helm template sonar ./charts/sonarqube -f ./charts/worker.yaml \
  --set monitoringPasscodeSecretName=sonar-monitoring \
  --set monitoringPasscodeSecretKey=passcode
```

也可以将下方配置合并到已有的 values 文件里。保留已有的 `plugins.install` 等同级配置，避免出现两个 `plugins` 键。

```yaml
plugins:
  worker:
    enabled: true
    count: 2
```

[values.yaml](values.yaml) 已固定 JAR 版本、下载地址、SHA-256 和下载镜像。[完整五字段示例](../worker.yaml) 使用第三方代理 `gh-proxy.com`。如需直连 GitHub，可从下载地址去掉 `https://gh-proxy.com/`。使用内部镜像时请保留 HTTPS、相同的 JAR 文件名和校验值。升级插件时，按 [Release](https://github.com/mysStack/sonarqube-community-plugin/releases) 同步修改 `version`、`url` 和 `sha256`。仅支持固定版本的 26.1 Community 镜像，实际验证版本为 `26.1.0.118079-community`。

## 接入现有项目

1. 在 GitOps 仓库中引用本仓库的 `charts/sonarqube`，固定到已验证的提交。也可以直接复制这个目录，或使用 `make helm-package` 打出的 Chart 包。官方原版和上游旧集群目录 `helm-chart/` 不识别此开关。
2. 保留原 release 名、命名空间、工作负载类型、数据库连接、PVC、监控 Secret 和入口配置。生产环境需要自行配置外部数据库和持久化。Chart 不安装 Ingress 控制器，支持通过 `ingress.enabled` 使用已有控制器。
3. 移除手动配置的 Worker Agent、下载容器、挂载和 `SQ_CE_WORKERS`。保留其他 JVM 参数及其他插件。请勿把 Worker JAR 加入 `plugins.install`。该列表非空时，官方安装逻辑会先清空普通插件目录再安装列表中的插件。
4. 如使用分支插件，保留已有的 Web 和 CE 启动参数，并单独确认相匹配的 WebApp 安装逻辑。此 Chart 只自动安装 Worker，不实现其他定制 Chart 的 `plugins.webapp` 和 `plugins.checksums`。
5. 用自己的完整环境文件替换下方的 `env.yaml`，按实际 release 和命名空间渲染并审查差异。不要直接沿用旧 Chart 的 `--reuse-values`。更换 Chart 或修改 Worker 数会更新 Pod 模板，请安排重启窗口。

```bash
helm template sonar ./charts/sonarqube --namespace sonar \
  -f env.yaml -f ./charts/worker.yaml
```

## 运行与回退

- `install-worker` 在独立的 `worker-agents` 子目录校验缓存。缺失或校验失败时下载临时文件，只有 SHA-256 匹配后才替换。下载或校验失败会阻止主容器启动。启用持久化时缓存随 PVC 保留，使用临时卷时新 Pod 需要重新下载。下载容器需要该目录的写权限。
- 主容器只读挂载到 `/opt/sonarqube/agents`。Web 和 CE 的 JVM 参数各追加一次 `-javaagent`。初次建议使用 `count: 2`，观察 CE 堆、数据库连接和任务队列。有效范围为 1 到 10。同一项目的任务仍然串行。
- Web 和 CE 日志应包含 `Community CE Workers`，CE 日志应包含 `Compute Engine will use 2 concurrent workers`。设为 `count: 1` 可恢复串行。设为 `enabled: false` 可移除下载容器、挂载、启动参数和环境变量，保留 PVC 上的缓存。

## 测试和来源

在仓库根目录执行 `make helm-test` 进行离线校验，需要 Helm 3、Python 3 和 PyYAML。`make helm-package` 先测试再打包到 `target/`。插件的默认构建和发布仍只生成 JAR。

基于 [SonarSource Helm Chart 2026.1.2](https://github.com/SonarSource/helm-chart-sonarqube/releases/tag/sonarqube-2026.1.2-sonarqube-dce-2026.1.2)，上游包 SHA-256 为 `5ea96b9ce7ea5a4bdea5c9834d55934daed674a362458c8ab34589efd7274f93`。保留 [MIT 许可](LICENSE)。此版本默认选用 Community，去掉了可选的 ingress-nginx 子 Chart，新增 Worker 初始化、挂载、启动参数和配置校验。
