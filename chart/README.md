# ldproxy Helm chart

Deploys [ldproxy](https://github.com/interactive-instruments/ldproxy) on Kubernetes.

```sh
helm install ldproxy oci://registry-1.docker.io/iide/ldproxy-chart --version <version>
```

Chart versions follow ldproxy versions, so chart version `4.9.0` deploys ldproxy `4.9.0` by default. Snapshots of the main branch are published as version `0.0.0-next`. All values are validated against `values.schema.json`, so typos and unknown keys fail at install time.

## Configuration

Settings from the application's base configuration are exposed under `cfg` and passed to the container as environment variables. Values left empty are not set, so the application default applies.

If the store source given in `cfg.source` contains a `cfg.yml`, its settings may override the values set here.

| Value | Environment variable | Default |
|-------|----------------------|---------|
| `cfg.externalUrl` | `EXTERNAL_URL` | |
| `cfg.source` | `STORE_SOURCE_1` | see below |
| `cfg.modules.startup` | `STARTUP` | `ASYNC` |
| `cfg.modules.minMaturity` | `MIN_MATURITY` | `CANDIDATE` |
| `cfg.modules.minMaintenance` | `MIN_MAINTENANCE` | `LOW` |
| `cfg.jobs.queue` | `JOBS_QUEUE` | `LOCAL` |
| `cfg.jobs.maxConcurrent` | `JOBS_MAX_CONCURRENT` | `1` |
| `cfg.redis.nodes` | `REDIS_NODES` | `[]` |
| `cfg.auditLog.enabled` | `AUDIT_LOG` | `false` |
| `cfg.logging.level` | `LOG_LEVEL` | `INFO` |
| `cfg.logging.apiRequests` | `LOG_API_REQUESTS` | `false` |
| `cfg.logging.apiRequestUsers` | `LOG_API_REQUESTS_USERS` | `false` |
| `cfg.logging.apiRequestHeaders` | `LOG_API_REQUESTS_HEADERS` | `false` |
| `cfg.logging.apiRequestBodies` | `LOG_API_REQUESTS_BODIES` | `false` |
| `cfg.logging.sqlQueries` | `LOG_SQL_QUERIES` | `false` |
| `cfg.logging.sqlResults` | `LOG_SQL_RESULTS` | `false` |
| `cfg.logging.s3` | `LOG_S3` | `false` |
| `cfg.logging.configDumps` | `LOG_CONFIG_DUMPS` | `false` |
| `cfg.logging.stackTraces` | `LOG_STACK_TRACES` | `false` |
| `cfg.logging.wiring` | `LOG_WIRING` | `false` |

### Store source

`cfg.source` adds a single store source on top of the default one. It is passed through as is, so every property of a store source can be used:

```yaml
cfg:
  source:
    type: S3
    src: https://minio.example.org/bucket
    content: ALL
```

Type `OCI` is special: the image given in `src` is mounted at `/cfg` as an image volume and passed on as an `FS` source with `src: /cfg`. All other properties are passed through. `pullPolicy` sets the pull policy of the image volume.

```yaml
cfg:
  source:
    type: OCI
    src: oci.example.org/configs/my-cfg:1.0.0
    pullPolicy: IfNotPresent
```

Image volumes need Kubernetes 1.36 or later.

### Environment variables

`extraEnv` is a map keyed by variable name. Maps merge across values files, so each layer can add or override single variables, or remove one by setting it to `null`. A map value is used as is, for example for `valueFrom`:

```yaml
extraEnv:
  CFG_DIR: /cfg/
  DB_HOST:
    valueFrom:
      secretKeyRef:
        name: db-app
        key: host
```

## Other values

| Value | Description | Default |
|-------|-------------|---------|
| `image.repository` | Container image | `iide/ldproxy` |
| `image.tag` | Image tag | chart `appVersion` |
| `javaOpts` | `JAVA_OPTS` of the container | `-XX:InitialHeapSize=256m -XX:MaxRAMPercentage=75.0` |
| `dataVolume.sizeLimit` | Size limit of the `emptyDir` mounted at `/data` | `1Gi` |
| `service.port` / `service.opsPort` | Ports for the API and for ops (health, metrics) | `7080` / `7081` |
| `ingress.*` | Ingress; `hosts` is required when enabled | disabled |
| `httproute.*` | Gateway API HTTPRoute; `gateway` is required when enabled. `pathOps` exposes the ops port under a prefix | disabled |
| `extraVolumes` / `extraVolumeMounts` | Additional volumes and mounts | `[]` |
| `extraInitContainers` | Init containers | `[]` |

Probes, resources, autoscaling, security contexts and scheduling follow the usual chart conventions, see `values.yaml`.

## Use as a dependency

The chart can be used several times in one parent chart via aliases. The alias becomes the name of each instance:

```yaml
dependencies:
  - name: ldproxy-chart
    alias: ldproxy-demo
    version: <version>
    repository: oci://registry-1.docker.io/iide
```
