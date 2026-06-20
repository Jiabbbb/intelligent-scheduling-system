---
name: software-testing-big-lab
description: Use when writing, rewriting, or executing a software testing course big-lab report for this intelligent scheduling system, especially when the deliverable must fully show equivalence class design, decision tables, white-box branch analysis, test suites, integration call chains, performance threshold analysis, resource monitoring analysis, optimization reasoning, screenshots/evidence mapping, and natural Chinese academic report content that avoids empty AI-like wording and unnecessary tables.
---

# Software Testing Big Lab

## Purpose

This skill is for course-style "软件测试大实验" work where the report must show the full analysis process, not only final conclusions. Use it when Codex needs to turn project code, test assets, performance results, Selenium/JMeter/JIRA evidence, and test theory into a rigorous Chinese report, PPT text, or appendix.

For this repository, the primary system is the intelligent scheduling system under:

- `Dev/backend/smart-scheduling-system-server`
- `Dev/frontend/smart-scheduling-system-front`
- `Dev/performance/jmeter`
- `Dev/performance/selenium`
- root-level Chinese reports, templates, docx, pdf, md, pptx

## Non-Negotiables

1. Do not write only "测试通过/存在问题". Show the middle analysis steps.
2. Every test method used in the report must be tied to a real project scene, real code, or real test asset.
3. Every conclusion must be backed by one of:
   - code location
   - test case table
   - execution result
   - screenshot/log/csv/jtl/html dashboard
   - defect/evidence record
4. If the report uses testing theory terms, make them concrete for this project. Never leave them as textbook slogans.
5. When the user asks to revise a report, prefer editing the original report artifact rather than producing detached notes, unless the user asks for a new draft.

## Chinese Writing Style Requirements

Write the report like a student who actually read the code, ran the tools, and organized the evidence, not like a generated template.

### Language Tone

- Use plain, natural, professional Chinese. Prefer concrete sentences such as "登录接口先写入验证码到 Redis，再提交账号和密码请求 token" over abstract slogans such as "本模块实现了较好的协同验证能力".
- Avoid empty evaluative phrases unless they are backed by concrete evidence. Do not repeatedly write "较好地验证了", "有效保障了", "形成闭环", "具有一定参考意义", "从多个维度", or similar filler.
- Avoid excessive quotation marks around ordinary terms. Do not write large amounts of text like "等价类"、"边界值"、"错误推测法"、"测试闭环" just to make the prose look formal. Use quotation marks only when naming a UI label, exact status value, method name, file name, table title, or quoted result.
- Avoid AI-like paragraph openings that repeat the same pattern, such as "首先...其次...最后..." in every section, or "为了验证系统的稳定性和可靠性..." without project-specific detail.
- Prefer short paragraphs that explain what was tested, why this test method fits, what evidence was produced, and what the result means. The reader should be able to follow the reasoning without decoding a pile of labels.

### Table Discipline

Use tables only when the content is genuinely tabular. A table is appropriate when rows share the same fields and comparison is useful. If a paragraph can explain the point more clearly, use prose instead.

Tables are required or usually useful for:

- equivalence class and boundary value design
- decision tables
- white-box branch/condition/path coverage
- final test case summaries
- integration call chains
- test suite composition
- performance result data
- resource monitoring point summaries
- defect lists or evidence mapping

Do not create tables for:

- ordinary section introductions
- one-off explanations that have only two or three items
- "advantages/meaning/conclusion" paragraphs
- performance or JProfiler analysis that is better explained as a trend
- repeated small lists where each row becomes a long paragraph

When a table is used, introduce it with one or two sentences explaining why the table exists, then explain the key result after the table. Do not throw a table into the report and let it stand alone.

### Analysis Prose

- For performance and resource analysis, do not turn every observation into a table. Use prose to explain trends: where latency rises, where throughput stops increasing, which interface consumes more CPU or memory, and what code-level reason may explain it.
- For JMeter and JProfiler sections, use charts and screenshots as evidence, then discuss them naturally. Do not write process notes such as "本图用于证明..." or "此处补充..." in the final report.
- For unit and integration testing, tables can show formal design, but the surrounding paragraphs must explain how the test cases were derived from controller/service/dao logic.
- Each section should sound like a coherent report section, not a collection of pasted tables.

## Standard Test Report Quality Checklist

Before editing or finalizing the report, check it against these standard testing-report requirements. Add missing content in the right chapter instead of hiding it in an appendix.

### Scope And Basis

- State the tested system, tested version, tested modules, and excluded scope. Do not let the reader guess whether a result applies to backend services, frontend UI, database access, or the whole system.
- Tie every chapter to a test basis: requirement, business flow, controller/service/dao logic, interface definition, risk point, or existing test script.
- Keep module names consistent across the report. If the report divides the system into six modules, use the same six names in unit, integration, automation, performance, and security sections where applicable.

