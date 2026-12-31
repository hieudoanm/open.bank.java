.PHONY: dev infra server frontend build test docker-up docker-down k8s-apply k8s-delete

dev: infra
	@echo "Run './gradlew :packages:server:api-gateway:bootRun' and service bootRun tasks, or use make docker-up."

infra:
	docker compose up -d postgres kafka kafka-init

server:
	./gradlew verify

frontend:
	pnpm -C packages/apps/cross/tauri dev

build:
	./gradlew verify
	pnpm -C packages/apps/cross/tauri build

test:
	./gradlew verify
	pnpm -C packages/apps/cross/tauri typecheck
	pnpm -C packages/apps/cross/tauri lint
	pnpm -C packages/apps/cross/tauri test

docker-up:
	docker compose up --build

docker-down:
	docker compose down

k8s-apply:
	kubectl apply -k packages/k8s/

k8s-delete:
	kubectl delete -k packages/k8s/
