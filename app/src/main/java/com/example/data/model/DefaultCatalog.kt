package com.example.data.model

import java.security.MessageDigest

object DefaultCatalog {

    val defaultRoles: List<InterviewRole> = listOf(
        // Technical (14)
        InterviewRole(
            id = "python_dev",
            title = "Python Developer",
            category = RoleCategory.TECHNICAL.wire,
            description = "Core Python, async concurrency, APIs, data structures, and clean engineering.",
            iconKey = "code",
            questionCount = 12
        ),
        InterviewRole(
            id = "java_dev",
            title = "Java Developer",
            category = RoleCategory.TECHNICAL.wire,
            description = "JVM internals, Spring Boot, concurrency, streams, and OOP architecture.",
            iconKey = "terminal",
            questionCount = 12
        ),
        InterviewRole(
            id = "fullstack_dev",
            title = "Full Stack Developer",
            category = RoleCategory.TECHNICAL.wire,
            description = "End-to-end web architecture, REST/GraphQL, databases, caching, and UI delivery.",
            iconKey = "layers",
            questionCount = 12
        ),
        InterviewRole(
            id = "frontend_dev",
            title = "Frontend Developer",
            category = RoleCategory.TECHNICAL.wire,
            description = "Browser rendering, TypeScript, accessibility, state management, and Web Vitals.",
            iconKey = "web",
            questionCount = 12
        ),
        InterviewRole(
            id = "backend_dev",
            title = "Backend Developer",
            category = RoleCategory.TECHNICAL.wire,
            description = "Distributed systems, relational & NoSQL schemas, queues, security, and scaling.",
            iconKey = "dns",
            questionCount = 12
        ),
        InterviewRole(
            id = "react_dev",
            title = "React Developer",
            category = RoleCategory.TECHNICAL.wire,
            description = "Hooks, reconciliation, concurrent rendering, RSC, and performance tuning.",
            iconKey = "widgets",
            questionCount = 12
        ),
        InterviewRole(
            id = "data_analyst",
            title = "Data Analyst",
            category = RoleCategory.TECHNICAL.wire,
            description = "SQL analytics, KPI design, A/B experimentation, and executive storytelling.",
            iconKey = "analytics",
            questionCount = 12
        ),
        InterviewRole(
            id = "data_engineer",
            title = "Data Engineer",
            category = RoleCategory.TECHNICAL.wire,
            description = "ETL/ELT pipelines, Spark, streaming ingestion, partitioning, and data quality.",
            iconKey = "storage",
            questionCount = 12
        ),
        InterviewRole(
            id = "ai_engineer",
            title = "AI Engineer",
            category = RoleCategory.TECHNICAL.wire,
            description = "LLM orchestration, RAG pipelines, structured outputs, evals, and latency control.",
            iconKey = "psychology",
            questionCount = 12
        ),
        InterviewRole(
            id = "ml_engineer",
            title = "Machine Learning Engineer",
            category = RoleCategory.TECHNICAL.wire,
            description = "Feature engineering, model training, bias-variance, serving, and drift monitoring.",
            iconKey = "hub",
            questionCount = 12
        ),
        InterviewRole(
            id = "sql_dev",
            title = "SQL Developer",
            category = RoleCategory.TECHNICAL.wire,
            description = "Window functions, query plans, B-tree indexing, normalization, and transactions.",
            iconKey = "table_chart",
            questionCount = 12
        ),
        InterviewRole(
            id = "software_engineer",
            title = "Software Engineer",
            category = RoleCategory.TECHNICAL.wire,
            description = "Algorithms, system design, testing strategy, debugging, and SOLID design.",
            iconKey = "memory",
            questionCount = 12
        ),
        InterviewRole(
            id = "cloud_engineer",
            title = "Cloud Engineer",
            category = RoleCategory.TECHNICAL.wire,
            description = "IAM least privilege, VPC networking, serverless, multi-region HA, and FinOps.",
            iconKey = "cloud",
            questionCount = 12
        ),
        InterviewRole(
            id = "devops_engineer",
            title = "DevOps Engineer",
            category = RoleCategory.TECHNICAL.wire,
            description = "CI/CD pipelines, Docker/Kubernetes, Terraform IaC, observability, and SRE.",
            iconKey = "settings",
            questionCount = 12
        ),
        // Non-Technical (5)
        InterviewRole(
            id = "hr_interview",
            title = "HR Interview",
            category = RoleCategory.NON_TECHNICAL.wire,
            description = "Behavioral STAR stories, culture alignment, conflict resolution, and motivation.",
            iconKey = "groups",
            questionCount = 12
        ),
        InterviewRole(
            id = "business_analyst",
            title = "Business Analyst",
            category = RoleCategory.NON_TECHNICAL.wire,
            description = "Requirement elicitation, stakeholder mapping, process modeling, and ROI impact.",
            iconKey = "insights",
            questionCount = 12
        ),
        InterviewRole(
            id = "customer_support",
            title = "Customer Support",
            category = RoleCategory.NON_TECHNICAL.wire,
            description = "De-escalation, SLA triage, empathetic clarity, and root-cause handoff.",
            iconKey = "support_agent",
            questionCount = 12
        ),
        InterviewRole(
            id = "team_leader",
            title = "Team Leader",
            category = RoleCategory.NON_TECHNICAL.wire,
            description = "Sprint delegation, mentoring juniors, unblocking delivery, and peer feedback.",
            iconKey = "supervisor_account",
            questionCount = 12
        ),
        InterviewRole(
            id = "managerial_interview",
            title = "Managerial Interview",
            category = RoleCategory.NON_TECHNICAL.wire,
            description = "Roadmap trade-offs, cross-functional leadership, hiring, and incident ownership.",
            iconKey = "workspace_premium",
            questionCount = 12
        )
    )

