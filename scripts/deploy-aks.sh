#!/usr/bin/env bash
# =============================================================================
# deploy-aks.sh
# Build, push Docker images to Azure Container Registry and deploy to AKS.
#
# Prerequisites:
#   - az CLI logged in:        az login
#   - kubectl connected:       az aks get-credentials --resource-group <rg> --name <cluster>
#   - ACR_NAME, AKS_RESOURCE_GROUP, AKS_CLUSTER set in environment or .env
#
# Usage:
#   ./scripts/deploy-aks.sh [--tag v1.2.3]   (default tag: git short SHA)
# =============================================================================
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ROOT_DIR}/.env"

CYAN='\033[0;36m'; GREEN='\033[0;32m'; RED='\033[0;31m'; NC='\033[0m'
info()  { echo -e "${CYAN}[INFO]${NC}  $*"; }
ok()    { echo -e "${GREEN}[OK]${NC}    $*"; }
error() { echo -e "${RED}[ERROR]${NC} $*" >&2; exit 1; }

# ── Load .env if present ──────────────────────────────────────────────────────
[[ -f "${ENV_FILE}" ]] && set -a && source "${ENV_FILE}" && set +a

# ── Parse arguments ───────────────────────────────────────────────────────────
IMAGE_TAG="${1:-}"
if [[ -z "${IMAGE_TAG}" ]]; then
    IMAGE_TAG="$(git -C "${ROOT_DIR}" rev-parse --short HEAD)-$(date +%Y%m%d%H%M%S)"
fi

# ── Required env vars ─────────────────────────────────────────────────────────
: "${ACR_NAME:?ACR_NAME must be set (e.g. export ACR_NAME=myregistry)}"
: "${AKS_RESOURCE_GROUP:?AKS_RESOURCE_GROUP must be set}"
: "${AKS_CLUSTER:?AKS_CLUSTER must be set}"

K8S_NAMESPACE="ai-platform"
SERVICES=("api-gateway" "billing-service" "notification-service")

info "Image tag     : ${IMAGE_TAG}"
info "ACR           : ${ACR_NAME}.azurecr.io"
info "AKS cluster   : ${AKS_CLUSTER} (${AKS_RESOURCE_GROUP})"
echo ""

# ── 1. Build Maven ────────────────────────────────────────────────────────────
info "Building Maven modules..."
cd "${ROOT_DIR}"
mvn clean package -DskipTests -q
ok "Maven build complete"

# ── 2. Log in to ACR ─────────────────────────────────────────────────────────
info "Logging in to ACR..."
az acr login --name "${ACR_NAME}"
ok "ACR login successful"

# ── 3. Build & push images ────────────────────────────────────────────────────
for svc in "${SERVICES[@]}"; do
    IMAGE="${ACR_NAME}.azurecr.io/${svc}"
    info "Building image: ${IMAGE}:${IMAGE_TAG}"
    docker build \
        --file "${ROOT_DIR}/${svc}/Dockerfile" \
        --tag  "${IMAGE}:${IMAGE_TAG}" \
        --tag  "${IMAGE}:latest" \
        "${ROOT_DIR}"
    docker push "${IMAGE}:${IMAGE_TAG}"
    docker push "${IMAGE}:latest"
    ok "Pushed ${IMAGE}:${IMAGE_TAG}"
done

# ── 4. Connect to AKS ─────────────────────────────────────────────────────────
info "Fetching AKS credentials..."
az aks get-credentials \
    --resource-group "${AKS_RESOURCE_GROUP}" \
    --name           "${AKS_CLUSTER}" \
    --overwrite-existing
ok "kubectl context updated"

# ── 5. Apply k8s manifests ────────────────────────────────────────────────────
info "Applying namespace, RBAC, ConfigMap, secrets template..."
kubectl apply -f "${ROOT_DIR}/k8s/common/namespace.yaml"
kubectl apply -f "${ROOT_DIR}/k8s/common/configmap.yaml"
kubectl apply -f "${ROOT_DIR}/k8s/common/rbac.yaml"

info "Applying infrastructure (Postgres, Kafka)..."
kubectl apply -f "${ROOT_DIR}/k8s/common/postgres.yaml"
kubectl apply -f "${ROOT_DIR}/k8s/kafka/kafka.yaml"

info "Waiting for Kafka to be ready..."
kubectl rollout status statefulset/kafka -n "${K8S_NAMESPACE}" --timeout=120s

info "Deploying application services (tag=${IMAGE_TAG})..."
for svc in gateway billing notification; do
    sed \
        -e "s|<ACR_NAME>|${ACR_NAME}|g" \
        -e "s|:latest|:${IMAGE_TAG}|g" \
        "${ROOT_DIR}/k8s/${svc}/deployment.yaml" \
        | kubectl apply -f -
done

kubectl apply -f "${ROOT_DIR}/k8s/common/ingress.yaml"

# ── 6. Rollout status ─────────────────────────────────────────────────────────
info "Waiting for rollouts to complete..."
for deploy in api-gateway billing-service notification-service; do
    kubectl rollout status deployment/"${deploy}" -n "${K8S_NAMESPACE}" --timeout=180s
    ok "${deploy} rollout complete"
done

# ── 7. Summary ────────────────────────────────────────────────────────────────
echo ""
echo -e "${GREEN}=== Deployment complete ===${NC}"
kubectl get pods -n "${K8S_NAMESPACE}"
echo ""
INGRESS_IP=$(kubectl get ingress ai-platform-ingress -n "${K8S_NAMESPACE}" \
    -o jsonpath='{.status.loadBalancer.ingress[0].ip}' 2>/dev/null || echo "pending")
echo "  Ingress IP : ${INGRESS_IP}"
echo "  Image tag  : ${IMAGE_TAG}"
