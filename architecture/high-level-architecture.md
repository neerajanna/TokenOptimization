# High-Level Architecture — Token Utilization Platform

## 1. Architectural Style

The platform adopts a **Microservices Architecture** with a **Domain-Driven Design (DDD)** approach.
Each service owns its data, communicates through well-defined REST APIs, and is independently deployable.

---

## 2. System Context Diagram

```
                          ┌─────────────────────┐
                          │   External AI APIs   │
                          │  (OpenAI, Anthropic, │
                          │   Google Gemini, etc)│
                          └──────────┬──────────┘
                                     │ (Token pricing data)
 ┌──────────────┐   HTTPS    ┌───────▼────────────────────────────────┐
 │  Web Browser │◄──────────►│         Token Utilization Platform     │
 │  (React SPA) │            │                                        │
 └──────────────┘            │  ┌──────────────────────────────────┐  │
                             │  │          API Gateway             │  │
 ┌──────────────┐   REST/WS  │  │   (Auth, Routing, Rate Limit)   │  │
 │  Mobile/API  │◄──────────►│  └──────────────────────────────────┘  │
 │  Clients     │            │                                        │
 └──────────────┘            │  [Auth] [Analyzer] [Estimator]        │
                             │  [Refine] [Analytics] [History]        │
                             │  [Teams]                               │
                             └────────────────────────────────────────┘
```

---

## 3. Microservices Decomposition

### 3.1 API Gateway (`port 8080`)
**Responsibilities:**
- Single entry point for all client requests
- JWT token validation (pre-filter)
- Request routing to downstream services
- Rate limiting (Redis token bucket)
- Request/response logging
- Circuit breaker pattern (Resilience4j)
- CORS handling

**Routes:**
```
/api/auth/**        → auth-service:8081
/api/tokens/**      → token-analyzer-service:8082
/api/costs/**       → cost-estimator-service:8083
/api/prompts/**     → prompt-refinement-service:8084
/api/analytics/**   → analytics-service:8085
/api/history/**     → history-service:8086
/api/teams/**       → team-service:8087
```

---

### 3.2 Auth Service (`port 8081`)
**Domain:** Identity & Access Management

**Responsibilities:**
- User registration & login
- JWT access token issuance (15 min TTL)
- Refresh token management (7 day TTL, stored in Redis)
- Password hashing (BCrypt)
- Role-based access control (RBAC): `ROLE_ADMIN`, `ROLE_USER`, `ROLE_VIEWER`
- OAuth2 Social Login (Google, GitHub — optional)

**Data owned:** `users`, `roles`, `user_roles`, `refresh_tokens`

---

### 3.3 Token Analyzer Service (`port 8082`)
**Domain:** Token Analysis

**Responsibilities:**
- Tokenize input prompts using model-specific tokenizers
- Count prompt tokens, completion tokens, total tokens
- Detect duplicate instructions within a prompt
- Compare token count across multiple AI models simultaneously
- Cache tokenization results in Redis (TTL: 1 hour)
- Publish `TokenAnalysisCompleted` event

**Tokenizer Support:**
- GPT-4/3.5 → tiktoken (cl100k_base)
- Claude → Anthropic tokenizer approximation
- Gemini → SentencePiece approximation

**Data owned:** `token_analyses`, `tokenizer_models`

---

### 3.4 Cost Estimator Service (`port 8083`)
**Domain:** Cost Intelligence

**Responsibilities:**
- Maintain up-to-date pricing tables per model (input/output tokens per 1K)
- Estimate prompt cost for any supported model
- Batch cost estimation across models
- Monthly/daily cost projections
- Budget alerts (threshold-based)
- Cost comparison matrix generation

**Supported Models:**
```
GPT-4o          : $5.00/$15.00 per 1M tokens (in/out)
GPT-4o-mini     : $0.15/$0.60 per 1M tokens
Claude 3.5 Sonnet: $3.00/$15.00 per 1M tokens
Claude 3 Haiku  : $0.25/$1.25 per 1M tokens
Gemini 1.5 Pro  : $3.50/$10.50 per 1M tokens
Gemini Flash    : $0.35/$1.05 per 1M tokens
```