    fun computeContentHash(roleId: String, difficulty: String, promptText: String): String {
        val normalized = "${roleId.trim().lowercase()}|${difficulty.trim().lowercase()}|${
            promptText.trim().lowercase().replace(Regex("\\s+"), " ")
        }"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray())
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }

    /**
     * Curated non-repeating starter bank guaranteeing 10 distinct questions for any role/difficulty
     * even when offline or when Gemini AI is unavailable.
     */
    fun getFallbackQuestions(
        role: InterviewRole,
        difficulty: DifficultyLevel,
        count: Int = 10,
        excludeIds: Set<String> = emptySet()
    ): List<SessionQuestion> {
        val roleSpecific = roleQuestions[role.id].orEmpty()
        val categoryPool = if (role.category == RoleCategory.NON_TECHNICAL.wire) {
            nonTechnicalCorePool
        } else {
            technicalCorePool
        }
        val combined = (roleSpecific + categoryPool)
            .distinctBy { it.promptText.lowercase() }
            .filterNot { it.id in excludeIds }

        val prioritized = combined.sortedBy { q ->
            when {
                q.roleId == role.id && q.difficulty == difficulty -> 0
                q.roleId == role.id -> 1
                q.difficulty == difficulty -> 2
                else -> 3
            }
        }
        return prioritized.take(count).mapIndexed { idx, q ->
            q.copy(
                id = if (q.roleId == role.id) q.id else "${role.id}_${difficulty.wire}_fb_${idx + 1}",
                roleId = role.id,
                difficulty = difficulty
            )
        }
    }

    private fun q(
        id: String,
        roleId: String,
        difficulty: DifficultyLevel,
        type: QuestionType,
        prompt: String,
        expected: String,
        concepts: List<String>
    ) = SessionQuestion(
        id = id,
        roleId = roleId,
        difficulty = difficulty,
        questionType = type,
        promptText = prompt,
        expectedAnswer = expected,
        keyConcepts = concepts,
        sourceLabel = "Starter Bank"
    )

    private val roleQuestions: Map<String, List<SessionQuestion>> = mapOf(
        "python_dev" to listOf(
            q("py_1", "python_dev", DifficultyLevel.BEGINNER, QuestionType.TECHNICAL,
                "What is the difference between a list, a tuple, and a set in Python, and when would you choose each?",
                "Lists are mutable ordered sequences, tuples are immutable ordered records (hashable if elements are hashable), and sets store unique unordered elements with O(1) average lookup.",
                listOf("mutability", "ordering", "hashable", "O(1) lookup", "uniqueness")),
            q("py_2", "python_dev", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "Explain Python's Global Interpreter Lock (GIL). How do you scale CPU-bound vs I/O-bound workloads in Python?",
                "The GIL allows one thread to execute CPython bytecode at a time. I/O-bound tasks scale with asyncio or threading, while CPU-bound tasks use multiprocessing, C extensions, or worker queues.",
                listOf("CPython", "bytecode", "asyncio", "multiprocessing", "I/O vs CPU")),
            q("py_3", "python_dev", DifficultyLevel.INTERMEDIATE, QuestionType.CODING,
                "How do generators and `yield` reduce memory usage when processing large files, and how do you handle cleanup inside a generator?",
                "Generators evaluate lazily one item at a time instead of materializing a full list in memory; `try/finally` or context managers (`with`) inside the generator guarantee cleanup on close or exhaustion.",
                listOf("lazy evaluation", "iterator protocol", "memory efficiency", "try/finally", "context manager")),
            q("py_4", "python_dev", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
                "Your FastAPI service shows rising p99 latency under concurrent traffic because a synchronous database call runs inside an `async def` endpoint. How do you diagnose and fix it?",
                "Blocking calls inside async endpoints stall the event loop. Profile with async loop lag metrics, switch to an async driver (`asyncpg`/async SQLAlchemy), or offload blocking work to a bounded threadpool (`run_in_executor`).",
                listOf("event loop blocking", "async driver", "threadpool", "p99 latency", "profiling"))
        ),
        "java_dev" to listOf(
            q("jv_1", "java_dev", DifficultyLevel.BEGINNER, QuestionType.TECHNICAL,
                "Explain the contract between `equals()` and `hashCode()` in Java and what breaks in a `HashMap` if you violate it.",
                "Equal objects must return identical hash codes. Violating this causes `HashMap` lookups and deduplication in `HashSet` to fail because buckets are selected using `hashCode()` before checking `equals()`.",
                listOf("hashCode contract", "bucket lookup", "HashMap", "collision", "consistency")),
            q("jv_2", "java_dev", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "Compare `CompletableFuture`, traditional platform threads, and Java Virtual Threads for high-concurrency microservices.",
                "Platform threads map 1:1 to OS threads and have high memory overhead; Virtual Threads (Project Loom) mount cheaply on carrier threads and yield on blocking I/O, while `CompletableFuture` composes non-blocking async pipelines.",
                listOf("virtual threads", "carrier threads", "CompletableFuture", "blocking I/O", "scalability")),
            q("jv_3", "java_dev", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
                "A Spring Boot microservice experiences periodic 2-second stop-the-world GC pauses in production. Walk through how you investigate and resolve it.",
                "Capture GC logs and heap dumps, inspect allocation rates and retained objects with JFR/VisualVM, eliminate unnecessary object churn or unbounded caches, and tune G1GC/ZGC heap sizing.",
                listOf("GC logs", "heap dump", "JFR", "G1GC/ZGC", "memory leak"))
        ),
        "fullstack_dev" to listOf(
            q("fs_1", "fullstack_dev", DifficultyLevel.INTERMEDIATE, QuestionType.SCENARIO,
                "Walk through how you design end-to-end authentication, authorization, and CSRF/XSS protection in a modern web application.",
                "Use HTTP-only Secure SameSite cookies or short-lived OAuth tokens, enforce server-side RBAC on every endpoint, sanitize/escape outputs with CSP headers against XSS, and validate CSRF tokens or origins.",
                listOf("HTTP-only cookies", "RBAC", "XSS/CSP", "CSRF", "server-side validation")),
            q("fs_2", "fullstack_dev", DifficultyLevel.ADVANCED, QuestionType.PROBLEM_SOLVING,
                "Users report stale data after updating their profile because of multi-layer caching (browser, CDN, Redis). How do you design cache invalidation cleanly?",
                "Separate immutable versioned static assets from dynamic user endpoints (`Cache-Control: no-store/private`), apply write-through or explicit Redis key eviction on mutation, and include optimistic UI updates with server reconciliation.",
                listOf("Cache-Control", "Redis invalidation", "write-through", "optimistic UI", "consistency"))
        ),
        "frontend_dev" to listOf(
            q("fe_1", "frontend_dev", DifficultyLevel.BEGINNER, QuestionType.TECHNICAL,
                "Explain the Critical Rendering Path in browsers and two concrete techniques to improve Largest Contentful Paint (LCP).",
                "The browser parses HTML/CSS into DOM/CSSOM, builds the render tree, computes layout, and paints. Improve LCP by preloading hero assets, inlining critical CSS, compressing images (WebP/AVIF), and reducing render-blocking scripts.",
                listOf("DOM/CSSOM", "render tree", "LCP", "preload", "render-blocking")),
            q("fe_2", "frontend_dev", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "How do you ensure keyboard navigation and screen-reader accessibility in custom dropdowns or modals?",
                "Manage focus trapping inside modals, restore focus on close, support Escape/Arrow keys, use semantic HTML first, and bind proper ARIA roles (`dialog`, `listbox`, `aria-expanded`, `aria-activedescendant`).",
                listOf("focus trap", "ARIA roles", "keyboard navigation", "semantic HTML", "screen reader"))
        ),
        "backend_dev" to listOf(
            q("be_1", "backend_dev", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "How do you prevent duplicate charges when a mobile client retries a payment POST request after a network timeout?",
                "Require an `Idempotency-Key` header per logical operation, store key + request fingerprint + outcome atomically in the database, and return the cached response on retries rather than re-executing side effects.",
                listOf("idempotency key", "atomic transaction", "retries", "deduplication", "state machine")),
            q("be_2", "backend_dev", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
                "Design a rate limiter for a public API serving 50,000 requests/sec across multiple stateless nodes.",
                "Use a token bucket or sliding window counter backed by Redis Lua scripts (atomic check-and-decrement) per tenant/IP, fail-open or local fallback if Redis degrades, and return `429` with `Retry-After` headers.",
                listOf("token bucket", "Redis Lua", "distributed state", "429 Retry-After", "graceful degradation"))
        ),
        "react_dev" to listOf(
            q("rc_1", "react_dev", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "Why do unstable object/function references cause unnecessary re-renders in React, and when should you NOT wrap everything in `useMemo`/`useCallback`?",
                "Referential inequality invalidates `React.memo` and dependency arrays. However, overusing memoization adds memory and comparison overhead; reserve it for expensive computations, context values, or memoized child subtrees.",
                listOf("referential equality", "React.memo", "reconciliation", "trade-offs", "profiler")),
            q("rc_2", "react_dev", DifficultyLevel.INTERMEDIATE, QuestionType.CODING,
                "How do you prevent race conditions when a search input fires overlapping `fetch` requests inside `useEffect`?",
                "Use an `AbortController` in the `useEffect` cleanup function to cancel stale in-flight requests, or track an ignore flag / use a query library with request deduplication.",
                listOf("AbortController", "cleanup function", "race condition", "stale response"))
        ),
        "data_analyst" to listOf(
            q("da_1", "data_analyst", DifficultyLevel.BEGINNER, QuestionType.TECHNICAL,
                "A product manager says daily active users dropped 12% yesterday. Walk through your structured investigation checklist.",
                "Verify data pipeline freshness and tracking instrumentation first, segment the drop by platform, geography, and acquisition cohort, check recent releases or external seasonality, and quantify revenue/funnel impact.",
                listOf("data quality check", "segmentation", "cohort analysis", "release correlation", "funnel impact")),
            q("da_2", "data_analyst", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "Explain p-value, statistical power, and novelty effect when evaluating an A/B test.",
                "P-value measures the probability of seeing an effect at least as extreme under the null hypothesis; power (1 - beta) is the ability to detect a true MDE; novelty effect causes temporary metric spikes until user behavior stabilizes.",
                listOf("p-value", "statistical power", "MDE", "novelty effect", "sample size"))
        ),
        "data_engineer" to listOf(
            q("de_1", "data_engineer", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "Compare batch vs streaming data pipelines and explain how you handle late-arriving events in a streaming system.",
                "Batch runs on bounded schedules for cost efficiency; streaming processes unbounded events with low latency. Handle late events using event-time watermarks, allowed lateness windows, and idempotent upserts.",
                listOf("event time", "watermarks", "allowed lateness", "idempotent sink", "trade-offs")),
            q("de_2", "data_engineer", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
                "Your Spark job suffers from severe data skew on a `JOIN` where one customer ID accounts for 40% of rows. How do you optimize it?",
                "Identify skewed keys via Spark UI task duration, apply broadcast hash join if the smaller side fits in memory, or use key salting (appending random suffixes and exploding the smaller table) / Spark AQE skew join.",
                listOf("data skew", "broadcast join", "salting", "AQE", "shuffle"))
        ),
        "ai_engineer" to listOf(
            q("ai_1", "ai_engineer", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "How do you design a Production RAG pipeline to minimize hallucinations and measure retrieval vs generation quality separately?",
                "Use semantic + lexical hybrid chunking with metadata filtering, rerank retrieved passages, ground prompts with strict citation instructions and refusal on missing context, and evaluate retrieval (Recall@K/MRR) separately from generation (faithfulness/groundedness).",
                listOf("hybrid search", "reranking", "citation grounding", "Recall@K", "faithfulness eval")),
            q("ai_2", "ai_engineer", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
                "Explain how you enforce reliable structured JSON outputs, failover, and latency budgets in a user-facing LLM feature.",
                "Use schema-constrained generation (`responseSchema`), stream chunks to lower TTFT, configure appropriate thinking budgets, split timeouts across primary and lightweight fallback models, and validate parsed fields defensively.",
                listOf("responseSchema", "streaming TTFT", "thinking budget", "model failover", "timeout budget"))
        ),
        "ml_engineer" to listOf(
            q("ml_1", "ml_engineer", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "Why is accuracy a misleading metric for fraud detection, and which metrics and calibration steps do you use instead?",
                "With heavy class imbalance, predicting all negative yields high accuracy. Use Precision-Recall AUC (PR-AUC), F-beta/cost-weighted thresholds, and probability calibration (Platt scaling/isotonic regression).",
                listOf("class imbalance", "PR-AUC", "threshold tuning", "calibration", "false negatives")),
            q("ml_2", "ml_engineer", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
                "A deployed churn prediction model's live precision dropped 15% over three months without code changes. How do you diagnose and mitigate it?",
                "Check for upstream feature pipeline breakage, covariate shift (PSI/KS test on feature distributions), and concept drift against delayed labels; retrain on recent windows with shadow deployment before promoting.",
                listOf("data drift", "concept drift", "PSI", "pipeline integrity", "shadow rollout"))
        ),
        "sql_dev" to listOf(
            q("sql_1", "sql_dev", DifficultyLevel.BEGINNER, QuestionType.TECHNICAL,
                "Explain the difference between `RANK()`, `DENSE_RANK()`, and `ROW_NUMBER()` with a practical example.",
                "`ROW_NUMBER()` assigns unique sequential integers; `RANK()` leaves gaps after ties (1, 1, 3); `DENSE_RANK()` assigns consecutive ranks without gaps after ties (1, 1, 2).",
                listOf("window functions", "ties handling", "OVER PARTITION BY", "gaps")),
            q("sql_2", "sql_dev", DifficultyLevel.INTERMEDIATE, QuestionType.CODING,
                "Given an orders table with `(user_id, order_date, amount)`, how do you find the top 2 highest-value orders per user without slow correlated subqueries?",
                "Use a CTE with `DENSE_RANK()` or `ROW_NUMBER() OVER (PARTITION BY user_id ORDER BY amount DESC, order_date DESC)` and filter `WHERE rn <= 2`, backed by a composite index on `(user_id, amount DESC)`.",
                listOf("CTE", "PARTITION BY", "composite index", "execution plan"))
        ),
        "software_engineer" to listOf(
            q("se_1", "software_engineer", DifficultyLevel.INTERMEDIATE, QuestionType.PROBLEM_SOLVING,
                "How do you design a URL shortener that handles 10x read traffic over writes with low-latency redirects?",
                "Use base62 encoding over a distributed ID/counter generator, store mappings in a read-optimized KV/relational store, cache hot keys in Redis/CDN with LRU eviction, and use 301 vs 302 thoughtfully for analytics.",
                listOf("base62", "read-heavy caching", "301 vs 302", "collision avoidance", "scaling")),
            q("se_2", "software_engineer", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "Describe a time you refactored brittle legacy code. How did you verify behavior didn't break?",
                "Establish characterization/integration tests around public contracts first, apply incremental strangler or extract-interface refactors in small PRs, and monitor error rates after deployment.",
                listOf("characterization tests", "incremental refactor", "SOLID", "regression safety"))
        ),
        "cloud_engineer" to listOf(
            q("cl_1", "cloud_engineer", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "Explain how you apply the principle of least privilege in cloud IAM and prevent accidental public data exposure.",
                "Use short-lived workload identities/roles over static keys, scope permissions to exact resource ARNs and actions, enforce organization-level public access blocks, and audit IAM policies continuously.",
                listOf("least privilege", "workload identity", "no static keys", "org policies", "audit")),
            q("cl_2", "cloud_engineer", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
                "Your company needs 99.99% availability across two regions while keeping database write consistency sane. Outline your architecture.",
                "Deploy active-active stateless compute behind global anycast load balancing, use active-passive primary DB with fast cross-region read replicas (or multi-region Consensus DB if budget permits), and automate failover drills.",
                listOf("RPO/RTO", "global load balancing", "replication lag", "failover drills", "cost trade-off"))
        ),
        "devops_engineer" to listOf(
            q("do_1", "devops_engineer", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
                "Compare Blue-Green, Canary, and Rolling deployments in Kubernetes. When do you choose Canary?",
                "Rolling updates replace pods gradually; Blue-Green runs two full environments for instant cutover; Canary routes a small percentage of live traffic first using error/latency SLO gates for automated rollback.",
                listOf("canary rollout", "SLO gates", "rollback", "blast radius", "resource overhead")),
            q("do_2", "devops_engineer", DifficultyLevel.INTERMEDIATE, QuestionType.SCENARIO,
                "A deployment passes all unit tests but crashes in Kubernetes with `CrashLoopBackOff`. Walk through your debugging steps.",
                "Inspect `kubectl describe pod` for exit codes/OOMKilled/probe failures, check `kubectl logs --previous`, verify ConfigMap/Secret mounts and resource limits, and validate readiness vs liveness probes.",
                listOf("kubectl describe", "previous logs", "OOMKilled", "liveness/readiness", "env secrets"))
        ),
        "hr_interview" to listOf(
            q("hr_1", "hr_interview", DifficultyLevel.BEGINNER, QuestionType.HR,
                "Tell me about yourself and what motivates you to pursue this role right now.",
                "Deliver a concise 60-90 second present-past-future narrative highlighting relevant projects, measurable outcomes, and genuine alignment with the company's mission.",
                listOf("present-past-future", "measurable impact", "role alignment", "conciseness")),
            q("hr_2", "hr_interview", DifficultyLevel.INTERMEDIATE, QuestionType.HR,
                "Describe a disagreement with a teammate or manager. How did you navigate it and what was the result?",
                "Use STAR: define the context neutrally, focus on shared goals, listen to the other perspective, use objective data or experiments to resolve the trade-off, and share the positive outcome.",
                listOf("STAR structure", "empathy", "data-driven resolution", "ownership", "outcome"))
        ),
        "business_analyst" to listOf(
            q("ba_1", "business_analyst", DifficultyLevel.INTERMEDIATE, QuestionType.SCENARIO,
                "Two senior stakeholders want conflicting features for the same quarterly release. How do you facilitate alignment?",
                "Map each request to measurable business KPIs and customer pain points, quantify effort vs ROI using a prioritization matrix (RICE/MoSCoW), surface trade-offs transparently, and document signed-off acceptance criteria.",
                listOf("KPI alignment", "RICE/MoSCoW", "trade-off matrix", "acceptance criteria", "stakeholder buy-in")),
            q("ba_2", "business_analyst", DifficultyLevel.BEGINNER, QuestionType.TECHNICAL,
                "How do you turn vague stakeholder requests into unambiguous functional requirements and user stories?",
                "Conduct discovery interviews, map current vs target process flows, write INVEST user stories with testable Given-When-Then acceptance criteria, and validate edge cases early.",
                listOf("process mapping", "INVEST stories", "Given-When-Then", "edge cases"))
        ),
        "customer_support" to listOf(
            q("cs_1", "customer_support", DifficultyLevel.BEGINNER, QuestionType.SCENARIO,
                "An angry enterprise customer threatens to cancel after a critical bug blocked their team for two hours. How do you respond?",
                "Acknowledge frustration empathetically without defensiveness, take immediate ownership, share clear status and workaround steps, escalate internally with reproduction details, and follow up proactively once resolved.",
                listOf("empathy", "ownership", "clear timeline", "escalation", "proactive follow-up")),
            q("cs_2", "customer_support", DifficultyLevel.INTERMEDIATE, QuestionType.PROBLEM_SOLVING,
                "You have 18 open tickets simultaneously. How do you prioritize without breaching high-severity SLAs?",
                "Triage by severity/business impact and SLA deadline first, group duplicate issues from the same incident, send brief holding updates on P2/P3 tickets, and log root-cause patterns for engineering.",
                listOf("SLA triage", "severity matrix", "batching duplicates", "expectation setting"))
        ),
        "team_leader" to listOf(
            q("tl_1", "team_leader", DifficultyLevel.INTERMEDIATE, QuestionType.SCENARIO,
                "A high-performing developer on your team is consistently missing code review commitments and burning out. How do you handle it?",
                "Hold a private 1:1 with empathy, listen for workload or clarity bottlenecks, rebalance sprint scope, clarify team review SLAs, and protect focus time.",
                listOf("1:1 coaching", "workload balance", "psychological safety", "clear expectations")),
            q("tl_2", "team_leader", DifficultyLevel.INTERMEDIATE, QuestionType.PROBLEM_SOLVING,
                "Mid-sprint, leadership requests an urgent unscheduled feature. How do you protect team velocity and quality?",
                "Assess true urgency and scope, present concrete trade-offs (what gets deferred or swapped out), keep sprint capacity realistic, and shield engineers from thrashing.",
                listOf("scope trade-offs", "capacity protection", "stakeholder negotiation", "quality bar"))
        ),
        "managerial_interview" to listOf(
            q("mg_1", "managerial_interview", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
                "Walk through how you handled a major production outage or missed milestone as a manager. What systemic changes did you put in place?",
                "Take accountability without blaming individuals, stabilize customer impact first, lead a blameless post-mortem identifying root systemic gaps (monitoring, release gates, ownership), and track action items to closure.",
                listOf("accountability", "blameless post-mortem", "systemic fixes", "follow-through")),
            q("mg_2", "managerial_interview", DifficultyLevel.INTERMEDIATE, QuestionType.SCENARIO,
                "How do you balance paying down technical debt against delivering new revenue-driving features?",
                "Tie tech debt directly to business outcomes (incident rate, deployment lead time, customer latency), allocate an explicit recurring capacity budget (e.g., 15-20%), and bundle refactoring with related feature work.",
                listOf("business framing", "capacity allocation", "delivery velocity", "ROI"))
        )
    )

    private val technicalCorePool: List<SessionQuestion> = listOf(
        q("tc_1", "core", DifficultyLevel.BEGINNER, QuestionType.TECHNICAL,
            "Explain the difference between HTTP GET, POST, PUT, and PATCH, and which ones should be idempotent.",
            "GET retrieves resources, POST creates or triggers non-idempotent actions, PUT replaces a full resource idempotently, and PATCH applies partial updates. GET, PUT, and DELETE are idempotent.",
            listOf("idempotency", "REST semantics", "PUT vs PATCH", "status codes")),
        q("tc_2", "core", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
            "What happens in the database and application when you add a composite index `(status, created_at)`? When would it NOT be used?",
            "It speeds up queries filtering by `status` and sorting/filtering by `created_at` using leftmost prefix matching, slows down writes slightly, and won't be used if the query filters only on `created_at` or wraps columns in non-sargable functions.",
            listOf("leftmost prefix", "write overhead", "sargable query", "cardinality")),
        q("tc_3", "core", DifficultyLevel.INTERMEDIATE, QuestionType.CODING,
            "How do you detect and prevent N+1 query problems in an API endpoint returning a list of parent items and their children?",
            "Detect via SQL query logging or APM traces; fix using eager JOINs, `WHERE parent_id IN (...)` batch loading, or DataLoader patterns.",
            listOf("N+1 detection", "eager loading", "batch query", "latency")),
        q("tc_4", "core", DifficultyLevel.INTERMEDIATE, QuestionType.PROBLEM_SOLVING,
            "Describe how you debug an intermittent bug that only occurs in production under load and never reproduces locally.",
            "Correlate structured logs with trace IDs, inspect thread/connection pool saturation, check race conditions or clock skew, reproduce with load tests or feature-flagged shadow traffic, and add targeted metrics.",
            listOf("correlation ID", "concurrency/pools", "observability", "safe reproduction")),
        q("tc_5", "core", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
            "How do you design graceful degradation when a non-critical downstream microservice starts timing out?",
            "Set strict client timeouts, wrap calls in circuit breakers with fast-fail fallbacks (cached/default data), enforce bulkheads so threads aren't exhausted, and avoid blind retry storms.",
            listOf("timeouts", "circuit breaker", "bulkhead", "retry backoff", "fallback")),
        q("tc_6", "core", DifficultyLevel.BEGINNER, QuestionType.TECHNICAL,
            "Explain unit tests, integration tests, and end-to-end tests—how do you decide what to test at each layer?",
            "Unit tests verify isolated business logic fast; integration tests verify DB/API/serialization boundaries; E2E tests cover critical user journeys sparingly to keep CI fast and non-flaky.",
            listOf("test pyramid", "isolation", "boundary verification", "flakiness")),
        q("tc_7", "core", DifficultyLevel.INTERMEDIATE, QuestionType.TECHNICAL,
            "What is the difference between authentication and authorization, and why is client-side validation never enough?",
            "Authentication verifies who the user is (identity); authorization verifies what they are allowed to access (permissions). Client checks can be bypassed via direct API calls, so rules must be enforced server-side.",
            listOf("AuthN vs AuthZ", "server enforcement", "zero trust")),
        q("tc_8", "core", DifficultyLevel.ADVANCED, QuestionType.PROBLEM_SOLVING,
            "How do you zero-downtime migrate a high-traffic table when renaming or splitting a column?",
            "Use expand-and-contract: add the new column nullable, dual-write to both columns, backfill historical rows in batches, switch reads to the new column, stop writing the old column, then drop it.",
            listOf("expand-and-contract", "dual write", "batched backfill", "backward compatibility")),
        q("tc_9", "core", DifficultyLevel.INTERMEDIATE, QuestionType.HR,
            "Tell me about a challenging technical mistake you made. What did you learn and change afterward?",
            "Own the mistake clearly, explain the root cause without blaming others, describe immediate mitigation, and highlight the automated guardrail or checklist added afterward.",
            listOf("ownership", "root cause", "guardrail", "growth mindset")),
        q("tc_10", "core", DifficultyLevel.BEGINNER, QuestionType.CODING,
            "Explain time and space complexity (Big-O) for hash table lookup vs binary search on a sorted array.",
            "Hash tables offer O(1) average lookup with O(n) extra space and worst-case O(n) on collisions; binary search gives O(log n) lookup with O(1) extra space on sorted contiguous data.",
            listOf("O(1) vs O(log n)", "space trade-off", "sorted invariant"))
    )

    private val nonTechnicalCorePool: List<SessionQuestion> = listOf(
        q("nt_1", "core", DifficultyLevel.BEGINNER, QuestionType.HR,
            "Describe a situation where you had to learn a completely new skill or process under a tight deadline.",
            "Outline the context, how you broke down the learning plan, sought feedback early, delivered on schedule, and applied the skill afterward.",
            listOf("STAR format", "structured learning", "feedback loop", "outcome")),
        q("nt_2", "core", DifficultyLevel.INTERMEDIATE, QuestionType.SCENARIO,
            "Tell me about a time you received tough constructive criticism. How did you respond?",
            "Listen without defensiveness, ask clarifying questions for concrete examples, create an action plan, and demonstrate measurable improvement.",
            listOf("coachability", "active listening", "action plan", "self-awareness")),
        q("nt_3", "core", DifficultyLevel.INTERMEDIATE, QuestionType.PROBLEM_SOLVING,
            "How do you prioritize competing tasks when everything feels urgent?",
            "Evaluate impact vs urgency, confirm stakeholder deadlines explicitly, communicate realistic trade-offs early, and focus on high-leverage milestones.",
            listOf("impact vs urgency", "stakeholder alignment", "clear communication")),
        q("nt_4", "core", DifficultyLevel.INTERMEDIATE, QuestionType.HR,
            "Give an example of when you took initiative beyond your assigned responsibilities to improve a team outcome.",
            "Identify the gap you noticed, explain why it mattered, show collaborative execution without stepping on toes, and share quantifiable results.",
            listOf("proactive ownership", "collaboration", "quantifiable impact")),
        q("nt_5", "core", DifficultyLevel.ADVANCED, QuestionType.SCENARIO,
            "Describe a time you had to influence someone without direct authority over them.",
            "Understand their incentives and constraints, frame the proposal around shared metrics, present clear evidence, and start with a low-risk pilot.",
            listOf("empathy", "shared goals", "evidence-based persuasion", "pilot")),
        q("nt_6", "core", DifficultyLevel.BEGINNER, QuestionType.HR,
            "What kind of work environment and feedback style helps you do your best work?",
            "Be authentic and constructive—highlight clear goals, collaborative peers, regular actionable feedback, and ownership.",
            listOf("self-awareness", "collaboration", "adaptability")),
        q("nt_7", "core", DifficultyLevel.INTERMEDIATE, QuestionType.SCENARIO,
            "Tell me about a project or task that did not go as planned. How did you communicate the setback?",
            "Communicate early with transparency, bring potential recovery options rather than just problems, execute the mitigation, and share lessons learned.",
            listOf("early escalation", "solution mindset", "accountability")),
        q("nt_8", "core", DifficultyLevel.ADVANCED, QuestionType.PROBLEM_SOLVING,
            "How do you measure success in your role over the first 90 days?",
            "Break down into 30 days (listening, learning systems/people), 60 days (delivering quick wins & feedback), and 90 days (driving measurable KPI outcomes autonomously).",
            listOf("30-60-90 plan", "listening first", "KPIs")),
        q("nt_9", "core", DifficultyLevel.INTERMEDIATE, QuestionType.HR,
            "How do you keep your skills current and avoid stagnation in a fast-moving industry?",
            "Combine deliberate hands-on practice, peer feedback, post-mortems, and structured reading/projects applied to real work.",
            listOf("continuous learning", "applied practice", "curiosity")),
        q("nt_10", "core", DifficultyLevel.BEGINNER, QuestionType.HR,
            "Why are you interested in this specific role, and what unique strength will you bring to the team?",
            "Connect past achievements directly to the role's core challenges and articulate a clear value proposition.",
            listOf("role fit", "value proposition", "evidence"))
    )
}
