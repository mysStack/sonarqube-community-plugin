# SonarQube Community Worker Plugin

为 **SonarQube Community 26.1.0.118079** 增加可配置的后台分析并发数。一个 JAR 就能让同一实例的 Compute Engine（CE）并行处理不同项目的报告。适用于多个项目同时提交扫描、报告经常排队的场景。同一项目的报告仍按顺序处理。

插件通过 Java Agent 加载。Web 和 CE 进程使用同一份 JAR，无需替换前端或安装分支插件。

## 1. 获取 JAR

发布后，在 [Releases](https://github.com/mysStack/sonarqube-community-plugin/releases) 中选择与 SonarQube 版本匹配的 JAR。用 `sha256sum` 和发布说明中的 SHA-256 核对文件后，直接进入第 2 步。

### 本地打包

在仓库根目录使用 GNU Make、JDK 21、Bash 和 `sha256sum`。如已有 SonarQube 发行包，将 `SONARQUBE_HOME` 指向解压目录。

```bash
export SONARQUBE_HOME=/opt/sonarqube
make package
```

也可以直接执行 `make`。未设置 `SONARQUBE_HOME` 时，首次构建会用 `curl` 下载约 867 MiB 的官方发行包，验证 SHA-256 后用 `unzip` 提取编译依赖。后续构建会复用 `target/deps/` 中的依赖。

打包会自动运行测试。成功后生成 `target/sonarqube-community-worker-plugin-26.1.0.118079.jar` 并打印 SHA-256。只需部署这一个文件。单独运行测试用 `make test`，清理构建产物用 `make clean`，已缓存的依赖会保留。

### 版本标签和自动发布

[GitHub Actions](.github/workflows/worker.yml) 在插件、Makefile 或工作流变更推送到分支时自动构建和测试。分支构建的临时产物保留 7 天，不创建 Release。

需要公开发布时，在**包含此工作流的提交**上创建版本标签并推送到 GitHub。以下为格式示例。

| 推送的标签 | 测试通过后的结果 |
| --- | --- |
| `v1.0.0` | 创建同名正式 Release，附上 JAR 和校验信息 |
| `v1.0.0-rc.1` | 创建同名预发布 Release，附上 JAR 和校验信息 |

标签表示插件版本，写入 JAR 清单的 `Implementation-Version`。文件名中的 `26.1.0.118079` 表示兼容的 SonarQube 版本。下载地址中的标签用于区分不同发布。

## 2. 加载插件

将 JAR 放到 SonarQube 进程可读的 `/opt/sonarqube/agents/` 目录。若目录不存在，先创建它。请将 Agent 与 `extensions/plugins/` 下的普通插件分开存放。

在 `conf/sonar.properties` 中配置 Web 和 CE 的启动参数。若对应属性已有值，在原值后加一个空格并追加下方的 `-javaagent` 参数，保留原有设置。

```properties
sonar.web.javaAdditionalOpts=-javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.118079.jar
sonar.ce.javaAdditionalOpts=-javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.118079.jar
```

## 3. 设置并发数

在启动 SonarQube 的服务环境中设置 `SQ_CE_WORKERS`，确保 Web 和 CE 使用相同的值，然后完整重启实例。建议先从 2 个 Worker 开始观察。

```bash
export SQ_CE_WORKERS=2
```

| 设置 | 行为 |
| --- | --- |
| 未设置 | 默认 1 个 Worker |
| `1` 至 `10` | 启用指定数量的 Worker |
| 空字符串、越界或其他无效值 | 启动失败，日志会指出配置错误 |

## 4. 验证和回退

- 在 Web 和 CE 启动日志的 `Loaded core extensions` 中查找 `Community CE Workers`。设置为 2 时，CE 日志应出现 `Compute Engine will use 2 concurrent workers`。
- 同时提交两个不同项目的扫描，在后台任务中查看两份报告的处理时间是否重叠。并发主要减少排队等待，单份报告的处理时间仍取决于项目和资源负载。
- 需要恢复串行处理时，设置 `SQ_CE_WORKERS=1` 并重启。完全卸载时，先从两个进程的启动参数中移除本插件的 `-javaagent`，再移除环境变量和 JAR，重启实例。

[兼容性、配置示例和常见问题](sonarqube-community-worker-plugin/README.md)