**Data owned:** `model_pricing`, `cost_estimations`, `budget_alerts`

---

### 3.5 Prompt Refinement Service (`port 8084`)
**Domain:** Prompt Optimization

**Responsibilities:**
- **Deduplication:** Identify and remove repeated instructions
- **Context Compression:** Summarize verbose system prompts
- **Redundancy Removal:** Strip filler phrases and redundant context
- **Token Saving Suggestions:** Highlight specific savings per change
- **Prompt Scoring:** Rate prompt efficiency (0–100 score)
- **Refinement History:** Track before/after for each optimization

**Algorithms:**
- Jaccard similarity for duplicate detection
- TF-IDF for context importance scoring
- Sentence transformer embeddings for semantic dedup

**Data owned:** `prompt_refinements`, `refinement_suggestions`

---

### 3.6 Analytics Service (`port 8085`)
**Domain:** Reporting & Insights

**Responsibilities:**
- Token usage trends (daily/weekly/monthly)
- Cost trends per user/team/model
- Most expensive prompts report
- Token savings achieved via refinement
- Model usage distribution charts
- Export reports (CSV, JSON)
- Real-time dashboard metrics (Redis pub/sub)

**Data owned:** `analytics_events`, `usage_summaries`, `report_snapshots`

---

### 3.7 History Service (`port 8086`)
**Domain:** Prompt Versioning

**Responsibilities:**
- Store every version of every prompt
- Diff between prompt versions (token-level diff)
- Restore previous versions
- Tag/label versions (e.g., "production", "v2-optimized")
- Audit trail with timestamps and user attribution

**Data owned:** `prompt_history`, `prompt_versions`, `version_tags`

---

### 3.8 Team Service (`port 8087`)
**Domain:** Collaboration

**Responsibilities:**
- Create/manage teams and workspaces
- Invite members via email
- Role management within teams (owner, editor, viewer)
- Shared prompt libraries per team
- Per-team usage quotas and budget limits
- Activity feed per team

**Data owned:** `teams`, `team_members`, `team_prompts`, `invitations`

---

## 4. Cross-Cutting Concerns

### 4.1 Security
```
┌─────────────┐    ┌────────────────┐    ┌──────────────────┐
│   Client    │───►│  API Gateway   │───►│ Downstream Svc   │
│             │    │  JWT Validate  │    │ Receives userId  │
│  Bearer     │    │  Extract Claims│    │ in X-User-Id     │
│  Token      │    │  Forward Headers│   │ header (trusted) │
└─────────────┘    └────────────────┘    └──────────────────┘
```

### 4.2 Caching Strategy (Redis)
| Cache Key Pattern | TTL | Purpose |
|---|---|---|
| `token:analysis:{hash}` | 1 hour | Tokenization results |
| `cost:model:{modelId}` | 24 hours | Model pricing |
| `user:session:{userId}` | 15 min | User session data |
| `analytics:dashboard:{userId}` | 5 min | Dashboard cache |
| `rate:limit:{userId}` | 1 min | Rate limit counter |

### 4.3 Error Handling
- All services return RFC 7807 Problem Details JSON
- Gateway handles circuit breaker fallbacks
- Global exception handlers per service

---

## 5. Component Communication

```
                    Synchronous (REST over HTTP)
                    ─────────────────────────────
Client ──────────► API Gateway ──────────► Services

                    Asynchronous (Redis Pub/Sub)
                    ─────────────────────────────
Token Analyzer ──[TokenAnalyzed event]──► Analytics Service
Cost Estimator ──[CostEstimated event]──► Analytics Service
Auth Service   ──[UserRegistered event]─► Team Service
```

---

## 6. Scalability Considerations

- Each microservice is stateless → horizontal scaling via Docker replicas
- Database connection pooling (HikariCP, pool size = 10 per service)
- Redis cluster for cache HA
- API Gateway rate limiting prevents abuse (100 req/min per user)
- Analytics service uses read replicas for heavy reporting queries
