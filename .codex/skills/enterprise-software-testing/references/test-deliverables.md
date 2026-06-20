# Test Deliverables

Use this file when producing formal Chinese testing documents, tables, matrices, or report sections.

## Test Plan Template

```markdown
# 软件测试计划

## 1. 测试目标
说明本轮测试验证的业务目标、质量目标和发布决策目标。

## 2. 测试范围
列出被测模块、接口、页面、业务流程、非功能范围和明确不测范围。

## 3. 测试依据
列出需求、设计文档、接口文档、代码、历史缺陷、行业规范和已有测试资产。

## 4. 测试策略
按单元测试、集成测试、系统测试、自动化测试、性能测试、安全测试、回归测试说明策略。

## 5. 测试环境
列出硬件、操作系统、中间件、数据库、Redis、Nacos、RabbitMQ、浏览器、JDK、Maven、Node、JMeter、Selenium 等。

## 6. 测试数据
说明账号、角色、企业、门店、员工、排班任务、日期范围、验证码、隔离与清理策略。

## 7. 进入准则与退出准则
说明版本可测条件、环境就绪条件、用例完成条件、缺陷关闭条件和残余风险接受条件。

## 8. 风险与应对
列出环境风险、数据风险、自动化稳定性风险、性能结果解释风险、安全风险。

## 9. 交付物
测试计划、测试用例、执行记录、缺陷记录、自动化报告、性能报告、安全测试记录、测试总结报告。
```

## Test Case Table

| 字段 | 内容要求 |
| --- | --- |
| 用例编号 | 模块缩写 + 类型 + 序号，例如 `SCH-FUNC-001` |
| 所属模块 | 登录、用户管理、排班任务、排班结果等 |
| 需求/风险点 | 对应需求、业务规则或风险 |
| 优先级 | P0/P1/P2/P3 |
| 测试类型 | 功能、接口、权限、异常、性能、安全、回归 |
| 前置条件 | 账号、数据、环境、服务状态 |
| 测试数据 | 输入账号、参数、日期、任务 ID 等 |
| 操作步骤 | 可执行、可复现、不要省略关键动作 |
| 预期结果 | 可判定的系统响应、数据变化、页面状态、日志或消息 |
| 实际结果 | 执行后填写 |
| 状态 | Pass/Fail/Blocked/Not Run |
| 证据 | 截图、日志、报告、CSV、JTL、缺陷 ID |

## Defect Report Template

```markdown
### 缺陷编号

- 标题：
- 严重级别：
- 优先级：
- 所属模块：
- 发现版本：
- 测试环境：
- 前置条件：
- 复现步骤：
- 预期结果：
- 实际结果：
- 影响范围：
- 附件/证据：
- 初步定位：
- 建议修复：
- 回归验证：
```

## Final Report Structure

1. 测试概述：目标、范围、周期、人员、版本。
2. 测试环境：软硬件、中间件、浏览器、测试工具。
3. 测试执行情况：用例总数、通过、失败、阻塞、未执行、通过率。
4. 功能测试结果：按模块总结覆盖、通过情况和关键问题。
5. 自动化测试结果：脚本范围、执行命令、报告路径、截图证据。
6. 性能测试结果：场景、并发、样本数、错误率、响应时间、吞吐量、瓶颈分析。
7. 安全测试结果：认证、授权、输入校验、敏感数据、日志与依赖风险。
8. 缺陷统计与分析：按严重级别、模块、状态、根因分类。
9. 覆盖率与追踪矩阵：需求/模块到测试用例与证据的对应关系。
10. 质量评价：满足项、不足项、残余风险。
11. 发布建议：通过、有条件通过、暂缓发布，并说明理由。

## Traceability Matrix

| 需求/风险编号 | 模块 | 测试点 | 用例编号 | 测试类型 | 状态 | 证据 |
| --- | --- | --- | --- | --- | --- | --- |
| REQ-001 | 登录 | 正确账号登录 | LOGIN-FUNC-001 | 功能/E2E | Pass | Selenium 截图/CSV |

## Language Style

- Use direct, evidence-based Chinese prose.
- Avoid empty phrases such as "充分验证了系统的稳定性" unless backed by execution data.
- When evidence comes from historical files, state the concrete date of that evidence.
- When a result is inferred from static inspection, state that it is an inspection conclusion, not an executed-test result.
