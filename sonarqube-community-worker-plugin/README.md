# Worker 插件兼容性与排查

[返回插件安装指南](../README.md)

## 适用版本

当前适配 SonarQube Community `26.1.0.118079`。插件系列为 `26.1.x`，选包时请参考[版本规范](../README.md#版本规范)。

插件通过 Java Agent 让 SonarQube 发现 `CoreExtension`，在 Web 和 CE 中注册 `WorkerCountProvider`。它不改写字节码，不向数据库写入配置，也不改变任务领取和结果写入逻辑。升级 SonarQube 前请重新验证这些内部接口。

## 常见问题

### 放入 JAR 后仍然只有一个 Worker

检查 Web 和 CE 日志中是否都出现了 `Community CE Workers`。只复制 JAR 不会加载插件。确保两个进程都能读到同一个文件，且启动参数都包含它的绝对路径。环境变量 `SQ_CE_WORKERS` 未设置时默认值为 1。

### 界面显示可以调整数量，但保存失败

管理员可通过 `GET /api/ce/worker_count` 查看 Web 进程读取的配置。26.1 检测到 Provider 后会返回 `canSetWorkerCount=true`，但本插件没有注册 `set_worker_count` 写接口。请修改服务环境变量并重启。实际执行情况以 CE 日志和任务记录为准。

### 需要安装 Community Branch Plugin 吗

Worker 插件可单独使用。如果已经安装 Community Branch Plugin 26.1.0，保留原有的 `=web` 和 `=ce` 参数，再追加 Worker 插件的 Agent。以下示例使用 Worker 插件 `26.1.0`，请按实际 JAR 文件名调整。

```properties
sonar.web.javaAdditionalOpts=-javaagent:/opt/sonarqube/extensions/plugins/sonarqube-community-branch-plugin-26.1.0.jar=web -javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.jar
sonar.ce.javaAdditionalOpts=-javaagent:/opt/sonarqube/extensions/plugins/sonarqube-community-branch-plugin-26.1.0.jar=ce -javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.jar
```

Worker 插件自身不接受 `=web`、`=ce` 或数量参数。请勿同时加载其他提供 `WorkerCountProvider` 的插件。

### 已启用多个 Worker，为什么任务仍会排队

同一项目的报告仍然串行处理。验证并发时请选择两个不同的项目，检查 CE 任务的开始和结束时间。评估扩容收益时，分别比较报告的排队时间和处理时间，同时观察数据库负载与 JVM 内存。

## 构建说明

在仓库根目录执行 `make package`。参见[本地打包和自动发布](../README.md#1-获取-jar)。Makefile 会校验编译依赖 `lib/sonar-application-26.1.0.118079.jar`，在独立 JVM 中测试默认值、参数范围和扩展发现。根目录的 `build.sh` 属于上游的镜像发布流程，插件打包和自动发布均不使用它。
