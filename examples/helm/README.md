# 用 SonarSource 官方 Helm Chart 部署 Worker

已验证 [SonarSource Chart 2026.1.2](https://github.com/SonarSource/helm-chart-sonarqube/releases/tag/sonarqube-2026.1.2-sonarqube-dce-2026.1.2)、SonarQube Community `26.1.0.118079` 和 [Worker 26.1.0](https://github.com/mysStack/sonarqube-community-plugin/releases/tag/v26.1.0)。保持单实例，默认使用 2 个 CE Worker。无需修改 Chart。

| 选择一份 values 文件 | 适用场景 |
| --- | --- |
| [values-worker.yaml](values-worker.yaml) | 仅加载 Worker，或已有自己的分支插件安装流程 |
| [values-worker-branch.yaml](values-worker-branch.yaml) | 同时安装 Worker、[Community Branch Plugin 26.1.0](https://github.com/mc1arke/sonarqube-community-branch-plugin/releases/tag/26.1.0) 和配套 WebApp |

## 本地预览

在本仓库根目录运行。以下示例只渲染清单，监控 Secret 名和键为示例。

```bash
helm repo add sonarqube https://SonarSource.github.io/helm-chart-sonarqube
helm repo update sonarqube
helm template sonar sonarqube/sonarqube --version 2026.1.2 \
  -f examples/helm/values-worker.yaml \
  --set monitoringPasscodeSecretName=sonar-monitoring \
  --set monitoringPasscodeSecretKey=passcode
```

如需分支功能，将文件名换成 `values-worker-branch.yaml`。两份文件都能独立使用，请勿叠加。实际安装需要可用的监控凭据。生产环境还需配置外部数据库、存储和资源限制。

## 已有环境

1. 保存当前 release 的 values 和回退版本，用已有环境配置为基础合并所选示例。保持原 release 名、命名空间、数据库、PVC、工作负载类型和入口配置。核对实际镜像为 `26.1.0.118079-community`，已有 `image.tag` 会覆盖 `community.buildNumber`。
2. **Helm 会整列表替换** `env`、`extraVolumes`、`extraVolumeMounts` 和 `extraInitContainers`。已有这些列表时，按名称或路径合并条目，勿直接用第二个 `-f` 覆盖。保留已有 JVM 内存参数。若已配置 `SONAR_WEB_JAVAADDITIONALOPTS`、`SONAR_CE_JAVAADDITIONALOPTS` 或对应的 `sonar.*.javaAdditionalOpts`，把每个进程的参数合并成一处，每个 Agent 只加载一次。
3. 从定制 Chart 迁移时，移除 `plugins.worker`、`plugins.webapp`、`plugins.checksums` 等官方模板不读取的字段，先确认原有功能都已迁移。已有分支插件时优先保留其安装方式并合并 Worker 单独版。组合版会挂载指定版本的分支 JAR 和整个 Web 目录，请避免与已有文件或挂载冲突。
4. 普通插件继续使用 `plugins.install`。当此列表非空时，官方 Chart 的安装脚本会先清空普通插件目录。请确认需保留的插件都已纳入管理。Worker 使用独立 Agent 目录，勿把它加入此列表。组合版的分支 JAR 也已单独提供。
5. 用合并后的完整文件预览并审查差异。以下命令假设 release 和命名空间均为 `sonar`。确认后再在维护窗口通过现有部署流程更新，避免使用旧 Chart 的 `--reuse-values`。

```bash
helm template sonar sonarqube/sonarqube --version 2026.1.2 \
  --namespace sonar -f merged-values.yaml
```

## 下载、验证和回退

- 初始化容器通过第三方代理 `gh-proxy.com` 下载文件，保留 TLS 校验，校验 SHA-256 后使用。可将示例中的 `github` 改为 `https://github.com` 直连。下载失败或校验不符时，主容器不会启动。文件存放在 `emptyDir`，Pod 重建时会重新下载。有出网限制时建议使用内部镜像源。
- 在 `env` 中修改 `SQ_CE_WORKERS` 的字符串值，范围为 1 到 10。建议从 2 开始观察 CE 堆、数据库连接和任务队列。Web 和 CE 日志应包含 `Community CE Workers`，CE 日志应出现 `Compute Engine will use 2 concurrent workers`。同一项目的报告仍按顺序执行。
- 调回串行可设为 `"1"` 并重启。完全回退时恢复之前的完整配置，移除本示例添加的 Agent 参数、环境变量、初始化容器和挂载。使用持久卷时检查分支插件目录是否还存在旧版本或空的挂载占位文件。

## 示例测试

在仓库根目录执行 `make helm-test`。需要 Helm 3、Python 3、PyYAML、curl 和 sha256sum。首次运行下载并校验官方 Chart，后续使用本地缓存。离线运行可指定 `make helm-test HELM_TGZ=/path/to/sonarqube-2026.1.2.tgz`。测试覆盖两种配置、已有 JVM 参数和校验失败场景，不连接集群。默认的 `make package` 和 Release 仍只生成 Worker JAR。
