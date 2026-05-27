# Sequence Diagrams — Token Utilization Platform

## 1. User Registration & Login

```mermaid
sequenceDiagram
    actor User
    participant FE as React Frontend
    participant GW as API Gateway
    participant AS as Auth Service
    participant DB as MySQL
    participant RD as Redis

    User->>FE: Fill registration form
    FE->>GW: POST /api/auth/register
    GW->>AS: Forward request (no auth filter)
    AS->>AS: Validate input (email, password)
    AS->>DB: SELECT * FROM users WHERE email = ?
    DB-->>AS: No record found
    AS->>AS: BCrypt hash password
    AS->>DB: INSERT INTO users (...)
    DB-->>AS: User created (id=123)
    AS->>AS: Generate JWT access token (15min)
    AS->>AS: Generate refresh token (UUID)
    AS->>RD: SET refresh_token:{userId} → token (7d TTL)
    AS-->>GW: 201 Created {accessToken, refreshToken, user}
    GW-->>FE: Response
    FE->>FE: Store tokens in memory/httpOnly cookie
    FE-->>User: Redirect to Dashboard
```

---

## 2. Token Analysis Flow

```mermaid
sequenceDiagram
    actor User
    participant FE as React Frontend
    participant GW as API Gateway :8080
    participant TA as Token Analyzer :8082
    participant RD as Redis Cache
    participant DB as MySQL

    User->>FE: Enter prompt text, select models
    FE->>GW: POST /api/tokens/analyze
    Note over FE,GW: Bearer: {JWT}

    GW->>GW: Validate JWT, extract userId
    GW->>TA: Forward request + X-User-Id header

    TA->>TA: Hash prompt (SHA-256)
    TA->>RD: GET token:analysis:{hash}
    
    alt Cache Hit
        RD-->>TA: Cached analysis result
        TA-->>GW: 200 OK (from cache)
    else Cache Miss
        TA->>TA: Tokenize prompt (tiktoken/cl100k)
        TA->>TA: Count tokens per model
        TA->>TA: Detect duplicate instructions
        TA->>DB: INSERT INTO token_analyses (...)
        DB-->>TA: Saved (analysisId=456)
        TA->>RD: SET token:analysis:{hash} (TTL=1h)
        TA-->>GW: 200 OK {analysisId, tokenCount, perModel[]}
    end

    GW-->>FE: Analysis result
    FE-->>User: Display token counts per model
```

---

## 3. Prompt Refinement Flow

```mermaid
sequenceDiagram
    actor User
    participant FE as React Frontend
    participant GW as API Gateway
    participant PR as Prompt Refinement :8084
    participant TA as Token Analyzer :8082
    participant HS as History Service :8086
    participant DB as MySQL

    User->>FE: Click "Optimize Prompt"
    FE->>GW: POST /api/prompts/refine
    Note over FE,GW: {promptId, promptText, options}

    GW->>PR: Forward with userId

    PR->>PR: Parse prompt into instruction blocks
    PR->>PR: Jaccard similarity — detect duplicates
    PR->>PR: TF-IDF scoring — rank sentence importance
    PR->>PR: Remove low-score + duplicate sentences
    PR->>PR: Compress verbose context blocks
    PR->>PR: Calculate token savings estimate

    PR->>TA: POST /internal/tokens/count {refinedPrompt}
    TA-->>PR: {originalTokens: 850, refinedTokens: 420}

    PR->>HS: POST /internal/history/save
    Note over PR,HS: {original, refined, userId, promptId}
    HS->>DB: INSERT INTO prompt_versions (...)
    DB-->>HS: Saved (versionId=789)
    HS-->>PR: {versionId: 789}

    PR->>DB: INSERT INTO prompt_refinements (...)
    DB-->>PR: Saved

    PR-->>GW: 200 OK {
    Note over PR,GW: refinedPrompt,
    Note over PR,GW: suggestions[],
    Note over PR,GW: tokensSaved: 430,
    Note over PR,GW: savingsPercent: 50.6,
    Note over PR,GW: score: 87 }

    GW-->>FE: Refinement result
    FE-->>User: Show diff, savings, suggestions
```

---

## 4. Cost Estimation Flow

```mermaid
sequenceDiagram
    actor User
    participant FE as React Frontend
    participant GW as API Gateway
    participant CE as Cost Estimator :8083
    participant TA as Token Analyzer :8082
    participant RD as Redis
    participant DB as MySQL

    User->>FE: View cost estimate for prompt
    FE->>GW: POST /api/costs/estimate
    Note over FE,GW: {promptText, completionEstimate, models[]}

    GW->>CE: Forward request

    CE->>TA: GET /internal/tokens/count {promptText}
    TA-->>CE: {tokenCount: 650}

    loop For each requested model
        CE->>RD: GET cost:model:{modelId}
        alt Pricing cached
            RD-->>CE: {inputPricePer1M, outputPricePer1M}
        else
            CE->>DB: SELECT * FROM model_pricing WHERE model_id=?
            DB-->>CE: Pricing row
            CE->>RD: SET cost:model:{modelId} (TTL=24h)
        end
        CE->>CE: Calculate: (tokens/1M) * price
    end

    CE->>DB: INSERT INTO cost_estimations (...)
    DB-->>CE: Saved

    CE-->>GW: 200 OK {
    Note over CE,GW: estimates: [
    Note over CE,GW:   {model: "gpt-4o", inputCost: $0.00325, totalCost: $0.0098},
    Note over CE,GW:   {model: "claude-3-haiku", inputCost: $0.000163, ...},
    Note over CE,GW: ],
    Note over CE,GW: cheapestModel: "gemini-flash" }

    GW-->>FE: Cost comparison
    FE-->>User: Show cost matrix with cheapest recommendation
```

