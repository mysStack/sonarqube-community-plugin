# SonarQube Community 26.1 单实例多 Worker 扩展

这个模块通过 SonarQube 的 `CoreExtension` 注册 `WorkerCountProvider`，让同一个 Compute Engine 进程同时处理多个项目的报告。任务领取、同项目互斥和结果写入仍由 SonarQube 负责。增加 Worker 主要减少排队时间，单份报告的处理时间仍取决于项目和服务器负载。

当前适配 **26.1.0.118079**。该扩展依赖内部接口，升级 SonarQube 前请使用目标版本重新编译和验证。本模块独立于根目录的集群插件，构建产物仅包含 Worker 核心扩展及其启动入口。不要同时安装提供相同接口的集群插件。

## 构建和测试

需要 JDK 21、Bash 和解压后的 SonarQube Community 26.1.0.118079。用以下命令从仓库根目录构建。

```bash
export SONARQUBE_HOME=/path/to/sonarqube-26.1.0.118079
./sonarqube-community-worker-plugin/build.sh
```

脚本使用发行包里的 `lib/sonar-application-26.1.0.118079.jar` 编译，在独立 JVM 中验证参数范围、默认值和核心扩展发现，然后生成 `sonarqube-community-worker-plugin/target/sonarqube-community-worker-plugin-26.1.0.118079.jar` 并输出 SHA-256。脚本不联网、不构建镜像、不推送。仓库根目录的 `build.sh` 是上游集群镜像构建和发布脚本，请勿用它构建本模块。

## 单实例安装

1. 把 JAR 放到 SonarQube 进程可读的 `/opt/sonarqube/agents/`。该目录可以单独挂载。请将它与 `extensions/plugins` 和 `lib/extensions` 分开，避免普通插件扫描器加载这个 JAR。
2. 将以下 JVM 参数分别追加到 Web 和 CE 进程的现有启动参数。Java Agent 仅使 JVM 能发现核心扩展，不修改字节码。若已配置分支插件，保留原来的两个 Agent 参数以及内存配置。
3. 给 Web 和 CE 设置相同的环境变量 `SQ_CE_WORKERS`，然后完整重启实例。省略时默认为 1。支持 1 到 10 的十进制整数，空值或越界会阻止启动。建议先用 2 做负载验证。

```text
-javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.118079.jar
```

使用 Community Branch Plugin 26.1.0 时，两个 JVM 的参数可以按以下方式组合。这里仅展示 Agent 相关部分，实际部署时保留原有的其它选项。

```properties
sonar.web.javaAdditionalOpts=-javaagent:/opt/sonarqube/extensions/plugins/sonarqube-community-branch-plugin-26.1.0.jar=web -javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.118079.jar
sonar.ce.javaAdditionalOpts=-javaagent:/opt/sonarqube/extensions/plugins/sonarqube-community-branch-plugin-26.1.0.jar=ce -javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.118079.jar
```

如果 Helm Chart 使用 `jvmOpts` 和 `jvmCeOpts`，将上面的参数分别追加到对应字段，并在 Pod 环境变量中提供 `SQ_CE_WORKERS`。仅放置 JAR 不会激活扩展。

## 验证与回退

- 查看 Web 和 CE 日志中 `Loaded core extensions` 是否包含 `Community CE Workers`。设置为 2 时，CE 日志应出现 `Compute Engine will use 2 concurrent workers`。
- 管理员可以通过 `GET /api/ce/worker_count` 查看 Web 进程读取的数量。26.1 会因为检测到 Provider 返回 `canSetWorkerCount=true`。本模块没有注册 `set_worker_count` 写接口，界面保存操作不可用，调整数量需要修改环境变量并重启。实际并发以 CE 日志和任务记录为准。
- 同时提交两个不同项目的扫描，检查后台任务的开始、结束时间是否有重叠，并核对结果。再对同一项目的两个分支重复测试，确认它们依次处理。上线前应使用真实负载比较排队时间、数据库负载和 JVM 内存。
- 降为单 Worker 时将 `SQ_CE_WORKERS` 设为 `1` 并重启。完全卸载时从 Web 和 CE 移除本模块的 Agent 参数，移除环境变量及对应 JAR 并重启。保留分支插件设置。本模块不保存任何数据库配置。
