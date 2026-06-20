# Intelligent Scheduling System Test Playbook

Use this file for this repository's concrete test planning, execution, and report writing.

## Repository Surfaces

| Surface | Path | Test Focus |
| --- | --- | --- |
| Backend server | `Dev/backend/smart-scheduling-system-server` | Service/API correctness, auth, permissions, persistence, cache, queues, distributed/idempotent behavior |
| Web admin frontend | `Dev/frontend/smart-scheduling-system-front` | Login, menus, CRUD pages, scheduling pages, form validation, role visibility |
| Mini-app | `Dev/applet/sss-uniapp` | Mobile flows, personal schedule, notifications, profile/preference editing |
| Selenium automation | `Dev/performance/selenium` | Functional E2E evidence for Web admin pages |
| JMeter performance | `Dev/performance/jmeter` | Login, user query, scheduling task, scheduling result, scheduling calculation load tests |
| Existing reports | repository root markdown/docx/pdf | Formal report continuity and evidence reuse |

## Core Business Flows

Prioritize these as smoke and regression flows:

1. Login with captcha/token/session setup.
2. Role-based menu and route access.
3. User, role, menu, enterprise, store, position, rule, festival, employee, and message management.
4. Scheduling task query and creation.
5. Scheduling calculation trigger and asynchronous completion.
6. Scheduling result view by month, week, position, and employee.
7. Notification viewing and operation/login log review.
8. Logout and unauthorized access behavior.

## Backend Test Ideas

- Validate controllers and service methods with normal, boundary, invalid, missing, duplicate, and unauthorized inputs.
- Check tenant/enterprise/store/user data isolation.
- Check idempotent endpoints and duplicate submissions.
- Check Redis-backed captcha, token, cache, and rate-limit behavior.
- Check distributed lock or queue behavior around scheduling calculation.
- Check transaction rollback on partial failures.
- Check pagination, sorting, filtering, and empty result sets.
- Check date/time edge cases: month boundary, week boundary, holiday, overlapping shifts, invalid scheduling ranges.
- Check audit logs for sensitive operations.

## Frontend And E2E Test Ideas

- Keep stable selectors and avoid timing assumptions; prefer explicit waits for page state.
- Cover page accessibility, data table rendering, search/reset, dialog open/close, create/edit/delete confirmation, permission-hidden actions, and error messages.
- Preserve screenshots for failed and representative passed cases.
- Avoid submitting destructive changes unless test data is isolated or a rollback strategy exists.

## Performance Test Guidance

For JMeter results, report at least:

- Scenario, thread count, loop count, sample count, error count/rate, average latency, P95/P99 if available, throughput, environment.
- Whether errors are functional failures, authentication/captcha failures, data preparation issues, or load-related failures.
- Saturation signs: rising latency, timeout, queue delay, database/Redis bottleneck, CPU/memory pressure, connection exhaustion.

Existing useful files:

- `Dev/performance/jmeter/scripts/*.jmx`
- `Dev/performance/jmeter/results-20260602-real.csv`
- `Dev/performance/jmeter/results-20260602-real/`
- `Dev/performance/jmeter/run-one-jmeter-script.ps1`
- `Dev/performance/jmeter/run-all-interface-scripts.ps1`

## Security Test Guidance

Use OWASP-style categories:

- Authentication: weak password handling, captcha bypass assumptions, token expiry, logout invalidation.
- Authorization: horizontal/vertical privilege escalation across role, enterprise, store, and user boundaries.
- Session/token: leakage in logs/storage, replay, missing expiry checks.
- Input validation: SQL injection, XSS, path traversal, unsafe deserialization, malformed JSON.
- Business logic: bypassing scheduling constraints, duplicate task creation, unauthorized result view.
- Sensitive data: user information exposure in APIs, logs, screenshots, exported files.
- Error handling/logging: stack traces, excessive details, missing audit trails.
- Dependency risk: outdated Spring Boot/Spring Cloud/Fastjson/JWT components; verify with local dependency tooling when possible.

## Evidence Rules

- Every major claim in a report should point to evidence: command, result file, screenshot, log, CSV row, defect ID, or code reference.
- For generated reports, keep dates concrete and distinguish historical evidence from newly executed tests.
- When test execution is not possible, label the item as "not executed" or "blocked", and give the exact blocker.

## Suggested Commands

Run only when environment is available and the user asked to execute tests or evidence is needed:

```powershell
cd Dev\performance\selenium
.\run_selenium_tests.ps1 -Case smoke
```

```powershell
cd Dev\performance\jmeter
.\run-all-interface-scripts.ps1
```

For backend Maven tests, first inspect module configuration because the parent POM may set `skipTests`.
