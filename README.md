# AI-Powered Microservices Platform

> **Java 21 · Spring Boot 3 · Azure OpenAI · Apache Kafka · Docker · Kubernetes (AKS)**

A production-grade, cloud-native microservices platform integrating **Generative AI** (Azure OpenAI GPT-4) with an event-driven billing and notification backend. Deployable locally via Docker Compose or to **Azure Kubernetes Service (AKS)** via GitHub Actions CI/CD.

---

## Architecture

```
Client / UI
    │
    ▼  JWT (Spring Security)
┌─────────────────────────────────────────────────────────┐
│  AKS Namespace: ai-platform                             │
│                                                         │
│  ┌─────────────────┐      ┌──────────────────────────┐ │
│  │  API Gateway    │─────▶│  Azure OpenAI (GPT-4)    │ │
│  │  :8080  Java 21 │      │  Azure AI Search (RAG)   │ │
│  └────────┬────────┘      └──────────────────────────┘ │
│           │                                             │
│           ▼  REST                                       │
│  ┌─────────────────┐   Kafka    ┌──────────────────┐   │
│  │ Billing Service │──────────▶│Notification Svc  │   │
│  │  :8081  Java 21 │ billing.  │  :8082  Java 21  │   │
│  └────────┬────────┘  events   └──────────────────┘   │
│           │                                             │
│           ▼                                             │
│      PostgreSQL          Redis Cache                    │
└─────────────────────────────────────────────────────────┘
```

### Services

| Service | Port | Responsibility |
|---|---|---|
| **api-gateway** | 8080 | JWT auth, Azure OpenAI integration, routing |
| **billing-service** | 8081 | Invoice CRUD, Kafka event publishing, overdue scheduler |
| **notification-service** | 8082 | Kafka consumer, email notifications via SMTP |

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 (records, sealed interfaces, virtual threads) |
| Framework | Spring Boot 3.2, Spring Security, Spring AI |
| AI | Azure OpenAI (GPT-4), prompt engineering |
| Messaging | Apache Kafka (billing.events topic) |
| Database | PostgreSQL 16 + Flyway migrations |
| Auth | JWT (JJWT 0.12) — stateless, RS256 |
| Testing | JUnit 5, Mockito, Testcontainers, EmbeddedKafka |
| Containers | Docker (multi-stage builds), Docker Compose |
| Orchestration | Kubernetes / AKS, HPA, Ingress-NGINX, cert-manager |
| CI/CD | GitHub Actions → ACR → AKS |
| Observability | Spring Actuator, Prometheus, Azure Monitor |

---

## Prerequisites

| Tool | Minimum version |
|---|---|
| Java (Temurin) | 21 |
| Maven | 3.9 |
| Docker + Compose | 25 / 2.24 |
| Azure CLI | 2.59 (for AKS deploy) |
| kubectl | 1.29 (for AKS deploy) |

---

## Quick Start — Local

```bash
# 1. Clone
git clone https://github.com/pragathi-dholli/ai-microservices-platform.git
cd ai-microservices-platform

# 2. Bootstrap (copies .env, builds, starts all containers)
./scripts/local-setup.sh
```

The script will prompt you to fill in `.env` with your **Azure OpenAI** credentials on first run.

### Running services

| URL | Description |
|---|---|
| http://localhost:8080/swagger-ui.html | API Gateway — Swagger UI |
| http://localhost:8080/actuator/health | Gateway health probe |
| http://localhost:8081/actuator/health | Billing service health |
| http://localhost:8082/api/v1/notifications/info | Notification service info |
| http://localhost:8090 | Kafka UI |
| http://localhost:8025 | MailHog (local SMTP catcher) |

### Get a JWT token

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/login \
     -H 'Content-Type: application/json' \
     -d '{"username":"admin","password":"admin123"}' \
     | jq -r .token
```

### Create an invoice

```bash
TOKEN="<paste token here>"

curl -s -X POST http://localhost:8081/api/v1/invoices \
     -H "Content-Type: application/json" \
     -d '{
       "customerId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
       "amount": 149.99,
       "currency": "GBP",
       "dueDate": "2026-06-30",
       "description": "Platform subscription — June 2026"
     }' | jq .
```

### Ask AI to summarise text

```bash
curl -s -X POST http://localhost:8080/api/v1/ai/summarise \
     -H "Authorization: Bearer $TOKEN" \
     -H "Content-Type: text/plain" \
     -d "Spring Boot 3 introduced native compilation support via GraalVM, \
         improved observability with Micrometer, and virtual threads via \
         Project Loom in Java 21..." | jq .
```

---

## Running Tests

```bash
# All modules
mvn verify

# Single module
mvn verify -pl api-gateway
mvn verify -pl billing-service
mvn verify -pl notification-service

# Skip Testcontainers (no Docker required)
mvn verify -Dskip.testcontainers=true
```

> **Testcontainers** automatically pulls `postgres:16-alpine` and `confluentinc/cp-kafka:7.6.0` for integration tests. Docker must be running.

---

## Deploy to Azure AKS

### One-time setup

```bash
# 1. Create resource group and AKS cluster
az group create --name ai-platform-rg --location uksouth
az aks create \
    --resource-group ai-platform-rg \
    --name ai-platform-aks \
    --node-count 2 \
    --node-vm-size Standard_D2s_v3 \
    --generate-ssh-keys