### Environment And Reproducibility

- Record the execution environment when results are discussed: operating system, browser or driver, JDK, Maven, Docker/MySQL/Redis, JMeter, JProfiler, service port, and important test data.
- For automated tests, provide the executable carrier: test class, suite name, script path, CI workflow, or command. A reader should be able to reproduce the result without searching the whole repository.
- If a result depends on seeded data, token, Redis value, database state, or running service order, explain it briefly near the relevant test section.

### Traceability

- Maintain a clear relation between requirement or risk point, test design method, test case, execution evidence, and conclusion.
- Do not introduce a method in the final case table if the design process never explained it. For example, if a case says "错误推测法" or "场景法", the preceding design text must explain why that method was used.
- Keep case IDs, table IDs, figure IDs, script names, and evidence paths consistent. If a case result references a screenshot or CSV, the path or figure caption must exist.

### Result Integrity

- Separate passed, failed, blocked, skipped, and not executed results. Do not collapse them into "测试通过".
- For failed cases, include the observed behavior, expected behavior, likely cause, defect ID or issue record if available, and current handling status.
- For performance and resource tests, distinguish valid business failures from invalid test setup failures. HTTP 404, 401, token failure, missing route, or wrong test data must not be analyzed as system performance bottlenecks.
- Do not overstate conclusions. If the evidence only covers five key interfaces, write that it covers those five test points, not the whole system under all possible load.

### Evidence And Figures

- Every important conclusion should point to evidence: test report file, CSV, XML, screenshot, CI artifact, JProfiler snapshot, JMeter chart, JIRA record, or code path.
- Figures must be placed near the paragraph that explains them. Do not place a screenshot far away from its analysis.
- Figure and table captions should be final-report language, not process notes. Avoid wording like "这里补充", "用于证明", "修正后", "重新生成".
- Use screenshots and charts to support analysis, but explain what the reader should notice: rising latency, flat throughput, CPU hotspot, thread growth, memory trend, failed assertion, or permission denial.

### Chapter Conclusions

- End each major test section with a short conclusion that answers: what was verified, what evidence supports it, what problem remains, and what should be improved next.
- The final conclusion should summarize quality from multiple levels: unit correctness, integration collaboration, UI flow, performance capacity, resource behavior, and security risk. It should not repeat all table contents.
- Optimization suggestions must match measured evidence. Do not write generic advice such as "优化数据库和代码" unless the result shows DB wait, SQL issue, CPU hotspot, heap pressure, or thread blocking.

## When To Load References

Load `references/report-table-templates.md` when you need:

- equivalence class tables
- decision tables
- white-box branch/condition/path tables
- integration call-chain tables
- test suite tables
- performance threshold tables
- resource monitoring tables
- optimization recommendation tables
- Mermaid flowcharts for integration testing process

## Required Report Structure

Unless the user explicitly asks for a different structure, organize the big-lab report in this order:

1. 单元测试
2. 集成测试
3. 系统自动化测试
4. 性能测试
5. 资源测试
6. 安全测试

Do not mix these six sections into a vague "测试设计/测试执行" narrative. Each section must have its own:

- test objective
- method/design process
- execution carrier
- evidence
- conclusion

## Required Workflow

### 1. Build the experiment context

Before writing conclusions, read enough project material to answer:

- what business modules exist
- what test levels already exist
- what code paths are actually under test
- what performance/resource artifacts already exist
- what report/template wording constraints exist

At minimum inspect:

- current report/template
- test code directories
- JMeter/Selenium assets
- backend controllers/services involved in core flows
- existing result files such as `.csv`, `.jtl`, screenshots, logs

### 2. Build a test-method inventory first

Before expanding any chapter, produce a concise inventory:

- test level: unit / integration / system / performance / resource / automation / security
- method: equivalence class / decision table / branch coverage / interface test / contract-style test / stress test / resource monitoring
- project scene: login, user query, scheduling task, scheduling result, scheduling calculation, service call, etc.
- evidence source: exact code file, script, result file, screenshot path

If a method has no real evidence, say it is missing or supplement it honestly. Do not pretend it exists.

### 3. Black-box design must include analysis process

When writing black-box design, do not stop at a list of cases. You must show why the cases were derived.

#### 3.1 Equivalence Class

Use equivalence class analysis when inputs have format, range, role, state, or required/optional constraints.

Must include:

- test object and input fields
- validity rules
- valid equivalence classes
- invalid equivalence classes
- representative values
- derived test cases
- mapping from class to case ID

