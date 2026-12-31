# Kubernetes manifests

Kustomize base for the Java/Open Bank demo topology: PostgreSQL, Kafka, five Spring Boot microservices, the React frontend, and ingress.

```bash
kubectl apply -k packages/k8s/
kubectl kustomize packages/k8s/
```

The bundled PostgreSQL and Kafka deployments are single-node demo workloads. For production, point `platform-config` and `openbank-secrets` at managed PostgreSQL/Kafka services and replace `IMAGE_TAG` with immutable image digests or tags.
