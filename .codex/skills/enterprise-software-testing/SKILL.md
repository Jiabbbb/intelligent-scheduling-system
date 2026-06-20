---
name: enterprise-software-testing
description: Enterprise-grade software testing workflow for planning, designing, executing, automating, evidencing, and reporting tests according to software engineering and testing industry practices. Use when Codex needs to test this intelligent scheduling system or create test plans, test cases, traceability matrices, defect reports, Selenium/JMeter/API/security test evidence, quality gates, or final software testing reports aligned with ISO/IEC/IEEE 29119, ISTQB, ISO/IEC 25010, OWASP WSTG, and NIST SSDF.
---

# Enterprise Software Testing

## Operating Rules

Treat testing as a risk-based engineering activity, not a document-filling exercise. Start from requirements, architecture, code, data flow, deployment assumptions, and existing test assets, then decide which evidence is needed to support a release decision.

For this repository, recognize the main surfaces:

- Backend: `Dev/backend/smart-scheduling-system-server`, Java 8, Maven multi-module, Spring Boot/Spring Cloud style services.
- Web frontend: `Dev/frontend/smart-scheduling-system-front`.
- Mini-app frontend: `Dev/applet/sss-uniapp`.
- Existing automation: `Dev/performance/selenium`, `Dev/performance/jmeter`.
- Existing reports and course deliverables: root-level Chinese test-plan/report markdown, docx, pdf, and JIRA material.

Prefer existing test scripts, reports, and local conventions before introducing new tooling. Preserve user-created report artifacts and never overwrite final documents unless explicitly asked.

## Workflow

1. Build test context.
   - Inspect README, module layout, startup docs, package files, route/API hints, existing reports, Selenium scripts, JMeter plans, and recent result files.
   - Run `scripts/collect-test-inventory.ps1` from the repository root when a quick inventory is useful.
   - Identify roles, core business flows, integrations, data stores, asynchronous paths, and release risks.

2. Define scope and quality model.
   - Use ISO/IEC 25010-style attributes as the quality lens: functional suitability, performance efficiency, compatibility, usability, reliability, security, maintainability, and portability.
   - Classify scope by test level: unit, integration, system/E2E, acceptance, performance, security, regression.
   - For this system, always consider login/auth, role permissions, enterprise/store/user management, scheduling rule configuration, scheduling task creation, scheduling result views, notification/logging, cache/Redis, queues, WebSocket/asynchronous calculation, and data integrity.

3. Design tests with traceability.
   - Produce a requirements-to-test matrix when creating formal plans or reports.
   - Use equivalence partitioning, boundary values, decision tables, state transitions, pairwise combinations, and error guessing where they fit.
   - Include positive, negative, permission, validation, concurrency, idempotency, and data-isolation cases.
   - Specify preconditions, test data, steps, expected result, priority, automation status, and evidence path.

4. Execute and collect evidence.
   - Prefer command output, structured result files, screenshots, logs, CSV/JSON summaries, JMeter HTML dashboards, and defect records over unsupported prose.
   - For failures, preserve the failing request, input data, environment, screenshot/log excerpt, actual result, expected result, severity, priority, and reproducibility.
   - Distinguish product defects from environment issues, invalid test data, flaky automation, and known limitations.

5. Assess release quality.
   - Report pass/fail/block counts, unresolved defects by severity, coverage by module and quality attribute, residual risk, and recommendation.
   - Do not claim "all tests passed" unless execution evidence supports it.
   - For performance results, discuss error rate, throughput, average latency, P90/P95/P99, saturation signs, and bottleneck evidence.
   - For security results, use OWASP WSTG categories and NIST SSDF verification thinking; explain risk and remediation, not just scanner output.

## Reference Loading

Load only the reference needed for the current task:

- `references/standards-map.md`: Load when writing standards-aligned plans, quality gates, or explaining the industry basis.
- `references/intelligent-scheduling-playbook.md`: Load when testing this repository specifically.
- `references/test-deliverables.md`: Load when generating formal Chinese test documents, case tables, defect records, or final reports.

## Common Outputs

When asked for a formal test plan, produce:

- Test objectives, scope, exclusions, environment, entry/exit criteria, roles, schedule, risks, test levels, tools, deliverables, and quality gates.
- A coverage matrix tying business modules to test types and evidence.

When asked for test cases, produce:

- Case ID, module, requirement/risk, priority, type, preconditions, test data, steps, expected result, automation candidate, and evidence field.

When asked to run or evaluate tests, produce:

- Commands run, environment assumptions, raw evidence paths, summarized results, defects found, blocked items, and recommended next action.

When asked for a final report, produce:

- Executive summary, scope, environment, execution summary, coverage, defects, performance/security findings, quality assessment, residual risks, and release conclusion.

## Quality Gates

Use these default gates unless project context defines stricter ones:

- No unresolved blocker or critical defects for release scope.
- High-severity defects have owner, workaround, or accepted risk.
- Core smoke flow passes: login, dashboard access, role-protected menu access, user/role/store/position/rule pages, scheduling task query/create path, scheduling result view, logout.
- Regression covers changed modules and adjacent integration contracts.
- Performance test has acceptable error rate, explainable latency profile, and reproducible environment notes.
- Security review covers authentication, authorization, session/token handling, input validation, sensitive data exposure, audit logs, and dependency risks.

## Source Discipline

When citing external standards, cite the reference URL and paraphrase. Standards bodies often publish summaries rather than full standard text; avoid inventing clause numbers unless the local source explicitly contains them.