For this project, good candidates include:

- login username/password/verification code
- user query pagination and filter combinations
- scheduling task date range / duration / interval / publish status
- algorithm taskId/dateId parameters

Do not write "采用等价类法" without a real equivalence class table.

#### 3.2 Decision Table

Use decision tables when multiple conditions jointly determine outcomes.

Must include:

- condition set
- action/result set
- rule columns
- impossible or merged combinations explanation
- derived cases

Typical project candidates:

- login result under username/password/captcha correctness combinations
- scheduling task update logic under date change / duration change / data change combinations
- role/permission controlled menu and API access
- calculation execution under task existence / token store scope / result existence / algorithm group selection

Never leave decision tables as abstract textbook examples. Base them on actual business rules or controller/service logic.

### 4. White-box design must include coverage tables

When writing white-box testing, select real methods with enough branch value. Usually use:

- controller parameter validation and branching
- service methods with state transitions
- scheduling calculation orchestration methods
- permission or data filtering logic

Must include:

- chosen method/class and why it matters
- branch points or condition points
- intended coverage goal: statement / branch / condition / path
- test input that hits each branch
- actual expected output/result

Do not say "进行了白盒测试" unless you can show a real branch table.

At minimum, include one of:

- branch coverage table
- condition coverage table
- basis path table

If path explosion is large, state that you selected representative independent paths instead of exhaustive paths.

### 5. Write by the six required test sections

The report must be written by the six required sections below. Do not blur the boundaries.

#### 5.1 Unit Test

This section is for class-level or method-level verification.

Must explain:

- smallest tested unit
- what was mocked and why
- what logic/rule was verified
- what suite or class belongs to this layer

This section is the primary place to use:

- equivalence class design for parameter/input validation
- decision tables for multi-condition result judgment
- white-box branch/condition/path tables for real methods

For unit testing in this project, prefer real code such as:

- login validation/service logic
- utility validation methods
- controller methods with parameter checks
- scheduling rule / task update branching logic

If a unit-test chapter mentions white-box testing, it must include at least one real branch table.

#### 5.2 Integration Test

This section is for module-to-module, service-to-service, or component collaboration.

This section must explicitly show service-to-service or component-to-component collaboration.

For each important integration scene, state:

- caller service/module
- callee service/module
- call form: HTTP / Feign / MQ / Redis / DB / WebSocket
- endpoint or operation
- whether dependency is real, mocked, or replaced by test container/stub
- what interaction result is verified

For this project, integration testing should often mention:

- system service calling enterprise or scheduling related capability
- scheduling service calling other services or shared infrastructure
- Redis / DB / MQ / security context cooperation

Also add a test suite explanation:

- suite name
- included classes/scripts
- purpose
- execution order if relevant
- pass/fail/block summary

This section must include:

- at least one integration call-chain table
- at least one test suite table
- one integration testing process flowchart

#### 5.3 System Automation Test

This section is for end-to-end or business-flow automation, such as Selenium-based automated execution.

Do not describe system automation as only "录制脚本并回放". It must show business checkpoints and checkpoint types.

This section must include:

- automated business flow scope
- script/suite location
- data setup
- checkpoint design
- screenshot/log/result evidence

System automation checkpoint types must be richer than basic "点击/输入/截图". Prefer a combination such as:

- page entry checkpoint
- URL/navigation checkpoint
- login/session checkpoint
- element existence checkpoint
- element visibility/enabled-state checkpoint
- text content checkpoint
- table/list data rendering checkpoint
- form input and echo checkpoint
- dropdown/select state checkpoint
- button click result checkpoint
- dialog/alert checkpoint
- toast/message checkpoint
- permission/menu visibility checkpoint
- page transition checkpoint
- file upload/download checkpoint
- screenshot checkpoint
- final business assertion checkpoint

When the current project only has a subset implemented, state which checkpoint types are already present and which should be supplemented.

#### 5.4 Performance Test

This section must include workload design, parameterization, concurrency ladder, threshold analysis, and optimization reasoning.

Must write:

- business meaning of each performance test point
- parameterization design
- concurrency ladder and duration
- environment entrance
- result metrics
- threshold judgment process
- targeted optimization ideas or actual optimization

This is the main section for:

- finding critical load conditions
- explaining why a metric is considered the bottleneck signal
- connecting pressure results to code-level optimization directions

#### 5.5 Resource Test

This section is separate from performance testing. Do not merge them into one paragraph.

Must write:

- monitoring design process
- metric selection reason
- sampling window
- association with a pressure scenario
- concrete observed phenomenon
- which business test point occupies more resources
- targeted tuning implications

At least five monitoring points are required:

