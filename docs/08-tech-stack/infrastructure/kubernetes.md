# Kubernetes manifests

The repository contains a Kustomize base in [`packages/k8s/`](../../../packages/k8s/) for
the Java/Open Bank demo topology. Render it with:

```bash
kubectl kustomize packages/k8s/
```

Apply it to a local or demo cluster with:

```bash
kubectl apply -k packages/k8s/
```

## Workloads

The base declares:

- namespace `openbank`
- a single-node PostgreSQL `Deployment`, `Service`, PVC, and database-init
  `ConfigMap`
- a single-node KRaft Kafka `Deployment` and `Service`
- five Spring Boot microservice `Deployment`/`Service` pairs
- the React/nginx frontend
- an ingress routing `/api` to `api-gateway` and `/` to `frontend`
- demo `platform-config` and `openbank-secrets` objects

The Java services use `/readyz` and `/healthz` probes, CPU/memory requests and
limits, non-root container settings, and read-only root filesystem settings.
PostgreSQL and Kafka are single-node demo dependencies rather than production
database or messaging clusters.

## Configuration and secrets

`platform.yaml` contains development-placeholder values so a local cluster can
render and run the demo without extra setup. Real deployments must replace:

- `postgres-password`
- `jwt-secret`
- `internal-service-token`
- `IMAGE_TAG` image placeholders

Use a secret manager or External Secrets integration for real credentials. Use
immutable image tags or digests rather than mutable tags.

## Pod security

The namespace enforces the baseline pod-security standard and audits/warns at
the restricted level. The Spring Boot workloads are hardened for restricted-style
execution, while the bundled PostgreSQL/Kafka demo images may require additional
volume and user configuration before they can satisfy every restricted rule.

## Production direction

For production, do not run hand-rolled single-node PostgreSQL or Kafka as the
system of record. Use managed PostgreSQL/Kafka services or mature operators,
TLS, network policies, private image registries, backup/restore procedures,
PodDisruptionBudgets, and environment-specific Kustomize overlays.
