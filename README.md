# Token Utilization Platform

A full-stack microservices platform for analyzing, optimizing, and managing AI prompt token consumption across multiple models and teams.

---

## Architecture Overview

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          TOKEN UTILIZATION PLATFORM                         │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│   ┌──────────────────────────────────────────────────────────────────────┐  │
│   │                     React Frontend (SPA)                            │  │
│   │  Dashboard │ Prompt Editor │ Analytics │ History │ Team Management  │  │
│   └──────────────────────────┬───────────────────────────────────────────┘  │
│                              │ HTTPS                                        │
│   ┌──────────────────────────▼───────────────────────────────────────────┐  │
│   │              API Gateway (Spring Cloud Gateway :8080)               │  │
│   │         Route │ Auth Filter │ Rate Limit │ Load Balance             │  │
│   └──┬──────────┬──────────┬──────────┬──────────┬──────────┬───────────┘  │
│      │          │          │          │          │          │               │
│   ┌──▼──┐  ┌───▼───┐  ┌───▼────┐ ┌───▼────┐ ┌──▼───┐ ┌───▼────┐          │
│   │Auth │  │Token  │  │ Cost   │ │Prompt  │ │Analyt│ │History │          │
│   │:8081│  │Analyz │  │Estimtr │ │Refine  │ │:8085 │ │:8086   │          │
│   │     │  │:8082  │  │:8083   │ │:8084   │ │      │ │        │          │
│   └──┬──┘  └───┬───┘  └───┬────┘ └───┬────┘ └──┬───┘ └───┬────┘          │
│      │         │          │          │          │          │               │
│   ┌──▼─────────▼──────────▼──────────▼──────────▼──────────▼────────────┐  │
│   │              Team Service (:8087)  │  Notification Service (:8088)  │  │
│   └───────────────────────────────────────────────────────────────────────┘  │
│                                                                             │
│   ┌─────────────────────────────────────────────────────────────────────┐   │
│   │                    Infrastructure Layer                             │   │
│   │    MySQL (Primary DB) │ Redis (Cache/Sessions) │ Message Bus        │   │
│   └─────────────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Microservices

| Service | Port | Responsibility |
|---|---|---|
| **API Gateway** | 8080 | Routing, auth filter, rate limiting |
| **Auth Service** | 8081 | JWT auth, user registration/login |
| **Token Analyzer** | 8082 | Tokenize prompts, count tokens, model comparison |
| **Cost Estimator** | 8083 | Per-model cost calculation, budget tracking |
| **Prompt Refinement** | 8084 | Dedup, compress, rewrite prompts |
| **Analytics Service** | 8085 | Usage trends, dashboards, reporting |
| **History Service** | 8086 | Prompt version history, diffs |
| **Team Service** | 8087 | Teams, roles, shared workspaces |

---

## Technology Stack

### Backend
- **Java 17** + **Spring Boot 3.x**
- **Spring Cloud Gateway** — API gateway
- **Spring Security + JWT** — Authentication
- **Spring Data JPA + Hibernate** — ORM
- **Spring Cache + Redis** — Distributed caching
- **Spring Validation** — Input validation
- **Lombok** — Boilerplate reduction
- **MapStruct** — DTO mapping

### Frontend
- **React 18** + **Vite**
- **Redux Toolkit** — State management
- **React Router v6** — Navigation
- **Recharts** — Analytics charts
- **Axios** — HTTP client
- **Tailwind CSS** — Styling

### Data
- **MySQL 8** — Primary relational database
- **Redis 7** — Cache, sessions, rate limiting

### DevOps
- **Docker + Docker Compose** — Containerization
- **Maven** — Build tool (multi-module)

---

## Quick Start

```bash
# Clone and start all services
docker-compose up --build

# Frontend dev server
cd frontend/token-ui && npm install && npm run dev

# Individual service
cd backend/auth-service && mvn spring-boot:run
```

---

## Project Structure

```
tokenproject/
├── README.md
├── docker-compose.yml
├── architecture/
│   ├── high-level-architecture.md
│   ├── sequence-diagrams.md
│   ├── api-flow.md
│   └── database-schema.sql
├── backend/
│   ├── api-gateway/
│   ├── auth-service/
│   ├── token-analyzer-service/
│   ├── cost-estimator-service/
│   ├── prompt-refinement-service/
│   ├── analytics-service/
│   ├── history-service/
│   └── team-service/
└── frontend/
    └── token-ui/
```
