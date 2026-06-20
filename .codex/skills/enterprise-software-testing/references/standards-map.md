# Standards Map

Use this file when the task needs industry-standard justification, quality gates, or a standards-aligned test strategy.

## Primary Standards And Guidance

| Source | Use In This Skill | Practical Translation |
| --- | --- | --- |
| ISO/IEC/IEEE 29119 software testing family | Test process, test documentation, and design technique framing | Build plans, designs, procedures, logs, incident reports, and completion reports around traceable test activities. |
| ISTQB Foundation Level syllabus | Shared testing vocabulary, test process, test levels, static/dynamic testing, techniques, defect lifecycle | Use common terms, risk-based prioritization, and black-box/white-box/experience-based techniques. |
| ISO/IEC 25010 quality model | Product quality attributes | Evaluate more than functionality: performance, security, reliability, usability, maintainability, portability, compatibility. |
| OWASP Web Security Testing Guide | Web and API security testing categories | Check authentication, authorization, session/token handling, input validation, business logic, error handling, logging, and data exposure. |
| NIST SP 800-218 Secure Software Development Framework | Secure development and verification practices | Include automated tests, code review, vulnerability review, dependency review, and remediation evidence in the quality story. |

## Standards-Informed Test Process

1. Test planning
   - Define objectives, scope, quality risks, resources, schedule, tools, test environment, data, entry criteria, exit criteria, and deliverables.
   - Connect scope to business impact and technical risk.

2. Test monitoring and control
   - Track planned vs executed cases, pass/fail/block counts, defect status, environment blockers, and residual risk.
   - Adjust depth based on risk and change impact.

3. Test analysis
   - Analyze requirements, user stories, APIs, data model, architecture, and code changes.
   - Identify test conditions and coverage obligations.

4. Test design
   - Select techniques: equivalence partitions, boundary values, decision tables, state transitions, use-case flows, pairwise combinations, exploratory charters.
   - Add white-box coverage for branches, exceptions, transactions, idempotency, cache behavior, and concurrency where source code is available.

5. Test implementation
   - Prepare cases, scripts, fixtures, data, mocks/stubs, environment config, and traceability.
   - Mark automation candidates and define evidence paths.

6. Test execution
   - Run cases, record exact command/environment, capture raw output, screenshots, logs, result files, and defects.
   - Re-run failed cases only after preserving first-failure evidence.

7. Test completion
   - Summarize coverage, defects, deviations, unresolved risk, lessons learned, and release recommendation.

## Test Levels

| Level | Purpose | Evidence |
| --- | --- | --- |
| Unit | Verify functions/classes in isolation | JUnit/Jest/Vitest/etc. output, coverage, focused assertions |
| Integration | Verify module, database, cache, queue, external-service contracts | API tests, Spring tests, service logs, DB assertions |
| System/E2E | Verify complete user workflows | Selenium/Playwright screenshots, result CSV/JSON, manual evidence |
| Acceptance | Confirm business requirements and role workflows | Scenario checklist, stakeholder signoff, traceability matrix |
| Performance | Verify latency, throughput, stability, scalability | JMeter `.jtl`, CSV summary, HTML dashboard, environment notes |
| Security | Identify exploitable weaknesses and control failures | Security test checklist, request/response evidence, dependency scan results |
| Regression | Verify unchanged behavior after changes | Selected automated suite and change-impact matrix |

## Quality Attribute Checklist

| Attribute | Example Checks |
| --- | --- |
| Functional suitability | Correct business rules, role workflows, validation, error handling |
| Performance efficiency | Response time, throughput, resource utilization, queue delay, cache behavior |
| Compatibility | Browser compatibility, API contract compatibility, service interaction compatibility |
| Usability | Navigation, form feedback, recoverability, accessibility basics |
| Reliability | Retry behavior, failure recovery, consistency after interruption |
| Security | AuthN/AuthZ, token/session security, injection, data exposure, audit logs |
| Maintainability | Testability, modularity, observability, configuration clarity |
| Portability | Environment setup, container/service configuration, deploy assumptions |

## Defect Severity

| Severity | Meaning |
| --- | --- |
| Blocker | Prevents core testing or release; no practical workaround |
| Critical | Core business/security/data-integrity failure with severe impact |
| Major | Important feature broken or high operational risk; workaround may exist |
| Minor | Limited impact or non-core behavior issue |
| Trivial | Cosmetic/documentation issue with little user impact |

## External References

- ISO/IEC/IEEE 29119 overview: https://www.iso.org/standard/45142.html
- ISTQB syllabi and glossary: https://www.istqb.org/certifications/certified-tester-foundation-level
- ISO/IEC 25010 product quality model overview: https://iso25000.com/index.php/en/iso-25000-standards/iso-25010
- OWASP Web Security Testing Guide: https://owasp.org/www-project-web-security-testing-guide/
- NIST SP 800-218 SSDF: https://csrc.nist.gov/pubs/sp/800/218/final
