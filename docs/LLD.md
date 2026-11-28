# ShipSafe — Low-Level Design (Phase 1)

All diagrams are Mermaid, so GitHub draws them.

## Use cases

```mermaid
flowchart LR
    owner["Owner / Admin"]
    dev["Developer"]
    viewer["Viewer - PM, QA"]
    sdk["Customer app - SDK"]
    aitool["AI coding tool - MCP"]
    sched["Scheduler - every 30 s"]
    mail["Email service"]
    llm["LLM API"]
    subgraph SYS["ShipSafe - Phase 1"]
        uc1(["Log in with email OTP"])
        uc2(["Manage org, members, API keys"])
        uc3(["Create and edit flags"])
        uc4(["Set targeting rules and rollout"])
        uc12(["Write a rule in plain English"])
        uc5(["Use kill switch"])
        uc6(["Create experiment"])
        uc7(["View results and audit log"])
        uc13(["Read AI explanation and incident report"])
        uc8(["Get config and live updates"])
        uc9(["Send exposure and goal events"])
        uc14(["Manage flags from AI tools"])
        uc10(["Check guardrails, auto-rollback"])
        uc15(["AI investigates the incident"])
        uc11(["Send alert email"])
    end
    owner --- uc1
    owner --- uc2
    owner --- uc5
    owner --- uc7
    owner --- uc13
    dev --- uc1
    dev --- uc3
    dev --- uc4
    dev --- uc12
    dev --- uc5
    dev --- uc6
    viewer --- uc1
    viewer --- uc7
    viewer --- uc13
    sdk --- uc8
    sdk --- uc9
    aitool --- uc14
    sched --- uc10
    uc10 -. includes .-> uc11
    uc10 -. includes .-> uc15
    uc11 --- mail
    uc12 --- llm
    uc15 --- llm
```

## Data model (MySQL)

```mermaid
erDiagram
    ORGANIZATION ||--o{ MEMBERSHIP : has
    USER ||--o{ MEMBERSHIP : joins
    ORGANIZATION ||--o{ PROJECT : owns
    PROJECT ||--|{ ENVIRONMENT : has
    ENVIRONMENT ||--o{ API_KEY : issues
    PROJECT ||--o{ FLAG : contains
    FLAG ||--|{ VARIANT : has
    FLAG ||--o{ FLAG_CONFIG : "one per env"
    ENVIRONMENT ||--o{ FLAG_CONFIG : holds
    FLAG_CONFIG ||--o| GUARDRAIL : "protected by"
    FLAG ||--o{ EXPERIMENT : "tested by"
    ENVIRONMENT ||--o{ EXPERIMENT : "runs in"
    USER ||--o{ AUDIT_LOG : makes
    ORGANIZATION ||--o{ AUDIT_LOG : records
    ORGANIZATION ||--o{ OUTBOX_EVENT : queues

    ORGANIZATION {
        bigint id PK
        varchar name
        varchar slug UK
        datetime created_at
    }
    USER {
        bigint id PK
        varchar email UK
        varchar name
        datetime last_login_at
    }
    MEMBERSHIP {
        bigint id PK
        bigint org_id FK
        bigint user_id FK
        varchar role "OWNER ADMIN DEVELOPER VIEWER"
    }
    PROJECT {
        bigint id PK
        bigint org_id FK
        varchar project_key UK
        varchar name
    }
    ENVIRONMENT {
        bigint id PK
        bigint project_id FK
        varchar env_key "dev staging prod"
        boolean is_prod
    }
    API_KEY {
        bigint id PK
        bigint env_id FK
        varchar key_hash UK
        varchar key_type "SERVER CLIENT"
        datetime revoked_at
    }
    FLAG {
        bigint id PK
        bigint project_id FK
        varchar flag_key "unique per project"
        varchar flag_type "BOOLEAN STRING JSON"
        varchar default_variant
        varchar owner
        boolean archived
    }
    VARIANT {
        bigint id PK
        bigint flag_id FK
        varchar variant_key
        json value
    }
    FLAG_CONFIG {
        bigint id PK
        bigint flag_id FK
        bigint env_id FK
        boolean enabled
        json rules
        json allow_list
        varchar salt
        bigint version "optimistic lock"
        datetime updated_at
    }
    GUARDRAIL {
        bigint id PK
        bigint flag_config_id FK
        double max_error_ratio "vs control"
        int min_exposures
        int window_minutes
    }
    EXPERIMENT {
        bigint id PK
        bigint flag_id FK
        bigint env_id FK
        varchar goal_event
        json split
        varchar status "DRAFT RUNNING COMPLETED"
        datetime started_at
        datetime ended_at
    }
    AUDIT_LOG {
        bigint id PK
        bigint org_id FK
        bigint user_id FK
        varchar entity_type
        bigint entity_id
        varchar action
        json before_json
        json after_json
        datetime created_at
    }
    OUTBOX_EVENT {
        bigint id PK
        bigint org_id FK
        varchar topic
        json payload
        varchar status "NEW SENT"
        datetime created_at
    }
```

