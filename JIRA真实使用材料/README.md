# JIRA 真实使用材料

本目录用于把第 7 章“测试总结和评价（JIRA）”落到真实 JIRA 项目中。当前已整理好可导入或可通过 REST API 创建的测试任务和缺陷记录。

## 0. 本次真实创建结果

已在 Jira Cloud 站点 `https://jiabbb.atlassian.net` 的 `ISS` 项目中创建真实记录。初次创建结果已导出到：

```text
jira_created_issues.csv
```

当前最新事项状态已导出到：

```text
jira_current_issues.csv
```

2026-06-02 已再次通过 Jira Cloud REST API 查询真实项目，确认 `ISS-4` 至 `ISS-14` 均存在于 Jira 中，且当前状态与报告第 7 章一致。重新导出当前状态时使用：

```powershell
$env:JIRA_SITE_URL = "https://jiabbb.atlassian.net"
$env:JIRA_EMAIL = "你的Jira登录邮箱"
$env:JIRA_API_TOKEN = "你的API Token"
$env:JIRA_PROJECT_KEY = "ISS"

.\export_jira_issues.ps1
```

说明：Jira Cloud 旧版 `/rest/api/3/search` 接口当前会返回 `410`，因此导出脚本使用新版 `/rest/api/3/search/jql` 接口查询项目事项。

当前真实 Jira 测试管理记录如下。项目模板自带的 `ISS-1`、`ISS-2`、`ISS-3` 为示例事项，不计入测试统计。

| Jira 编号 | 类型 | 状态 | 开始日期 | 截止日期 | 内容 |
| --- | --- | --- | --- | --- | --- |
| ISS-4 | 任务 | 已完成 | 2026-06-01 | 2026-06-01 | 完成智能排班系统测试环境搭建 |
| ISS-5 | 任务 | 已完成 | 2026-06-01 | 2026-06-02 | 执行 JUnit 单元测试和 Mock 高级单元测试 |
| ISS-6 | 任务 | 已完成 | 2026-06-02 | 2026-06-03 | 执行后端集成测试和 CI 式回归验证 |
| ISS-7 | 任务 | 已完成 | 2026-06-03 | 2026-06-04 | 执行系统功能测试 |
| ISS-8 | 任务 | 已完成 | 2026-06-04 | 2026-06-05 | 执行 Selenium Web 自动化功能回放 |
| ISS-9 | 任务 | 已完成 | 2026-06-05 | 2026-06-06 | 执行 JMeter 性能测试 |
| ISS-10 | 任务 | 已完成 | 2026-06-06 | 2026-06-06 | 执行 JProfiler 资源使用分析 |
| ISS-11 | 任务/缺陷 | 已完成 | 2026-06-04 | 2026-06-06 | `listDateIdByPositionIdList` 方法在部分情况下返回 `null` |
| ISS-12 | 任务 | 已完成 | 2026-06-07 | 2026-06-07 | 完成缺陷回归和测试总结 |
| ISS-13 | 任务/缺陷 | 待办 | 2026-06-05 | 2026-06-07 | 门店管理员可直接访问菜单管理页面 |
| ISS-14 | 任务/缺陷 | 待办 | 2026-06-02 | 2026-06-07 | 月午餐人数统计接口未返回 `totalLunchNumList` |

说明：该 Jira 项目模板没有独立 `Bug` 类型，因此缺陷使用“任务”类型创建，并通过 `bug`、`regression-closed`、`permission`、`unit-test`、`selenium` 等标签标识为缺陷记录。

由于 API Token 已经用于导入，建议导入完成后到 Atlassian 账号安全页面吊销该 Token，避免后续泄露风险。

## 1. 需要先准备的 JIRA 信息

建议使用 Jira Cloud 免费版即可。先在浏览器中完成以下操作：

1. 登录 Atlassian/Jira Cloud。
2. 创建项目，项目名称建议为“智能排班系统测试项目”。
3. 项目 Key 建议设置为 `ISS` 或 `ISSTEST`。
4. 项目类型可选择 Scrum、Kanban 或 Bug tracking，课程报告中用看板截图即可。
5. 确认项目中至少有 `Task` 和 `Bug` 两种 Issue Type。

需要截图留证的位置：

| 图号 | 截图内容 |
| --- | --- |
| 图 7-1 | JIRA 项目概览 |
| 图 7-2 | JIRA 测试任务看板 |
| 图 7-3 | JIRA 缺陷工作流或看板状态列 |
| 图 7-4 | JIRA 缺陷列表 |
| 图 7-5 | JIRA 统计图或筛选结果 |
| 图 7-6 | `ISS-13` 权限缺陷详情 |
| 图 7-7 | `ISS-14` 单元测试缺陷详情 |
| 图 7-8 | `ISS-11` 已完成或 Done 状态 |

## 2. 推荐方式：用 API 自动创建真实 JIRA Issue

先在 Atlassian 账号中创建 API Token。不要使用账号密码运行脚本，只使用 API Token。

在 PowerShell 中进入本目录：

```powershell
cd D:\MyProject\Soft_test\intelligent-scheduling-system\JIRA真实使用材料
```