1. CPU
2. Heap/Memory
3. GC
4. Thread count / thread state
5. one external/platform resource such as DB connection / Redis / network / disk I/O / Tomcat-JVM process

#### 5.6 Security Test

This section must not be reduced to tool screenshots only.

Must write:

- security objective
- tested surface
- test method
- test steps or scan logic
- evidence
- risk conclusion
- remediation suggestion

For this project, usually consider:

- authentication
- authorization
- token/session handling
- input validation
- sensitive information exposure
- dependency or weak configuration findings

### 6. Unit, integration, and system sections must be connected

The report must show that the test levels are not isolated buzzwords.

Keep the narrative connected like this:

- unit test proves local logic correctness
- integration test proves collaboration correctness
- system automation proves business flow correctness
- performance test proves load behavior
- resource test explains why load behaves that way
- security test proves risk exposure is controlled or reveals problems

#### 6.1 Integration Testing Flowchart

Draw a process flowchart for the integration testing process. Use Mermaid unless the target document needs another format.

The flow should usually include:

1. select integration scenario
2. identify caller and callee
3. prepare environment/dependencies
4. decide mock vs real dependency boundary
5. execute request chain
6. verify interface result + database/cache side effect
7. collect logs/evidence
8. regress related suites

### 7. Performance testing must include threshold finding and optimization reasoning

Performance chapters must not stop at listing average response time.

#### 6.1 Workload design

State clearly:

- test point
- interface/business meaning
- parameterization design
- concurrency ladder
- duration
- success criteria
- environment entrance: gateway/service/port

#### 6.2 Threshold finding

You must explicitly find or estimate the critical condition. Increase load in steps and judge where the system begins to show one or more of:

- sharp latency increase
- error rate rise
- throughput flattening
- CPU saturation
- memory pressure / frequent GC
- thread or connection pool congestion

Report both:

- observed threshold
- judgment basis

#### 6.3 Analysis after measurement

After running tests, always answer:

- which test point saturates first
- which metric changes first
- what subsystem is the likely bottleneck
- whether the issue is gateway, controller/service, DB/SQL, Redis, JVM, thread pool, algorithm computation, or I/O

#### 6.4 Targeted optimization

Do not write generic advice only. Convert metrics into targeted actions, for example:

- high CPU in algorithm calculation: optimize algorithm loops, batch size, redundant object creation
- high DB wait: optimize SQL, indexes, pagination pattern, N+1 queries
- high Redis/remote call latency: reduce repeated calls, cache hot data, batch requests
- frequent Full GC or heap pressure: adjust object lifetime, collection size, JVM `-Xms/-Xmx`
- thread blocking: tune thread pool, async boundary, queue capacity, timeout strategy

If optimization was performed, include before/after comparison and specify exactly what changed.

### 8. Resource testing must include five concrete monitoring points

Resource testing cannot be a vague paragraph. At least five monitoring points must be named and analyzed.

Recommended five-point set:

1. CPU
2. Heap/Memory
3. GC
4. Thread count / thread state
5. one external or platform resource from DB connection / Redis / network / disk I/O / Tomcat/JVM process

For each point, write:

- monitored object
- metric name
- sampling window
- associated pressure scenario
- peak/average or observed range
- abnormal phenomenon or none
- business/test point related to the rise
- implication for optimization

Also summarize which of the five business test points consume more resources and why.

### 9. Automation and test suite sections must be explicit

When the report includes Selenium, JMeter, or other automated assets, describe them as test suites, not random scripts.

For each suite, write:

- suite name
- covered business flow
- test type
- input data / parameterization strategy
- checkpoints/assertions
- output evidence path

If the teacher asks for test points/checkpoints, state them by type, such as:

- page access checkpoint
- element existence checkpoint
- text/value checkpoint
- dialog/alert checkpoint
- navigation checkpoint
- screenshot checkpoint
- response or state assertion checkpoint

For system automation testing in this project, do not stop there. Expand checkpoint design to include richer business-level checkpoint types from section 5.3.

### 10. Report writing rule: always connect theory -> design -> execution -> evidence -> conclusion

For each major section, keep this chain visible:

1. why this method fits the scene
2. how the table/cases were designed
3. what code/script/case executed it
4. what evidence was produced
5. what conclusion or defect was derived

If one link is missing, the section is incomplete.

## Output Expectations

When using this skill to write or rewrite the report, prefer output that contains:

- real Chinese prose rather than template filler
- tables with project-specific content
- file paths / class names / script names
- honest statements about missing evidence
- flowcharts where process clarity matters

Do not be satisfied with "章节齐了". The standard is "分析过程齐了，证据链齐了，老师问到为什么这么测时能答出来".