**Key constraints:** `MEMBERSHIP (org_id, user_id)` unique · `FLAG (project_id, flag_key)` unique ·
`FLAG_CONFIG (flag_id, env_id)` unique · `FLAG_CONFIG.version` = JPA `@Version` ·
`AUDIT_LOG (org_id, created_at)` index · `OUTBOX_EVENT (status, created_at)` index.

**MongoDB:** `raw_events` (unique `eventId`, TTL 30 days) · `minute_rollups` (TTL 1 day) · `hourly_rollups` · `incident_reports`.

**Redis keys:** `config:{envId}` · `otp:{email}` (5 min) · `idem:{key}` (24 h) · `rl:{apiKey}` · channel `flags:{envId}` · `shedlock:*`.

## Classes

### core-service + rule engine

```mermaid
classDiagram
    direction TB
    class FlagController {
        +create(CreateFlagRequest) FlagDto
        +updateConfig(flagKey, envKey, UpdateConfigRequest, ifMatch) FlagConfigDto
        +kill(flagKey, envKey) FlagConfigDto
    }
    class FlagService {
        +createFlag(CreateFlagRequest) FlagDto
        +updateConfig(flagKey, envKey, UpdateConfigRequest, version) FlagConfigDto
        +kill(flagKey, envKey, actor) FlagConfigDto
    }
    class FlagConfigRepository {
        <<interface>>
        +findByFlagAndEnv(flagId, envId) FlagConfig
    }
    class FlagConfig {
        -Long id
        -boolean enabled
        -List~Rule~ rules
        -Set~String~ allowList
        -String salt
        -Long version
        +turnOff()
        +replaceRules(List~Rule~)
    }
    class AuditService {
        +record(action, before, after)
    }
    class OutboxService {
        +enqueue(topic, payload)
    }
    class OutboxRelay {
        +relayPending()
    }
    class ChangePublisher {
        +publish(envId, FlagChange)
    }
    class GuardrailBreachListener {
        +onBreach(GuardrailBreachedEvent)
    }
    class NotificationService {
        +alertAdmins(projectId, Alert)
    }
    class ConnectorFactory {
        +get(Channel) NotificationConnector
    }
    class NotificationConnector {
        <<interface>>
        +send(Alert)
    }
    class EmailConnector {
        +send(Alert)
    }
    class FlagEvaluator {
        +evaluate(FlagConfig, EvalContext) EvalResult
    }
    class Bucketer {
        +bucket(flagKey, salt, userId) int
    }
    class Condition {
        <<interface>>
        +matches(EvalContext) boolean
    }
    class AttributeCondition {
        -String attribute
        -Operator op
        -Object value
    }
    class AllOf {
        -List~Condition~ children
    }
    class AnyOf {
        -List~Condition~ children
    }
    class RolloutStrategy {
        <<interface>>
        +pick(int bucket) String
    }
    class Percentage {
        -List~Allocation~ allocations
    }
    class Fixed {
        -String variant
    }

    FlagController --> FlagService
    FlagService --> FlagConfigRepository
    FlagService --> FlagEvaluator : validates rules
    FlagService --> AuditService
    FlagService --> OutboxService
    FlagService --> ChangePublisher
    FlagConfigRepository --> FlagConfig
    OutboxRelay --> OutboxService : reads pending rows
    GuardrailBreachListener --> FlagService : kill
    GuardrailBreachListener --> NotificationService
    NotificationService --> ConnectorFactory
    ConnectorFactory --> NotificationConnector
    NotificationConnector <|.. EmailConnector
    FlagEvaluator --> Bucketer
    FlagEvaluator --> Condition
    FlagEvaluator --> RolloutStrategy
    Condition <|.. AttributeCondition
    Condition <|.. AllOf
    Condition <|.. AnyOf
    AllOf o-- Condition
    AnyOf o-- Condition
    RolloutStrategy <|.. Percentage
    RolloutStrategy <|.. Fixed
```

### events-service + JS SDK

