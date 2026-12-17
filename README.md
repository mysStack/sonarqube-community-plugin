# SonarQube Community Worker Plugin

为 **SonarQube Community 26.1.0.118079** 增加可配置的后台分析并发数。一个 JAR 就能让同一实例的 Compute Engine（CE）并行处理不同项目的报告。适用于多个项目同时提交扫描、报告经常排队的场景。同一项目的报告仍按顺序处理。

插件通过 Java Agent 加载。Web 和 CE 进程使用同一份 JAR，无需替换前端或安装分支插件。

## 官方 Helm Chart 的 values.yaml

适用 [SonarSource Chart 2026.1.2](https://github.com/SonarSource/helm-chart-sonarqube/blob/sonarqube-2026.1.2-sonarqube-dce-2026.1.2/charts/sonarqube/values.yaml#L416-L431)、Community `26.1.0.118079` 和 [Worker 26.1.0](https://github.com/mysStack/sonarqube-community-plugin/releases/tag/v26.1.0)。在已有的 `values.yaml` 中按下面两部分核对，部署后直接看第 4 节。

### 1. 保留 plugins.install 中的普通插件

官方默认值为 `plugins.install: []`。只安装 Worker 时保持为空。下面以已经使用 Community Branch Plugin 的环境为例，保留原有下载列表、分支插件的 Web 和 CE 参数及配套 WebApp。

```yaml
plugins:
  install:
    - "https://gh-proxy.com/https://github.com/mc1arke/sonarqube-community-branch-plugin/releases/download/26.1.0/sonarqube-community-branch-plugin-26.1.0.jar"
  noCheckCertificate: false
```

**不要用这个示例覆盖已有列表。** 列表非空时，官方安装脚本会先清空 `extensions/plugins` 下的文件，再下载列表中的 JAR。Worker 26.1.0 是 Java Agent，放进此目录会导致 Web 启动报错 `Plugin key is missing from manifest`。

### 2. 追加 Worker 下载、挂载和启动参数

下面的配置将 Worker 单独下载到 `/opt/sonarqube/agents`。已有同名列表时只追加条目。若已配置 Web 或 CE 的 `javaAdditionalOpts`，在原值后追加对应的 `-javaagent`，每个进程只加载一次。

```yaml
env:
  - name: SQ_CE_WORKERS
    value: "2"
  - name: SONAR_WEB_JAVAADDITIONALOPTS
    value: "-javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.jar"
  - name: SONAR_CE_JAVAADDITIONALOPTS
    value: "-javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.jar"

extraVolumes:
  - name: worker-agent
    emptyDir: {}

extraVolumeMounts:
  - name: worker-agent
    mountPath: /opt/sonarqube/agents
    readOnly: true

extraInitContainers:
  - name: install-worker-agent
    image: curlimages/curl:8.23.0@sha256:3fb7e13e5d179a845c97d78204f3f1064d1907037f26a3ebf91710571151fd93
    securityContext:
      runAsNonRoot: true
      runAsUser: 1000
      runAsGroup: 0
      allowPrivilegeEscalation: false
      readOnlyRootFilesystem: true
      capabilities:
        drop: ["ALL"]
      seccompProfile:
        type: RuntimeDefault
    volumeMounts:
      - name: worker-agent
        mountPath: /agents
    workingDir: /agents
    command: ["/bin/sh", "-eu", "-c"]
    args:
      - |
        jar=sonarqube-community-worker-plugin-26.1.0.jar
        url="https://gh-proxy.com/https://github.com/mysStack/sonarqube-community-plugin/releases/download/v26.1.0/$jar"
        sha=57b6099dfa644b593cb181703afbd02f9017cb7c32546a7304fa758735c66b92
        curl --proto '=https' --proto-redir '=https' -fsSL --retry 3 \
          --connect-timeout 10 --max-time 120 -o "$jar.part" "$url"
        printf '%s  %s\n' "$sha" "$jar.part" | sha256sum -c -
        chmod 0644 "$jar.part"
        mv -f "$jar.part" "$jar"
```

修改 `SQ_CE_WORKERS` 的值即可调整并发数，范围为 `"1"` 到 `"10"`。Pod 重建时会通过第三方代理 `gh-proxy.com` 重新下载并校验 JAR。可去掉 URL 前缀 `https://gh-proxy.com/` 直连 GitHub。下载或校验失败会阻止主容器启动。

## 1. 获取 JAR

发布后，在 [Releases](https://github.com/mysStack/sonarqube-community-plugin/releases) 中选择与 SonarQube 版本匹配的 JAR。用 `sha256sum` 和发布说明中的 SHA-256 核对文件后，直接进入第 2 步。

### 本地打包

在仓库根目录使用 GNU Make、JDK 21、Bash 和 `sha256sum`。如已有 SonarQube 发行包，将 `SONARQUBE_HOME` 指向解压目录。

```bash
export SONARQUBE_HOME=/opt/sonarqube
make package
```

也可以直接执行 `make`。未设置 `SONARQUBE_HOME` 时，首次构建会用 `curl` 下载约 867 MiB 的官方发行包，验证 SHA-256 后用 `unzip` 提取编译依赖。后续构建会复用 `target/deps/` 中的依赖。

打包会自动运行测试。成功后生成 `target/sonarqube-community-worker-plugin-26.1.0-dev.jar` 并打印 SHA-256。只需部署这一个文件。单独运行测试用 `make test`，清理构建产物用 `make clean`，已缓存的依赖会保留。

### 版本规范

**先看 SonarQube 的前两段版本号，再选插件修复版。** 例如，SonarQube `26.1.0.118079` 对应插件 `26.1.x`。插件第三段从 `0` 开始，修复一次递增一次。安装前还应核对 Release 中列出的完整 SonarQube 版本。当前仅验证过 `26.1.0.118079`。

| 场景 | Git 标签 | JAR 文件名 |
| --- | --- | --- |
| 首个正式版 | `v26.1.0` | `sonarqube-community-worker-plugin-26.1.0.jar` |
| 第一次插件修复 | `v26.1.1` | `sonarqube-community-worker-plugin-26.1.1.jar` |
| 首个正式版的候选版本 | `v26.1.0-rc.1` | `sonarqube-community-worker-plugin-26.1.0-rc.1.jar` |
| 无标签的开发构建 | 无 | `sonarqube-community-worker-plugin-26.1.0-dev.jar` |

只有 Git 标签带前缀 `v`。Release 标题、文件名和 JAR 清单中的 `Implementation-Version` 均使用去掉前缀的插件版本。清单中的 `SonarQube-Version` 和编译依赖保留完整的四段版本号。

### 标签校验和自动发布

在仓库根目录运行以下命令可校验版本格式并模拟打包。该命令只生成本地文件，不会创建或推送标签。

```bash
RELEASE_TAG=v26.1.0 make package
```

[GitHub Actions](.github/workflows/worker.yml) 在插件、Makefile 或工作流变更推送到分支时自动构建和测试，临时产物保留 7 天。正式发布时，在包含此工作流的提交上推送 `v26.1.N` 标签。候选版使用 `v26.1.N-rc.M`，其中 `N` 从 0 开始，`M` 从 1 开始。测试及版本校验通过后，工作流创建正式或预发布 Release，附上 JAR 并在说明中列出目标 SonarQube 版本和 SHA-256。

当前构建会拒绝 `v1.0.0`、`v26.2.0` 以及直接使用完整构建号的 `v26.1.0.118079`。适配新的 SonarQube 系列时，先在 [Makefile](Makefile) 中更新 `SQ_VERSION` 和两个 SHA-256 校验值，重新编译并验证兼容性，再从新系列的修复号 `0` 开始发布。

## 2. 加载插件

下方示例使用正式版文件名 `sonarqube-community-worker-plugin-26.1.0.jar`。若使用本地开发版、候选版或修复版，请将两条启动参数中的文件名替换为实际文件名。

将 JAR 放到 SonarQube 进程可读的 `/opt/sonarqube/agents/` 目录。若目录不存在，先创建它。请将 Agent 与 `extensions/plugins/` 下的普通插件分开存放。

在 `conf/sonar.properties` 中配置 Web 和 CE 的启动参数。若对应属性已有值，在原值后加一个空格并追加下方的 `-javaagent` 参数，保留原有设置。

```properties
sonar.web.javaAdditionalOpts=-javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.jar
sonar.ce.javaAdditionalOpts=-javaagent:/opt/sonarqube/agents/sonarqube-community-worker-plugin-26.1.0.jar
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