设置环境变量：

```powershell
$env:JIRA_SITE_URL = "https://你的站点.atlassian.net"
$env:JIRA_EMAIL = "你的Jira登录邮箱"
$env:JIRA_API_TOKEN = "你的API Token"
$env:JIRA_PROJECT_KEY = "你的项目Key"
```

执行创建脚本：

```powershell
.\create_jira_issues.ps1
```

脚本会读取 `jira_issues.json`，在真实 JIRA 项目中创建测试任务和缺陷，并生成：

```text
jira_created_issues.csv
```

其中包含创建出的真实 Issue Key 和访问链接。

## 3. 创建完成后需要在 JIRA 中手动调整的内容

由于不同 JIRA 项目的工作流状态名称可能不同，脚本默认只创建 Issue，不强制流转状态。创建后建议在 JIRA 页面中手动完成以下调整：

1. 将已完成的测试任务拖到 `Done` 或“已完成”。
2. 打开缺陷 `listDateIdByPositionIdList 方法在部分情况下返回 null`。
3. 对 `ISS-13` 和 `ISS-14` 保持“待办”或“正在进行”状态，作为当前测试发现的待处理缺陷。
4. 对已修复缺陷添加评论：“已修复并完成回归验证，REG-RES-007 通过，排班业务 96 条用例回归通过。”
5. 将已修复缺陷状态流转到 `Done`、`Closed` 或“已完成”。
6. 截取项目看板、缺陷详情、缺陷关闭状态和统计图，插入总报告第 7 章。

## 4. 当前导入内容

`jira_issues.json` 是初次创建测试任务和缺陷记录的导入文件。当前真实 Jira 项目中与测试有关的记录为 11 条：

| 类型 | 数量 | 内容 |
| --- | ---: | --- |
| Task | 8 | 环境搭建、单元测试、集成测试、功能测试、Selenium 自动化、JMeter 性能、JProfiler 资源分析、缺陷回归总结 |
| 已完成缺陷 | 1 | `ISS-11`：`listDateIdByPositionIdList` 返回 `null` |
| 待处理缺陷 | 2 | `ISS-13`：门店管理员越权访问菜单管理；`ISS-14`：月午餐统计字段返回错误 |

这组数据足够支撑课程要求中的“利用 JIRA 工具进行项目测试管理和缺陷跟踪”。如果希望看板更丰富，可以继续在 JIRA 页面中补充更多测试任务，但不建议把所有测试用例逐条录入，否则工作量会很大。

## 6. JIRA 到底怎么搞

JIRA 不是用来执行测试的工具，而是用来管理测试任务和缺陷闭环的工具。本项目中的 JIRA 使用方式如下：

1. 先创建真实 Jira 项目，项目名称为“智能排班系统测试项目”，项目 Key 为 `ISS`。
2. 把课程要求拆成测试任务，例如环境搭建、单元测试、集成测试、系统功能测试、Selenium 自动化、JMeter 性能测试、JProfiler 资源分析和测试总结。
3. 把测试过程中发现的问题登记为缺陷。由于当前项目模板没有独立 `Bug` 类型，所以缺陷也创建为“任务”，再用 `bug`、`permission`、`unit-test`、`selenium` 等标签标识。
4. 对已经完成的测试任务流转到“已完成”，例如 `ISS-4` 至 `ISS-12`。
5. 对尚未修复的问题保留“待办”，例如 `ISS-13` 权限缺陷和 `ISS-14` 统计字段缺陷。
6. 在报告第 7 章中引用 JIRA 编号、状态、缺陷描述、证据文件和后续回归要求。

所以 JIRA 这部分最终要证明三件事：

| 要证明的内容 | 证据 |
| --- | --- |
| 确实创建了真实 Jira 项目 | Jira 项目概览截图 |
| 测试任务被 JIRA 管理 | `ISS-4` 至 `ISS-12` 任务列表或看板截图 |
| 缺陷被 JIRA 跟踪 | `ISS-11`、`ISS-13`、`ISS-14` 详情页和 `labels=bug` 筛选截图 |

当前已经完成真实任务和缺陷创建，剩余工作主要是截图：项目概览、任务列表、Bug 标签筛选结果、`ISS-13`、`ISS-14` 和 `ISS-11` 详情页。截图时建议在 Jira 列表页显示 `关键字、摘要、状态、开始日期、截止日期、标签` 等列。

## 5. 真实 JIRA 与报告第 7 章的对应关系

| 报告内容 | JIRA 中对应材料 |
| --- | --- |
| 7.1 JIRA 项目管理设置 | 项目概览截图 |
| 7.2 JIRA 测试任务管理 | Task 列表和看板截图 |
| 7.3 缺陷状态流转设计 | 看板状态列或工作流截图 |
| 7.5 缺陷跟踪统计 | `labels = bug` 筛选结果和统计图 |
| 7.6 典型缺陷跟踪记录 | `ISS-11`、`ISS-13`、`ISS-14` 详情页、评论、附件或描述 |
| 7.10 JIRA 管理结论 | 已关闭缺陷和 Done 列截图 |
