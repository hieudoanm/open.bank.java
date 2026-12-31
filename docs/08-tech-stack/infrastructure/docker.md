# Docker and Docker Compose

Docker provides the reproducible local topology and the images used by the
Kubernetes manifests. The implementation uses Java 21/Spring Boot backend
images, a static React frontend served by nginx, PostgreSQL 17, and KRaft-mode
Apache Kafka.

## Backend images

Each service in `packages/server/` has its own multi-stage Dockerfile:

1. `eclipse-temurin:21-jdk` copies the Gradle wrapper and backend source, then
   builds that service's `bootJar`.
2. `eclipse-temurin:21-jre` runs the jar as the non-root `openbank` user.

The images are service-specific (`api-gateway`, `auth`, `accounts`, `transfer`,
`transactions`) but share the same shape. Flyway migrations are packaged in
each jar and run at service startup.

## Frontend image

`packages/apps/cross/tauri/Dockerfile` builds the Vite production bundle in a
Node image, then copies `dist/` into an nginx runtime image. nginx serves the
single-page application and proxies `/api/` to `api-gateway:8080`, so the
frontend can use same-origin API URLs in Compose and Kubernetes.

## Compose topology

The root `docker-compose.yaml` starts:

- `postgres:17.6-alpine` with one database per microservice
- `apache/kafka:3.9.0` in single-node KRaft mode
- `kafka-init` to create the four Open Bank topics
- the five Spring Boot services
- the nginx frontend

Kafka advertises `kafka:9092` to containers and `localhost:29092` to host tools.
Auto-topic creation is disabled; `kafka-init` creates topics explicitly.

The frontend publishes `${FRONTEND_PORT:-3000}:80`. Backend service ports are
also published for local debugging, but browser traffic should use the frontend
or the gateway rather than direct service ports.

## Operational rules

- Pin image tags; never use `latest`.
- Run application containers as non-root where the base image supports it.
- Keep secrets out of images. Compose uses local development placeholders from
  environment variables.
- Do not store service state inside application containers. PostgreSQL uses the
  named `postgres-data` volume.
- Use health checks and explicit dependency ordering, but do not treat Compose
  `depends_on` as a substitute for application-level retries.
- Validate changes with `docker compose config` before starting the stack.
