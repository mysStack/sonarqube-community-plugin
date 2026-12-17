{{- define "sonarqube.workerJar" -}}
{{- printf "sonarqube-community-worker-plugin-%s.jar" .Values.plugins.worker.version -}}
{{- end -}}

{{/* Append to the effective JVM options after upstream resolves env, JMX and truststore settings. */}}
{{- define "sonarqube.serverEnv" -}}
{{- $env := include "sonarqube.combined_env" . | fromJsonArray -}}
{{- if .Values.plugins.worker.enabled -}}
  {{- $agent := printf "-javaagent:%s/agents/%s" .Values.sonarqubeFolder (include "sonarqube.workerJar" .) -}}
  {{- range $entry := $env -}}
    {{- if has $entry.name (list "SONAR_WEB_JAVAOPTS" "SONAR_CE_JAVAOPTS") -}}
      {{- $_ := set $entry "value" (printf "%s %s" $entry.value $agent | trim) -}}
    {{- end -}}
  {{- end -}}
  {{- $env = append $env (dict "name" "SQ_CE_WORKERS" "value" (toString .Values.plugins.worker.count)) -}}
{{- end -}}
{{- toJson $env -}}
{{- end -}}

{{- define "sonarqube.workerInit" -}}
{{- $worker := .Values.plugins.worker -}}
- name: install-worker
  image: {{ $worker.image | quote }}
  imagePullPolicy: {{ .Values.image.pullPolicy }}
  securityContext: {{ include "sonarqube.initContainerSecurityContext" . | nindent 4 }}
  {{- with .Values.initContainers.resources }}
  resources: {{ toYaml . | nindent 4 }}
  {{- end }}
  volumeMounts:
    - name: sonarqube
      mountPath: /worker-agents
      subPath: worker-agents
  workingDir: /worker-agents
  env:
    - name: WORKER_JAR
      value: {{ include "sonarqube.workerJar" . | quote }}
    - name: WORKER_URL
      value: {{ $worker.url | quote }}
    - name: WORKER_SHA256
      value: {{ $worker.sha256 | quote }}
    {{- include "sonarqube.install-plugins-proxy.env" . | nindent 4 }}
  command:
    - sh
    - -eu
    - -c
    - |
      verify() {
        printf '%s  %s\n' "$WORKER_SHA256" "$1" | sha256sum -c -
      }
      if [ -f "$WORKER_JAR" ] && [ ! -L "$WORKER_JAR" ] && verify "$WORKER_JAR"; then
        exit 0
      fi
      tmp=$(mktemp .worker.XXXXXX)
      trap 'rm -f "$tmp"' EXIT
      curl --proto '=https' --proto-redir '=https' --fail --silent --show-error \
        --location --retry 3 --connect-timeout 10 --max-time 90 --output "$tmp" "$WORKER_URL"
      verify "$tmp"
      chmod 0444 "$tmp"
      mv -f "$tmp" "$WORKER_JAR"
{{- end -}}
