#!/usr/bin/env bash
# =============================================================================
# local-setup.sh
# Bootstrap the AI-Powered Microservices Platform for local development.
# Usage:  ./scripts/local-setup.sh
# =============================================================================
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ROOT_DIR}/.env"

CYAN='\033[0;36m'; GREEN='\033[0;32m'; RED='\033[0;31m'; NC='\033[0m'

info()  { echo -e "${CYAN}[INFO]${NC}  $*"; }
ok()    { echo -e "${GREEN}[OK]${NC}    $*"; }
error() { echo -e "${RED}[ERROR]${NC} $*" >&2; exit 1; }

# ── 1. Prerequisites ──────────────────────────────────────────────────────────
info "Checking prerequisites..."
command -v docker      >/dev/null 2>&1 || error "Docker not found. Install from https://docs.docker.com/get-docker/"
command -v docker-compose >/dev/null 2>&1 || command -v docker compose >/dev/null 2>&1 || error "Docker Compose not found."
command -v java        >/dev/null 2>&1 || error "Java 21 not found. Install Temurin: https://adoptium.net/"
command -v mvn         >/dev/null 2>&1 || error "Maven not found. Install from https://maven.apache.org/"
ok "Prerequisites satisfied"

# ── 2. Environment file ───────────────────────────────────────────────────────
if [[ ! -f "${ENV_FILE}" ]]; then
    info "Creating .env from .env.example..."
    cp "${ROOT_DIR}/.env.example" "${ENV_FILE}"
    echo ""
    echo -e "${RED}ACTION REQUIRED:${NC} Edit .env and fill in your Azure OpenAI credentials:"
    echo "  AZURE_OPENAI_API_KEY=<your-key>"
    echo "  AZURE_OPENAI_ENDPOINT=https://<your-resource>.openai.azure.com"
    echo ""
    read -rp "Press ENTER once you have updated .env to continue..."
fi
ok ".env file ready"

# ── 3. Build all services ─────────────────────────────────────────────────────
info "Building all Maven modules (skipping tests for speed)..."
cd "${ROOT_DIR}"
mvn clean package -DskipTests -q
ok "Build complete"

# ── 4. Start infrastructure + services ────────────────────────────────────────
info "Starting all services with Docker Compose..."
docker compose --env-file "${ENV_FILE}" up -d --build

# ── 5. Health check ───────────────────────────────────────────────────────────
info "Waiting for services to be healthy (up to 90s)..."
SERVICES=("api-gateway:8080" "billing-service:8081" "notification-service:8082")
for svc_port in "${SERVICES[@]}"; do
    svc="${svc_port%%:*}"; port="${svc_port##*:}"
    for i in $(seq 1 18); do
        if curl -sf "http://localhost:${port}/actuator/health" >/dev/null 2>&1; then
            ok "${svc} is healthy (port ${port})"
            break
        fi
        if [[ $i -eq 18 ]]; then
            error "${svc} did not become healthy in 90s. Check: docker compose logs ${svc}"
        fi
        sleep 5
    done
done

# ── 6. Summary ────────────────────────────────────────────────────────────────
echo ""
echo -e "${GREEN}=== Platform is running ===${NC}"
echo ""
echo "  API Gateway  →  http://localhost:8080"
echo "  Swagger UI   →  http://localhost:8080/swagger-ui.html"
echo "  Billing svc  →  http://localhost:8081"
echo "  Notif. svc   →  http://localhost:8082"
echo "  Kafka UI     →  http://localhost:8090"
echo "  MailHog UI   →  http://localhost:8025"
echo ""
echo "  Get a JWT token:"
echo "    curl -s -X POST http://localhost:8080/api/v1/auth/login \\"
echo "         -H 'Content-Type: application/json' \\"
echo "         -d '{\"username\":\"admin\",\"password\":\"admin123\"}' | jq .token"
echo ""
echo "  Stop everything:  docker compose down"
