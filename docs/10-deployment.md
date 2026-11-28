# Deployment, CI/CD and optional AWS

## Docker Compose

`./scripts/start-local.sh` builds and starts the complete stack. All published
ports bind to localhost. PostgreSQL, Prometheus and Grafana have named volumes.
The services run as non-root in the application images. Backend heap is bounded
relative to container memory; demo heaps are limited to 128 MB.

Compose is the primary local demonstration. Leave production TLS and external
access configuration to an explicit deployment; do not publish the local demo
ports on the internet.

## Local Kubernetes

The repository contains namespace, deployments, services, PVC, config map,
namespace-scoped pod-reader RBAC, ingress, demo workload, and generated-secret
handling. No credential values are embedded in manifests. Secrets are generated
from ignored `.env` through `kubectl create secret ... --dry-run=client`.

The deployment script only accepts known local context names. It never switches
your active context automatically. Docker Desktop Kubernetes can reuse locally
built Docker images; kind and Minikube require image loading:

```bash
# Minikube example, if you choose it:
minikube start -p reliability --driver=docker --memory=4096 --cpus=2
minikube -p reliability image load cloud-reliability-backend:local
minikube -p reliability image load cloud-reliability-frontend:local
minikube -p reliability image load cloud-reliability-demo:local

# Or, after creating a kind cluster named reliability:
kind load docker-image cloud-reliability-backend:local cloud-reliability-frontend:local cloud-reliability-demo:local --name reliability

./scripts/deploy-local-k8s.sh
kubectl -n reliability port-forward service/frontend 5174:8080
```

Open `http://localhost:5174`. The Kubernetes database is independent of the Compose
database. An nginx ingress controller and a `reliability.local` host mapping are
needed to use the supplied ingress. Port-forwarding works without an ingress
controller. Grafana can be forwarded with `service/grafana 3002:3000`.

The backend runs one replica. Readiness/liveness/startup probes and CPU/memory
limits are configured. PostgreSQL has a PVC; the Kubernetes Prometheus/Grafana
example is ephemeral, while the Compose deployment persists their data. Add PVCs
before relying on Kubernetes monitoring history across pod replacement.

For a controlled pod-failure demonstration, delete a pod in the **reliability**
namespace only and watch its deployment replace it. This is separate from API
error injection. A stopped service with no completed requests should produce
missing-data/pod-health evidence, not an invented HTTP success percentage.

To stop the Kubernetes demonstration without deleting its database:

```bash
kubectl -n reliability scale deployment --all --replicas=0
kubectl -n reliability delete job demo-load --ignore-not-found
```

Deleting the namespace also deletes its PVC and is not the normal stop command.

## CI/CD

`.github/workflows/ci.yml` compiles/tests Java (including PostgreSQL Testcontainers),
builds React, and builds three Docker images. Pull requests do not publish images.
Trusted pushes to `main` publish immutable commit-tagged images to GHCR using the
workflow's scoped package permission.

`.github/workflows/deploy.yml` is an optional manual deployment to a pre-provisioned
namespace. Configure a protected `staging` environment and its `KUBE_CONFIG` secret
using a restricted service account. The workflow requires a 40-character tested
commit SHA and waits for deployment rollouts. Registry credentials/imagePullSecrets
must already be configured if the images are private. The local deployment script
is not silently run against a remote cluster.

These workflows are supplied as repository configuration; local verification does
not claim they have run on GitHub. Create/push your GitHub repository when ready.

## AWS integration

The Java `CloudWatchService` uses AWS SDK v2's default credential chain. Prefer an
instance/task role. ADMIN can register an EC2 instance ID and region for an assigned
logical service. The read endpoint retrieves the previous hour of averaged CPU
metrics with a ten-second API limit. No AWS root credentials are required.

Terraform provisions a small VPC/public subnet, one EC2 host with encrypted disk
and IMDSv2, ECR repositories, restricted HTTPS security group, SSM access and
read-only CloudWatch/pull-image permissions. EKS, NAT Gateway and RDS are not
required. This is optional paid infrastructure; none is created by local startup.

```bash
cd terraform
terraform init
terraform validate
terraform plan -var='allowed_cidr=YOUR_PUBLIC_IP/32'
# Review cost and the plan before applying in your own AWS account.
```

An apply provisions infrastructure and installs Docker on EC2. It does not silently
publish the application or configure a domain/TLS certificate. Use SSM to configure
the host, provide external secrets, install Compose, pull your tested linux/amd64
images from ECR, and configure a TLS reverse proxy on 443. Keep database and metrics
ports internal. Test the exact cloud deployment before calling it production-ready.
Set an AWS budget alarm and destroy unused infrastructure after the demonstration.
The full observability stack may need a larger host than the illustrative t3.small;
measure resource consumption rather than assuming the small host is sufficient.