```mermaid
classDiagram
    direction TB
    class EventController {
        +ingest(EventBatch, idempotencyKey) Accepted
    }
    class EventIngestService {
        +accept(EventBatch, idempotencyKey)
    }
    class IdempotencyStore {
        +firstTime(key) boolean
    }
    class EventProducer {
        +send(List~Event~)
    }
    class EventConsumer {
        +onBatch(List~Event~)
    }
    class RollupService {
        +saveRaw(List~Event~)
        +incrementRollups(List~Event~)
    }
    class ExperimentResultService {
        +results(experimentId) ExperimentResult
    }
    class ZTest {
        +pValue(convA, totalA, convB, totalB) double
        +confidenceInterval(convA, totalA, convB, totalB) Interval
    }
    class GuardrailMonitor {
        +checkAll()
    }
    class SlidingWindow {
        +errorRate(flagKey, variant, minutes) double
    }
    class BreachPublisher {
        +publish(GuardrailBreachedEvent)
    }
    class ShipSafeClient {
        +init(SdkOptions) Promise
        +isOn(flagKey) boolean
        +getVariant(flagKey) string
        +track(eventName)
        +close()
    }
    class ConfigStore {
        -Map flags
        -number version
        +replace(Config)
        +get(flagKey) FlagConfig
    }
    class StreamListener {
        +connect(lastEventId)
        -reconnectWithBackoff()
    }
    class EventBatcher {
        -Event[] queue
        +add(Event)
        +flush()
    }
    class Evaluator {
        +evaluate(FlagConfig, User) Result
    }

    EventController --> EventIngestService
    EventIngestService --> IdempotencyStore
    EventIngestService --> EventProducer
    EventConsumer --> RollupService
    ExperimentResultService --> ZTest
    GuardrailMonitor --> SlidingWindow
    GuardrailMonitor --> BreachPublisher
    ShipSafeClient *-- ConfigStore
    ShipSafeClient *-- StreamListener
    ShipSafeClient *-- EventBatcher
    ShipSafeClient --> Evaluator
    StreamListener --> ConfigStore : replaces config
```

### AI layer

```mermaid
classDiagram
    direction TB
    class AiRuleService {
        +generate(prompt, projectId) RulePreview
    }
    class RuleValidator {
        +validate(Rule, projectId) List~String~
    }
    class ExplainerService {
        +explain(ExperimentResult) String
    }
    class IncidentAgent {
        -int maxSteps
        -Duration timeout
        +investigate(GuardrailBreachedEvent) IncidentReport
    }
    class AgentTools {
        +flagHistory(flagKey) List~Change~
        +errorRates(flagKey, minutes) RateTable
        +auditLog(flagKey, hours) List~AuditEntry~
        +recentChanges(projectId) List~Change~
    }
    class IncidentReport {
        -String cause
        -List~String~ evidence
        -String confidence
        -String nextStep
    }
    class ChatClient {
        <<Spring AI>>
        +prompt()
    }
    class PromptRepository {
        +load(name, version) String
    }
    class McpTools {
        +listFlags(projectKey) List~FlagDto~
        +toggleFlag(flagKey, envKey, on) FlagConfigDto
        +experimentResults(experimentId) ExperimentResult
    }
    class FlagService
    AiRuleService --> ChatClient
    AiRuleService --> RuleValidator
    AiRuleService --> PromptRepository
    ExplainerService --> ChatClient
    ExplainerService --> PromptRepository
    IncidentAgent --> ChatClient
    IncidentAgent --> AgentTools
    IncidentAgent --> IncidentReport : creates
    McpTools --> FlagService
```

## Sequences

### 1. Developer changes a flag → apps update live

```mermaid
sequenceDiagram
    autonumber
    actor Dev as Developer
    participant UI as Dashboard
    participant GW as API Gateway
    participant Core as core-service
    participant DB as MySQL
    participant R as Redis
    participant St as stream-service
    participant SDK as SDK in customer app
    Dev->>UI: Change rollout to 20 percent
    UI->>GW: PATCH /v1/flags/new-checkout/envs/prod, If-Match 42
    GW->>GW: Verify JWT, check rate limit
    GW->>Core: Forward with user id and trace id
    Core->>Core: Check role, validate rules
    Core->>DB: BEGIN, update config where version = 42
    alt someone else changed it first
        DB-->>Core: 0 rows updated
        Core-->>UI: 409 Conflict, please reload
    else version matches
        Core->>DB: Insert audit_log and outbox_event, COMMIT as version 43
        Core->>R: DEL config cache for prod
        Core->>R: PUBLISH flags:prod with version 43
        Core-->>UI: 200 OK, version 43
        R-->>St: Change message
        St-->>SDK: SSE event id 43 with new config
        SDK->>SDK: Swap config in memory
    end
```

