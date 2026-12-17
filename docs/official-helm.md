# 在未修改的 SonarSource Chart 中启用 Worker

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
