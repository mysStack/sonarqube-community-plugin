# SonarQube Community Worker Plugin

为 **SonarQube Community 26.1.0.118079** 增加可配置的后台分析并发数。一个 JAR 就能让同一实例的 Compute Engine（CE）并行处理不同项目的报告。适用于多个项目同时提交扫描、报告经常排队的场景。同一项目的报告仍按顺序处理。

插件通过 Java Agent 加载。Web 和 CE 进程使用同一份 JAR，无需替换前端或安装分支插件。

## 1. 获取 JAR

已有对应版本的 JAR 可直接进入第 2 步。自行构建需要 JDK 21、Bash、`sha256sum` 和解压后的 SonarQube Community 26.1.0.118079。将下方路径改为实际的绝对路径，在仓库根目录执行插件子目录中的脚本。

```bash
export SONARQUBE_HOME=/opt/sonarqube
./sonarqube-community-worker-plugin/build.sh
```

构建脚本运行测试并输出 SHA-256。产物位于 `sonarqube-community-worker-plugin/target/sonarqube-community-worker-plugin-26.1.0.118079.jar`。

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