### 2. App starts the SDK, checks a flag, sends events

```mermaid
sequenceDiagram
    autonumber
    participant App as Customer app
    participant SDK as ShipSafe SDK
    participant GW as API Gateway
    participant Core as core-service
    participant R as Redis
    participant St as stream-service
    participant Ev as events-service
    participant K as Kafka
    participant M as MongoDB
    App->>SDK: init with client key and user
    SDK->>GW: GET /v1/sdk/config, If-None-Match etag
    GW->>Core: Forward, API key checked
    Core->>R: GET config cache
    alt cache hit
        R-->>Core: Config JSON
    else cache miss
        Core->>Core: Load from MySQL, SET cache
    end
    Core-->>SDK: 200 with config, or 304 Not Modified
    SDK->>St: Open SSE stream with Last-Event-ID
    App->>SDK: isOn new-checkout
    SDK-->>App: true, decided in memory
    SDK->>SDK: Queue exposure event
    App->>SDK: track order_placed
    Note over SDK: Flush every 2 s or 100 events
    SDK->>GW: POST /v1/sdk/events, batch with Idempotency-Key
    GW->>Ev: Forward
    Ev->>R: SETNX idempotency key
    alt first time
        Ev->>K: Produce to sdk.events
        Ev-->>SDK: 202 Accepted
    else duplicate batch
        Ev-->>SDK: 202 Accepted, nothing stored
    end
    K-->>Ev: Consumer reads events
    Ev->>M: Bulk insert raw events, increment rollups
```

### 3. Guardrail rolls a flag back

```mermaid
sequenceDiagram
    autonumber
    participant Sch as Guardrail job in events-service
    participant M as MongoDB
    participant K as Kafka
    participant Core as core-service
    participant DB as MySQL
    participant R as Redis
    participant St as stream-service
    participant SDK as SDKs
    participant Mail as Email SMTP
    loop every 30 s, ShedLock lets one pod run it
        Sch->>M: Exposures and errors per variant, last 5 min
        Sch->>Sch: Enough traffic? Treatment error rate above limit vs control?
        opt breach found
            Sch->>K: Produce guardrail.breached
        end
    end
    K-->>Core: GuardrailBreachListener receives event
    Core->>DB: enabled = false, version + 1, audit by system
    Core->>R: DEL cache, PUBLISH change
    R-->>St: Change message
    St-->>SDK: SSE flag is off
    Core->>Mail: Alert email to project admins
```

### 4. AI incident agent investigates

```mermaid
sequenceDiagram
    autonumber
    participant K as Kafka
    participant Ag as IncidentAgent in core-service
    participant LLM as LLM API
    participant T as Agent tools
    participant M as MongoDB
    participant Mail as Email
    K-->>Ag: guardrail.breached for new-checkout
    loop until enough evidence, max 6 steps, 60 s
        Ag->>LLM: Evidence so far and list of tools
        LLM-->>Ag: Call a tool, for example errorRates
        Ag->>T: Run the tool on real data
        T-->>Ag: Tool result
    end
    Ag->>LLM: Write the report from this evidence only
    LLM-->>Ag: Report JSON
    Ag->>Ag: Check flag names exist and numbers match tool results
    Ag->>M: Save incident report
    Ag->>Mail: Email report to admins
```

## Data flow diagrams

### Level 0

```mermaid
flowchart LR
    U["Team users<br/>Owner, Admin, Developer, Viewer"]
    A["Customer apps<br/>with ShipSafe SDK"]
    T["AI coding tools<br/>via MCP"]
    E["Email service<br/>SMTP"]
    L["LLM API"]
    S(("0.0<br/>ShipSafe<br/>platform"))
    U -->|"login, flag changes, plain-English rules"| S
    S -->|"flags, results, AI reports, audit log"| U
    A -->|"config requests, events"| S
    S -->|"flag config, live updates"| A
    T -->|"MCP tool calls"| S
    S -->|"flag data"| T
    S -->|"prompts with real data"| L
    L -->|"generated text"| S
    S -->|"OTP, alert and report emails"| E
    E -->|"emails delivered"| U
```

### Level 1