---

## 5. Analytics Dashboard Load

```mermaid
sequenceDiagram
    actor User
    participant FE as React Frontend
    participant GW as API Gateway
    participant AN as Analytics Service :8085
    participant RD as Redis
    participant DB as MySQL (Read Replica)

    User->>FE: Navigate to Dashboard
    FE->>GW: GET /api/analytics/dashboard?period=30d
    GW->>AN: Forward + X-User-Id

    AN->>RD: GET analytics:dashboard:{userId}:30d
    alt Cache HIT (< 5 min old)
        RD-->>AN: Cached dashboard data
    else Cache MISS
        AN->>DB: SELECT usage trends (date_group by day)
        AN->>DB: SELECT cost totals per model
        AN->>DB: SELECT top 10 most expensive prompts
        AN->>DB: SELECT token savings from refinements
        AN->>DB: SELECT model usage distribution
        DB-->>AN: All query results

        AN->>AN: Aggregate and format response
        AN->>RD: SET analytics:dashboard:{userId}:30d (TTL=5min)
    end

    AN-->>GW: 200 OK {
    Note over AN,GW: tokenUsage: [{date, count}...],
    Note over AN,GW: costTrend: [{date, cost}...],
    Note over AN,GW: modelDistribution: {gpt4: 45%, claude: 30%...},
    Note over AN,GW: totalSavings: 23450,
    Note over AN,GW: topPrompts: [...] }

    GW-->>FE: Dashboard payload
    FE->>FE: Render Recharts visualizations
    FE-->>User: Interactive dashboard
```

---

## 6. Team Invitation & Collaboration

```mermaid
sequenceDiagram
    actor Owner
    actor Invitee
    participant FE as React Frontend
    participant GW as API Gateway
    participant TS as Team Service :8087
    participant AS as Auth Service :8081
    participant DB as MySQL

    Owner->>FE: Invite member by email
    FE->>GW: POST /api/teams/{teamId}/invite
    Note over FE,GW: {email: "dev@example.com", role: "EDITOR"}

    GW->>TS: Forward + X-User-Id (owner)
    TS->>TS: Verify owner has OWNER role in team
    TS->>AS: GET /internal/users?email=dev@example.com
    AS->>DB: SELECT id FROM users WHERE email=?

    alt User exists
        DB-->>AS: userId=99
        AS-->>TS: {userId: 99}
        TS->>DB: INSERT INTO team_members (teamId, userId, role)
    else User not registered
        DB-->>AS: Not found
        AS-->>TS: null
        TS->>DB: INSERT INTO invitations (email, teamId, token, expiresAt)
        Note over TS,DB: Send email with invite link (future)
    end

    TS-->>GW: 200 OK {message: "Invitation sent"}
    GW-->>FE: Success
    FE-->>Owner: "Invitation sent successfully"

    Invitee->>FE: Accept invite via link
    FE->>GW: POST /api/teams/invite/accept {inviteToken}
    GW->>TS: Forward
    TS->>DB: SELECT * FROM invitations WHERE token=?
    TS->>TS: Validate not expired
    TS->>DB: INSERT INTO team_members (...)
    TS->>DB: DELETE FROM invitations WHERE token=?
    TS-->>GW: 200 OK
    GW-->>FE: Joined team
    FE-->>Invitee: Welcome to team workspace
```

---

## 7. Prompt History & Version Restore

```mermaid
sequenceDiagram
    actor User
    participant FE as React Frontend
    participant GW as API Gateway
    participant HS as History Service :8086
    participant PR as Prompt Refinement :8084
    participant DB as MySQL

    User->>FE: View prompt history
    FE->>GW: GET /api/history/prompts/{promptId}/versions
    GW->>HS: Forward
    HS->>DB: SELECT * FROM prompt_versions WHERE prompt_id=? ORDER BY created_at DESC
    DB-->>HS: Version list
    HS-->>GW: [{versionId, label, tokenCount, createdAt, createdBy}...]
    GW-->>FE: Version list
    FE-->>User: Show version timeline

    User->>FE: Click "Diff v2 vs v3"
    FE->>GW: GET /api/history/diff?v1=2&v2=3
    GW->>HS: Forward
    HS->>DB: SELECT content FROM prompt_versions WHERE id IN (2,3)
    DB-->>HS: Two version contents
    HS->>HS: Compute token-level diff (Myers algorithm)
    HS-->>GW: {added[], removed[], unchanged[], tokenDelta: -230}
    GW-->>FE: Diff result
    FE-->>User: Side-by-side diff view

    User->>FE: Click "Restore v2"
    FE->>GW: POST /api/history/prompts/{promptId}/restore
    Note over FE,GW: {versionId: 2}
    GW->>HS: Forward
    HS->>DB: SELECT content FROM prompt_versions WHERE id=2
    DB-->>HS: Version 2 content
    HS->>PR: POST /internal/prompts/{promptId}/update
    PR->>DB: UPDATE prompts SET content=? WHERE id=?
    PR-->>HS: Updated
    HS->>DB: INSERT INTO prompt_versions (new restore-point version)
    HS-->>GW: 200 OK {newVersionId: 7, message: "Restored from v2"}
    GW-->>FE: Success
    FE-->>User: Prompt restored, new version created
```
