#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Requires an explicitly selected local cluster. Never target an unknown context.
context="$(kubectl config current-context)"
case "$context" in minikube|reliability|kind-reliability|docker-desktop) ;; *) echo "Select the minikube, reliability, kind-reliability, or docker-desktop local context first."; exit 1;; esac
if [ ! -f .env ]; then node scripts/init-local.mjs; fi
kubectl apply -f kubernetes/platform.yaml
kubectl apply -f kubernetes/rbac.yaml
kubectl -n reliability create secret generic platform-secrets --from-env-file=.env --dry-run=client -o yaml | kubectl apply -f -
kubectl -n reliability create configmap otel-config --from-file=config.yml=monitoring/opentelemetry/collector.yml --dry-run=client -o yaml | kubectl apply -f -
kubectl -n reliability create configmap prometheus-config --from-file=config.yml=monitoring/prometheus/prometheus.yml --dry-run=client -o yaml | kubectl apply -f -
kubectl apply -f kubernetes/monitoring.yaml
kubectl -n reliability create configmap grafana-datasource --from-file=config.yml=monitoring/grafana/provisioning/datasources/prometheus.yml --dry-run=client -o yaml | kubectl apply -f -
kubectl -n reliability create configmap grafana-provider --from-file=config.yml=monitoring/grafana/provisioning/dashboards/default.yml --dry-run=client -o yaml | kubectl apply -f -
kubectl -n reliability create configmap grafana-dashboard --from-file=services.json=monitoring/grafana/dashboards/services.json --dry-run=client -o yaml | kubectl apply -f -
kubectl apply -f kubernetes/grafana.yaml
kubectl apply -f kubernetes/demo-services.yaml
kubectl -n reliability create configmap load-generator-code --from-file=LoadGenerator.java=services/load-generator/LoadGenerator.java --dry-run=client -o yaml | kubectl apply -f -
kubectl apply -f kubernetes/load-generator.yaml
kubectl -n reliability rollout status deployment/backend --timeout=300s
kubectl -n reliability rollout status deployment/frontend --timeout=180s
printf 'Open with: kubectl -n reliability port-forward service/frontend 5174:8080\n'
