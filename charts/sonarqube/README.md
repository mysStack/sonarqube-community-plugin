# SonarQube Community 单实例 Helm Chart

本仓库的推荐配置基于 [SonarSource Chart 2026.1.2](https://github.com/SonarSource/helm-chart-sonarqube/releases/tag/sonarqube-2026.1.2-sonarqube-dce-2026.1.2)，保留 [MIT 许可](LICENSE)。已验证 Community `26.1.0.118079`、[Worker 26.1.0](https://github.com/mysStack/sonarqube-community-plugin/releases/tag/v26.1.0) 和 [Community Branch Plugin 26.1.0](https://github.com/mc1arke/sonarqube-community-branch-plugin/releases/tag/26.1.0)。

| 功能 | 配置位置 | 默认行为 |
| --- | --- | --- |
| CE 并发 | `plugins.worker` | 启用 2 个 Worker，自动设置 `SQ_CE_WORKERS` 和两个 JVM 的启动参数 |
| 分支分析 | `plugins.install`、`plugins.checksums`、`env` | 下载并校验分支 JAR，Web 和 CE 分别加载 `=web`、`=ce` |
| 分支前端 | `plugins.webapp` | 校验并解压同版本 WebApp，`overflowFix` 控制滚动修复 |
| 下载 | `plugins.image`、各文件的 URL | 一个 `install-plugins` 容器，默认使用第三方代理 `gh-proxy.com` |

## 部署前预览

从本仓库根目录运行。请根据实际环境替换 release 名、命名空间及 Secret 引用。生产环境应配置独立数据库、持久化、资源限制和入口。默认不部署数据库或 Ingress 控制器。可通过 `ingress.enabled` 复用已有控制器。

```bash
helm template sonar ./charts/sonarqube --namespace sonar \
  --set monitoringPasscodeSecretName=sonar-monitoring \
  --set monitoringPasscodeSecretKey=passcode
```

确认配置后，在环境文件中填写现有监控 Secret 的名字和键，并保留数据库、存储、工作负载类型等设置。先审查渲染结果，再执行升级。变更会重建 Pod，请安排维护窗口。

```bash
helm template sonar ./charts/sonarqube -n sonar -f env.yaml
helm upgrade --install sonar ./charts/sonarqube -n sonar -f env.yaml
```

GitOps 可将仓库路径指向 `charts/sonarqube`，固定到已验证的提交。无需修改官方模板或重新编译 Java。

## 配置与迁移

在 [values.yaml](values.yaml) 中，`plugins.install` 专门管理普通插件和分支 JAR。Worker 是 Java Agent，放入普通插件目录会触发 `Plugin key is missing from manifest`。请只用 `plugins.worker` 配置它。

以下示例展示默认分支插件及 Worker 的组合。合并时保留其他插件。Helm 会整段替换 `env` 和 `plugins.install` 列表。

```yaml
plugins:
  worker:
    enabled: true
    count: 2
  install:
    - "https://gh-proxy.com/https://github.com/mc1arke/sonarqube-community-branch-plugin/releases/download/26.1.0/sonarqube-community-branch-plugin-26.1.0.jar"
  webapp:
    enabled: true
    overflowFix: true
env:
  - name: SONAR_WEB_JAVAOPTS
    value: "-javaagent:/opt/sonarqube/extensions/plugins/sonarqube-community-branch-plugin-26.1.0.jar=web"
  - name: SONAR_CE_JAVAOPTS
    value: "-javaagent:/opt/sonarqube/extensions/plugins/sonarqube-community-branch-plugin-26.1.0.jar=ce"
```

只启用 Worker 的新实例可使用以下覆盖文件。已有环境请只移除分支插件的 URL 和参数，保留其他插件和环境变量。已有 PVC 可能保留旧分支 JAR，切换前请核对并备份。

```yaml
plugins:
  install: []
  webapp:
    enabled: false
  worker:
    enabled: true
    count: 2
env: []
```

- 从手工配置迁移时移除重复的 Worker 下载容器、挂载、`SQ_CE_WORKERS` 和 Web、CE 中的 Worker Agent 参数。检查 `javaOpts`、`javaAdditionalOpts` 及其对应的环境变量。保留其他 JVM 参数和已有的分支插件参数，避免重复加载。
- 确认实际镜像和插件兼容，尤其是已有环境中的 `image.tag`。Worker 升级时同时修改 `version`、`url` 和 `sha256`。分支插件升级时同步更新 JAR 地址、`checksums` 的文件名和摘要、两个环境变量、WebApp 地址和摘要。
- 直连 GitHub 时可删除三个 URL 中的 `https://gh-proxy.com/` 前缀。使用内部镜像时保留文件名和校验值。
- Worker 缓存位于卷的 `extensions/agents/`，主容器通过 `/opt/sonarqube/agents` 只读挂载。分支 JAR 和前端缓存分别位于 `extensions/plugins/` 和 `extensions/sonarqube-webapp.zip`。校验通过时直接复用，首次离线部署可预置文件。没有持久卷时，新 Pod 会重新下载。
- 安装器会清理其他版本的分支 JAR。它不会自动删除从下载列表移除的普通插件。迁移前请核对既有 PVC、安装脚本和挂载，避免旧的自定义逻辑覆盖新的安装器。

## 验证和回退

Web 和 CE 日志应包含 `Community CE Workers`。默认配置还应出现 `Community Branch Plugin`，CE 日志包含 `Compute Engine will use 2 concurrent workers`。用不同项目的报告验证并行处理，同一项目仍然串行。

`count` 支持 1 到 10。设为 1 可恢复串行。将 `plugins.worker.enabled` 设为 `false` 后，模板会移除 Worker 下载、挂载、两个进程的 Worker Agent 和并发环境变量，保留分支插件和 PVC 缓存。回退前请确认旧版本的数据库、镜像与插件兼容。

## 开发和打包

在仓库根目录运行 `make helm-test`，需要 Helm 3、Python 3、PyYAML、curl、unzip 和 sha256sum。运行 `make helm-package` 会先测试，再将 Chart 打包到 `target/`。插件的默认构建及标签发布仍只生成 JAR。

上游 Chart 包 SHA-256 为 `5ea96b9ce7ea5a4bdea5c9834d55934daed674a362458c8ab34589efd7274f93`。此版本默认使用 Community，扩展插件安装、校验、挂载和 JVM 参数，省略已退役的可选 ingress-nginx 控制器子 Chart。