```mermaid
flowchart LR
    U["Team users"]
    A["Customer apps - SDK"]
    T["AI coding tools - MCP"]
    E["Email service"]
    L["LLM API"]
    P1(("1.0<br/>Auth and<br/>organization"))
    P2(("2.0<br/>Manage<br/>flags"))
    P3(("3.0<br/>Deliver<br/>config"))
    P4(("4.0<br/>Ingest<br/>events"))
    P5(("5.0<br/>Compute<br/>results"))
    P6(("6.0<br/>Guardrail<br/>and alerts"))
    P7(("7.0<br/>AI<br/>assistant"))
    D1[("D1 Users and orgs - MySQL")]
    D2[("D2 Flags and configs - MySQL")]
    D3[("D3 Config cache, pub/sub - Redis")]
    D4[("D4 Audit log, outbox - MySQL")]
    D5[("D5 Events, rollups, reports - MongoDB")]
    D6[("D6 Event stream - Kafka")]
    U -->|"login, OTP, invites"| P1
    P1 -->|"JWT tokens"| U
    P1 <-->|"users, roles"| D1
    P1 -->|"OTP email"| E
    U -->|"flag and rule changes"| P2
    T -->|"MCP tool calls"| P2
    P2 -->|"flags, audit history"| U
    P2 <-->|"configs with version"| D2
    P2 -->|"audit and outbox rows"| D4
    P2 -->|"clear cache, publish change"| D3
    A -->|"config request, stream connect"| P3
    D3 -->|"cached config, change messages"| P3
    D2 -->|"config on cache miss"| P3
    P3 -->|"config, live updates"| A
    A -->|"event batches"| P4
    P4 -->|"validated events"| D6
    D6 -->|"event stream"| P5
    P5 -->|"raw events, rollups"| D5
    P5 -->|"experiment results"| U
    D5 -->|"error rates per variant"| P6
    P6 -->|"turn flag off"| P2
    P6 -->|"alert email"| E
    P6 -->|"breach event"| P7
    U -->|"plain-English rule"| P7
    P7 -->|"rule preview, explanations, reports"| U
    D4 -->|"audit history"| P7
    D5 -->|"metrics"| P7
    P7 <-->|"prompts, answers"| L
    P7 -->|"incident reports"| D5
    P7 -->|"report email"| E
```

### Level 2: inside 2.0 Manage flags

```mermaid
flowchart LR
    U["Team users"]
    P6(("6.0<br/>Guardrail"))
    P21(("2.1<br/>Check<br/>role"))
    P22(("2.2<br/>Validate<br/>change"))
    P23(("2.3<br/>Check<br/>version"))
    P24(("2.4<br/>Save in one<br/>transaction"))
    P25(("2.5<br/>Clear cache,<br/>publish"))
    P26(("2.6<br/>Relay<br/>outbox"))
    D1[("D1 Users and roles")]
    D2[("D2 Flags and configs")]
    D3[("D3 Redis cache, pub/sub")]
    D4[("D4 Audit log, outbox")]
    D6[("D6 Kafka flag.changed")]
    U -->|"change request with JWT"| P21
    D1 -->|"role in org"| P21
    P21 -->|"403 Forbidden"| U
    P21 -->|"allowed change"| P22
    P6 -->|"system kill request"| P22
    P22 -->|"400 with errors"| U
    P22 -->|"valid change"| P23
    D2 -->|"current version"| P23
    P23 -->|"409 Conflict"| U
    P23 -->|"version matches"| P24
    P24 -->|"new config, version + 1"| D2
    P24 -->|"audit row, outbox row"| D4
    P24 -->|"committed change"| P25
    P25 -->|"DEL cache, PUBLISH"| D3
    P25 -->|"200 OK, new version"| U
    D4 -->|"unsent outbox rows"| P26
    P26 -->|"flag.changed event"| D6
```

## Main APIs (all under /v1)
| Method + path | Caller | Note |
|---|---|---|
| `POST /auth/otp/send`, `POST /auth/otp/verify`, `POST /auth/refresh` | User | OTP 5 min, max 5 tries |
| `GET/POST /projects/{id}/flags` | Dashboard | Paginated, searchable |
| `PATCH /flags/{key}/envs/{env}` | Dashboard | `If-Match: <version>`, 409 if stale |
| `POST /flags/{key}/envs/{env}/kill` | Dashboard, guardrail, MCP | Instant off |
| `GET /sdk/config` | SDK | API key, ETag → 304 |
| `GET /sdk/stream` | SDK | SSE, `Last-Event-ID` catch-up |
| `POST /sdk/events` | SDK | Batched, `Idempotency-Key` |
| `POST /experiments`, `GET /experiments/{id}/results` | Dashboard | z-test, 95% CI |
| `POST /ai/rules/generate` | Dashboard | Returns a preview, never saves |
| `GET /audit`, `GET /incidents` | Dashboard | Filters by flag, user, date |
