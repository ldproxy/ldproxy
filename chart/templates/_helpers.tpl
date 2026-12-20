{{/*
Expand the name of the chart.
*/}}
{{- define "ldproxy.name" -}}
{{- $chartName := ternary "ldproxy" .Chart.Name (eq .Chart.Name "ldproxy-chart") }}
{{- default $chartName .Values.nameOverride | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/*
Create a default fully qualified app name.
We truncate at 63 chars because some Kubernetes name fields are limited to this (by the DNS naming spec).
If release name contains chart name it will be used as a full name.
*/}}
{{- define "ldproxy.fullname" -}}
{{- if .Values.fullnameOverride }}
{{- .Values.fullnameOverride | trunc 63 | trimSuffix "-" }}
{{- else }}
{{- $name := include "ldproxy.name" . }}
{{- if contains $name .Release.Name }}
{{- .Release.Name | trunc 63 | trimSuffix "-" }}
{{- else }}
{{- printf "%s-%s" .Release.Name $name | trunc 63 | trimSuffix "-" }}
{{- end }}
{{- end }}
{{- end }}

{{/*
Allow the release namespace to be overridden for multi-namespace deployments in combined charts.
*/}}
{{- define "ldproxy.namespace" -}}
{{- default .Release.Namespace .Values.namespaceOverride | trunc 63 | trimSuffix "-" -}}
{{- end -}}


{{/*
Create chart name and version as used by the chart label.
*/}}
{{- define "ldproxy.chart" -}}
{{- printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/*
Common labels
*/}}
{{- define "ldproxy.labels" -}}
helm.sh/chart: {{ include "ldproxy.chart" . }}
{{ include "ldproxy.selectorLabels" . }}
{{- if .Chart.AppVersion }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
{{- end }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end }}

{{/*
Selector labels
*/}}
{{- define "ldproxy.selectorLabels" -}}
app.kubernetes.io/name: {{ include "ldproxy.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{/*
Create the name of the service account to use
*/}}
{{- define "ldproxy.serviceAccountName" -}}
{{- if .Values.serviceAccount.create }}
{{- default (include "ldproxy.fullname" .) .Values.serviceAccount.name }}
{{- else }}
{{- default "default" .Values.serviceAccount.name }}
{{- end }}
{{- end }}

{{/*
Store source passed through as STORE_SOURCE_1. Type OCI is mounted as an image volume at /cfg
and passed on as an FS source. pullPolicy only applies to OCI and is not part of the store source.
*/}}
{{- define "ldproxy.storeSource" -}}
{{- $source := omit .Values.cfg.source "pullPolicy" -}}
{{- if eq (include "ldproxy.isOciSource" .) "true" -}}
{{- $source = merge (dict "type" "FS" "src" "/cfg") (omit $source "type" "src") -}}
{{- end -}}
{{- toJson $source -}}
{{- end }}

{{- define "ldproxy.isOciSource" -}}
{{- eq (.Values.cfg.source.type | default "") "OCI" -}}
{{- end }}

{{/*
Environment variables substituted in cfg.base.yml. Unset values are omitted so the application defaults apply.
*/}}
{{- define "ldproxy.cfgEnv" -}}
{{- $cfg := .Values.cfg -}}
{{- $env := dict
  "EXTERNAL_URL" $cfg.externalUrl
  "STARTUP" $cfg.modules.startup
  "MIN_MATURITY" $cfg.modules.minMaturity
  "MIN_MAINTENANCE" $cfg.modules.minMaintenance
  "JOBS_QUEUE" $cfg.jobs.queue
  "JOBS_MAX_CONCURRENT" $cfg.jobs.maxConcurrent
  "AUDIT_LOG" $cfg.auditLog.enabled
  "LOG_LEVEL" $cfg.logging.level
  "LOG_API_REQUESTS" $cfg.logging.apiRequests
  "LOG_API_REQUESTS_USERS" $cfg.logging.apiRequestUsers
  "LOG_API_REQUESTS_HEADERS" $cfg.logging.apiRequestHeaders
  "LOG_API_REQUESTS_BODIES" $cfg.logging.apiRequestBodies
  "LOG_SQL_QUERIES" $cfg.logging.sqlQueries
  "LOG_SQL_RESULTS" $cfg.logging.sqlResults
  "LOG_S3" $cfg.logging.s3
  "LOG_CONFIG_DUMPS" $cfg.logging.configDumps
  "LOG_STACK_TRACES" $cfg.logging.stackTraces
  "LOG_WIRING" $cfg.logging.wiring
-}}
{{- with $cfg.redis.nodes }}
{{- $_ := set $env "REDIS_NODES" (toJson .) }}
{{- end }}
{{- with $cfg.source }}
{{- $_ := set $env "STORE_SOURCE_1" (include "ldproxy.storeSource" $) }}
{{- end }}
{{- range $name, $value := $env }}
{{- if not (or (kindIs "invalid" $value) (eq (toString $value) "")) }}
- name: {{ $name }}
  value: {{ toString $value | quote }}
{{- end }}
{{- end }}
{{- end }}