# 2. Create Azure Container Registry
az acr create --name <yourregistry> --resource-group ai-platform-rg --sku Basic
az aks update --name ai-platform-aks --resource-group ai-platform-rg \
    --attach-acr <yourregistry>

# 3. Apply secrets (fill in real base64 values first)
kubectl apply -f k8s/common/secrets.yaml
```

### Manual deploy

```bash
export ACR_NAME=yourregistry
export AKS_RESOURCE_GROUP=ai-platform-rg
export AKS_CLUSTER=ai-platform-aks

./scripts/deploy-aks.sh
```

### Automated CI/CD (GitHub Actions)

Add these secrets to your GitHub repository (`Settings → Secrets`):

| Secret | Value |
|---|---|
| `AZURE_CREDENTIALS` | Output of `az ad sp create-for-rbac --sdk-auth` |
| `ACR_NAME` | Your ACR name (without `.azurecr.io`) |
| `AKS_CLUSTER_NAME` | `ai-platform-aks` |
| `AKS_RESOURCE_GROUP` | `ai-platform-rg` |
| `SONAR_TOKEN` | SonarQube token (optional) |

Every push to `main` triggers: **test → build → push to ACR → deploy to AKS**.

---

## Project Structure

```
ai-microservices-platform/
├── api-gateway/
│   ├── src/main/java/com/pragathi/gateway/
│   │   ├── config/          # SecurityConfig, OpenApiConfig, ActuatorConfig
│   │   ├── controller/      # AuthController, AiController
│   │   ├── dto/             # AuthRequest/Response, AiRequest/Response
│   │   ├── exception/       # GlobalExceptionHandler
│   │   ├── security/        # JwtTokenProvider, JwtAuthenticationFilter
│   │   └── service/         # AzureOpenAiService
│   └── src/test/            # AuthControllerTest, AiControllerTest, AzureOpenAiServiceTest
│
├── billing-service/
│   ├── src/main/java/com/pragathi/billing/
│   │   ├── config/          # KafkaConfig, SchedulerConfig, GlobalExceptionHandler
│   │   ├── controller/      # InvoiceController
│   │   ├── domain/          # Invoice (JPA entity)
│   │   ├── dto/             # CreateInvoiceRequest, InvoiceDto
│   │   ├── event/           # BillingEvent (sealed), BillingEventProducer
│   │   ├── exception/       # InvoiceNotFoundException
│   │   ├── repository/      # InvoiceRepository (JPA)
│   │   └── service/         # InvoiceService, OverdueInvoiceScheduler
│   ├── src/main/resources/
│   │   └── db/migration/    # V1__create_invoices_table.sql, V2__seed_data.sql
│   └── src/test/            # InvoiceServiceIntegrationTest, InvoiceControllerTest, BillingEventProducerTest
│
├── notification-service/
│   ├── src/main/java/com/pragathi/notification/
│   │   ├── config/          # KafkaConsumerConfig
│   │   ├── consumer/        # BillingEventConsumer
│   │   ├── controller/      # HealthController
│   │   ├── dto/             # NotificationRecord
│   │   └── service/         # EmailNotificationService
│   ├── src/main/resources/
│   │   └── templates/       # invoice-created.html, invoice-paid.html, invoice-overdue.html
│   └── src/test/            # BillingEventConsumerTest
│
├── k8s/
│   ├── common/              # namespace, configmap, secrets, rbac, postgres, ingress
│   ├── gateway/             # deployment + HPA
│   ├── billing/             # deployment + HPA
│   ├── notification/        # deployment
│   └── kafka/               # Kafka + Zookeeper StatefulSet
│
├── scripts/
│   ├── local-setup.sh       # One-command local bootstrap
│   └── deploy-aks.sh        # Build + push + deploy to AKS
│
├── .github/workflows/
│   └── ci-cd.yml            # Test → Build → Push to ACR → Deploy to AKS
├── docker-compose.yml
├── pom.xml                  # Multi-module Maven parent
└── .env.example
```

---

## API Reference

### Auth

| Method | Path | Body | Description |
|---|---|---|---|
| POST | `/api/v1/auth/login` | `{username, password}` | Returns JWT token |

### AI (requires Bearer token)

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/ai/generate` | Generate text via GPT-4 |
| POST | `/api/v1/ai/summarise` | Summarise plain text |
| GET | `/api/v1/ai/billing/{id}/explain` | AI explanation of an invoice |

### Invoices (billing-service, no auth for demo)

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/invoices` | Create invoice |
| GET | `/api/v1/invoices/{id}` | Get invoice by ID |
| GET | `/api/v1/invoices/customer/{id}` | Paginated customer invoices |
| PATCH | `/api/v1/invoices/{id}/pay` | Mark invoice as PAID |

---

## Kafka Events

| Topic | Event Type | Published by | Consumed by |
|---|---|---|---|
| `billing.events` | `InvoiceCreated` | billing-service | notification-service |
| `billing.events` | `InvoicePaid` | billing-service | notification-service |
| `billing.events` | `InvoiceOverdue` | billing-service (scheduler) | notification-service |

---

## Author

**Pragathi B. Dholli** — Senior Java Engineer / AI Cloud Focused  
[linkedin.com/in/PragathiDholli](https://linkedin.com/in/PragathiDholli) · [github.com/pragathi-dholli](https://github.com/pragathi-dholli)
