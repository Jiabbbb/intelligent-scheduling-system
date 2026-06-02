# 6、系统测试（功能自动化测试、性能测试和实验数据分析）

本章用于接入测试报告第 6 章“系统测试”。系统测试在真实前端、真实网关、真实后端服务和本地中间件环境下执行，重点验证系统从用户入口到后端业务处理的完整运行效果。与第 4 章单元测试、第 5 章集成测试保持一致，本章按以下功能模块组织测试内容：

| 模块编号 | 功能模块 | 与前面章节的对应关系 |
| --- | --- | --- |
| M1 | 登录认证与用户员工 | 对应第 4 章登录、用户、员工相关单元测试，以及第 5 章登录认证、用户员工集成链路 |
| M2 | 角色权限与日志审计 | 对应第 4 章角色、菜单、权限、日志相关单元测试，以及第 5 章权限与日志审计集成链路 |
| M3 | 企业、门店与组织基础资料 | 对应第 4 章企业、门店、职位、节假日相关单元测试，以及第 5 章组织基础资料集成链路 |
| M4 | 排班规则、任务、班次、员工与算法统计 | 对应第 4 章排班规则、排班任务、排班算法相关单元测试，以及第 5 章排班业务集成链路 |
| M5 | 消息通知、用户消息与远程协作 | 对应第 4 章消息、远程调用、通知相关单元测试，以及第 5 章消息协作集成链路 |

模板中“利用框架中的 Action 和 Service 等类进行功能测试”的要求，在本项目中对应为通过 Web 页面和 HTTP 接口触发 Spring MVC `Controller`、业务 `Service`、数据访问层、Redis、Feign 远程调用等完整链路。也就是说，系统功能测试不是只测某一个方法，而是在真实系统启动后，从用户可见页面或接口入口验证业务功能是否能够按预期完成。

## 6.1 系统测试范围与环境

| 项目 | 内容 |
| --- | --- |
| 测试对象 | 智能排班系统 Web 管理端、后端网关和核心业务服务 |
| 前端地址 | `http://localhost:6090` |
| 网关地址 | `http://127.0.0.1:6001` |
| 参与后端服务 | 系统服务 `6000`、企业服务 `6002`、排班计算服务 `6004`、网关服务 `6001` |
| 中间件 | MySQL、Redis、Nacos、RabbitMQ |
| 自动化功能测试工具 | Selenium 4.36，作为 QTP/UFT 的 Web 自动化回放替代工具 |
| 性能测试工具 | Apache JMeter |
| 资源分析工具 | JProfiler |
| 测试账号 | 系统管理员 `admin/123456`、企业管理员 `one/123456`、门店管理员 `two/123456` |
| 核心测试数据 | `taskId=1043`，`dateId=31314`，`startDate=2023-04-10`，`endDate=2023-04-16` |
| 证据材料目录 | `Dev/performance` |

本章测试证据主要包括三类：

| 证据类型 | 文件或目录 | 说明 |
| --- | --- | --- |
| Selenium 功能自动化结果 | `Dev/performance/selenium/reports/20260601-222352` | 包含 `selenium_results.csv`、`selenium_summary.json` 和页面截图 |
| JMeter 性能测试结果 | `Dev/performance/jmeter/results.csv` | 包含 15 组接口压测结果 |
| JProfiler 资源分析报告 | `Dev/performance/jprofiler/*.html` | 包含登录、用户查询、排班任务、排班结果、排班计算 5 个资源分析报告 |

## 6.2 Selenium 功能自动化测试

本轮功能自动化测试使用真实浏览器访问系统页面，脚本位于 `Dev/performance/selenium/selenium_uft_replacement.py`，运行入口为 `Dev/performance/selenium/run_selenium_tests.ps1`。由于实验环境未安装商业 QTP/UFT 工具，因此本次采用 Selenium 作为 UFT/QTP 的替代自动化回放工具，完成页面打开、元素定位、输入、点击、弹窗验证、截图和结果记录。

执行命令如下：

```powershell
$env:ISS_REDIS_PASSWORD='12345678'
$env:ISS_TIMEOUT='45'
.\Dev\performance\selenium\run_selenium_tests.ps1 -Case all
```

测试过程中采用非破坏性原则：删除类操作只触发确认框并取消，新增类操作只打开并填写表单或触发表单校验，不默认提交会污染数据库的数据；如果需要验证真实新增闭环，可在独立测试库中单独开启提交开关并配置数据清理。

### 6.2.1 Selenium 自动化测试结果汇总

| 功能模块 | 用例数 | 成功 | 失败/错误 | 结果说明 |
| --- | ---: | ---: | ---: | --- |
| 登录认证与用户员工 | 23 | 23 | 0 | 覆盖登录、异常登录、未登录拦截、三类角色首页、个人中心、退出登录、用户管理、门店员工管理等页面流程 |
| 角色权限与日志审计 | 18 | 17 | 1 | 覆盖角色管理、菜单管理、权限分配、登录日志、操作日志等流程；发现门店管理员可直接访问菜单管理页的权限缺陷 |
| 企业、门店与组织基础资料 | 16 | 16 | 0 | 覆盖企业、门店、职位、节假日页面访问、查询、表单校验和完整操作 |
| 排班规则、任务、班次、员工与算法统计 | 16 | 16 | 0 | 覆盖排班规则、排班任务、日期边界、工作日设置、客流量导入、排班结果多视图 |
| 消息通知、用户消息与远程协作 | 5 | 5 | 0 | 覆盖消息管理、消息查询、消息新增校验和消息发布入口 |
| 合计 | 78 | 77 | 1 | 自动化脚本完整执行，失败项已记录为权限控制缺陷 |

### 6.2.2 Selenium 用例设计方法

| 设计类型 | 设计思路 | 对应用例范围 |
| --- | --- | --- |
| 正常业务流程 | 使用真实账号完成页面访问、查询、弹窗打开和退出登录等常规流程 | 登录、首页、用户管理、角色管理、企业管理、排班结果查看 |
| 异常输入与边界输入 | 输入空用户名、空密码、错误密码、错误验证码、非法日期等数据 | 登录异常校验、排班任务日期边界校验 |
| 页面可达性验证 | 访问菜单入口或路由地址，检查页面标题、表格、按钮和核心文本是否加载 | 所有管理页面访问类用例 |
| 查询筛选与重置 | 在列表页输入筛选条件，点击查询和重置，观察页面是否保持可用 | 用户、角色、菜单、日志、企业、门店、消息、排班任务 |
| 弹窗交互验证 | 打开新增、编辑、分配、导入、设置等弹窗，验证弹窗可显示和关闭 | 用户角色分配、门店分配、菜单权限分配、工作日设置、客流量导入 |
| 权限边界验证 | 使用未登录状态或低权限账号访问受保护页面 | 未登录访问拦截、门店管理员访问菜单管理 |
| 非破坏性删除验证 | 对删除按钮只触发确认弹窗，再取消操作 | 菜单删除取消、日志删除取消、企业门店删除取消 |

### 6.2.3 登录认证与用户员工系统功能自动化测试

本模块承接第 4 章和第 5 章中登录认证、用户信息、门店员工相关测试。单元测试主要验证登录参数、token、用户保存、角色门店分配等局部逻辑；集成测试验证 Controller、Service、Mapper、Redis 等组件协作；系统测试进一步从浏览器页面验证用户是否能够真实登录、访问首页、进入用户和员工管理页面，并完成查询、弹窗和退出等操作。

| 用例编号 | 测试名称 | 设计类型 | 实际结果 | 证据截图 |
| --- | --- | --- | --- | --- |
| AUTO-AUTH-01 | 登录系统 | 正常流程 | 浏览器进入系统首页并写入登录态 | `AUTO-AUTH-01_login.png` |
| AUTO-AUTH-05 | 空用户名登录校验 | 输入校验 | 页面停留在登录页，未写入登录态 | `AUTO-AUTH-05_login_empty_username.png` |
| AUTO-AUTH-06 | 空密码登录校验 | 输入校验 | 页面停留在登录页，未写入登录态 | `AUTO-AUTH-06_login_empty_password.png` |
| AUTO-AUTH-07 | 错误密码登录校验 | 异常输入 | 登录失败，页面未进入系统 | `AUTO-AUTH-07_login_wrong_password.png` |
| AUTO-AUTH-08 | 错误验证码登录校验 | 异常输入 | 登录失败，页面未进入系统 | `AUTO-AUTH-08_login_wrong_verification_code.png` |
| AUTO-AUTH-09 | 未登录访问拦截 | 权限边界 | 未登录访问受保护页面时跳转登录入口 | `AUTO-AUTH-09_unauthenticated_redirect.png` |
| AUTO-AUTH-02 | 首页访问 | 页面可达 | 首页主体内容加载完成 | `AUTO-AUTH-02_dashboard.png` |
| AUTO-AUTH-10 | 系统管理员首页看板 | 角色视图 | 系统管理员首页看板加载完成 | `AUTO-AUTH-10_admin_dashboard.png` |
| AUTO-AUTH-11 | 企业管理员首页看板 | 角色视图 | 企业管理员首页看板加载完成 | `AUTO-AUTH-11_enterprise_dashboard.png` |
| AUTO-AUTH-12 | 门店管理员首页看板 | 角色视图 | 门店管理员首页看板加载完成 | `AUTO-AUTH-12_store_dashboard.png` |
| AUTO-AUTH-03 | 个人中心访问 | 页面可达 | 个人中心页面加载完成 | `AUTO-AUTH-03_user_center.png` |
| AUTO-AUTH-04 | 退出登录 | 正常流程 | 登录态清理后返回登录入口 | `AUTO-AUTH-04_logout.png` |
| AUTO-RBAC-01 | 用户管理页面访问 | 页面可达 | 用户管理列表加载完成 | `AUTO-RBAC-01_user_management.png` |
| AUTO-RBAC-07 | 用户查询与重置 | 查询筛选 | 用户查询和重置动作完成 | `AUTO-RBAC-07_user_query_reset.png` |
| AUTO-RBAC-08 | 用户新增表单校验 | 表单校验 | 新增用户表单可打开并触发表单校验 | `AUTO-RBAC-08_user_form_validation.png` |
| AUTO-RBAC-09 | 用户角色分配弹窗 | 弹窗交互 | 用户角色分配入口可打开 | `AUTO-RBAC-09_user_assign_role_dialog.png` |
| AUTO-RBAC-10 | 用户门店分配弹窗 | 弹窗交互 | 用户门店分配入口可打开 | `AUTO-RBAC-10_user_assign_store_dialog.png` |
| AUTO-RBAC-04 | 用户管理完整操作 | 综合流程 | 查询、重置、新增弹窗、编辑弹窗、删除取消均完成 | `AUTO-RBAC-04_user_management_full.png` |
| AUTO-STORE-01 | 门店员工页面访问 | 页面可达 | 门店员工列表加载完成 | `AUTO-STORE-01_store_user_management.png` |
| AUTO-STORE-05 | 门店员工查询与重置 | 查询筛选 | 门店员工查询和重置动作完成 | `AUTO-STORE-05_store_user_query_reset.png` |
| AUTO-STORE-06 | 门店员工角色分配弹窗 | 弹窗交互 | 门店员工角色分配入口可打开 | `AUTO-STORE-06_store_user_assign_role_dialog.png` |
| AUTO-STORE-07 | 门店员工门店分配弹窗 | 弹窗交互 | 门店员工门店分配入口可打开 | `AUTO-STORE-07_store_user_assign_store_dialog.png` |
| AUTO-STORE-03 | 门店员工完整操作 | 综合流程 | 门店员工查询、重置、分配弹窗和删除取消均完成 | `AUTO-STORE-03_store_user_management_full.png` |

### 6.2.4 角色权限与日志审计系统功能自动化测试

本模块承接第 4 章和第 5 章中角色、菜单、权限缓存、登录日志、操作日志相关测试。前面章节重点验证接口、服务和数据层协作，本节从真实页面验证角色权限管理、菜单管理、权限分配入口、日志查询和删除确认等功能，同时验证低权限角色对高权限菜单的访问控制。

| 用例编号 | 测试名称 | 设计类型 | 实际结果 | 证据截图 |
| --- | --- | --- | --- | --- |
| AUTO-RBAC-02 | 角色管理页面访问 | 页面可达 | 角色管理列表加载完成 | `AUTO-RBAC-02_role_management.png` |
| AUTO-RBAC-11 | 角色查询与重置 | 查询筛选 | 角色查询和重置动作完成 | `AUTO-RBAC-11_role_query_reset.png` |
| AUTO-RBAC-12 | 角色新增表单校验 | 表单校验 | 新增角色表单可打开并触发表单校验 | `AUTO-RBAC-12_role_form_validation.png` |
| AUTO-RBAC-13 | 角色菜单权限分配弹窗 | 弹窗交互 | 角色菜单权限分配入口可打开 | `AUTO-RBAC-13_role_assign_auth_dialog.png` |
| AUTO-RBAC-05 | 角色管理完整操作 | 综合流程 | 查询、重置、新增弹窗、编辑弹窗、删除取消均完成 | `AUTO-RBAC-05_role_management_full.png` |
| AUTO-RBAC-03 | 菜单管理页面访问 | 页面可达 | 菜单管理列表加载完成 | `AUTO-RBAC-03_menu_management.png` |
| AUTO-RBAC-14 | 菜单查询与重置 | 查询筛选 | 菜单查询和重置动作完成 | `AUTO-RBAC-14_menu_query_reset.png` |
| AUTO-RBAC-15 | 菜单新增表单校验 | 表单校验 | 新增菜单表单可打开并触发表单校验 | `AUTO-RBAC-15_menu_form_validation.png` |
| AUTO-RBAC-16 | 菜单删除取消 | 删除确认 | 删除确认框可出现并取消 | `AUTO-RBAC-16_menu_delete_cancel.png` |
| AUTO-RBAC-17 | 门店角色越权访问拦截 | 权限边界 | 门店管理员 `two` 直接访问 `#/authority/menu` 后进入菜单管理页，结果与预期不一致 | `AUTO-RBAC-17_store_forbidden_menu_management-failed.png` |
| AUTO-RBAC-06 | 菜单管理完整操作 | 综合流程 | 查询、重置、新增弹窗、编辑弹窗、删除取消均完成 | `AUTO-RBAC-06_menu_management_full.png` |
| AUTO-AUDIT-01 | 登录日志页面访问 | 页面可达 | 登录日志列表加载完成 | `AUTO-AUDIT-01_login_log.png` |
| AUTO-AUDIT-04 | 登录日志用户名筛选 | 查询筛选 | 登录日志用户名筛选完成 | `AUTO-AUDIT-04_login_log_username_filter.png` |
| AUTO-AUDIT-05 | 登录日志状态筛选 | 查询筛选 | 登录日志状态筛选完成 | `AUTO-AUDIT-05_login_log_status_filter.png` |
| AUTO-AUDIT-02 | 操作日志页面访问 | 页面可达 | 操作日志列表加载完成 | `AUTO-AUDIT-02_operation_log.png` |
| AUTO-AUDIT-06 | 操作日志模块筛选 | 查询筛选 | 操作日志模块筛选完成 | `AUTO-AUDIT-06_operation_log_module_filter.png` |
| AUTO-AUDIT-07 | 操作日志删除取消 | 删除确认 | 操作日志删除确认框可出现并取消 | `AUTO-AUDIT-07_operation_log_delete_cancel.png` |
| AUTO-AUDIT-03 | 日志管理完整操作 | 综合流程 | 登录日志和操作日志主要操作均完成 | `AUTO-AUDIT-03_log_management_full.png` |

### 6.2.5 企业、门店与组织基础资料系统功能自动化测试

本模块承接第 4 章和第 5 章中企业、门店、职位、节假日相关测试。前面章节验证了企业门店数据保存、分页查询、地域封装、职位树和节假日接口等后端行为；系统测试从页面角度验证这些基础资料页面是否可进入、可查询、可打开新增表单，并能执行完整的非破坏性操作链路。

| 用例编号 | 测试名称 | 设计类型 | 实际结果 | 证据截图 |
| --- | --- | --- | --- | --- |
| AUTO-ORG-01 | 企业管理页面访问 | 页面可达 | 企业管理列表加载完成 | `AUTO-ORG-01_enterprise_management.png` |
| AUTO-ORG-09 | 企业查询筛选 | 查询筛选 | 企业查询筛选完成 | `AUTO-ORG-09_enterprise_query_reset.png` |
| AUTO-ORG-10 | 企业新增表单校验 | 表单校验 | 新增企业表单可打开并触发表单校验 | `AUTO-ORG-10_enterprise_form_validation.png` |
| AUTO-ORG-05 | 企业管理完整操作 | 综合流程 | 企业查询、弹窗、删除取消均完成 | `AUTO-ORG-05_enterprise_management_full.png` |
| AUTO-ORG-02 | 门店管理页面访问 | 页面可达 | 门店管理列表加载完成 | `AUTO-ORG-02_store_management.png` |
| AUTO-ORG-11 | 门店查询筛选 | 查询筛选 | 门店查询筛选完成 | `AUTO-ORG-11_store_query_reset.png` |
| AUTO-ORG-12 | 门店新增表单校验 | 表单校验 | 新增门店表单可打开并触发表单校验 | `AUTO-ORG-12_store_form_validation.png` |
| AUTO-ORG-06 | 门店管理完整操作 | 综合流程 | 门店查询、弹窗、删除取消均完成 | `AUTO-ORG-06_store_management_full.png` |
| AUTO-ORG-03 | 职位管理页面访问 | 页面可达 | 职位管理页面加载完成 | `AUTO-ORG-03_position_management.png` |
| AUTO-ORG-13 | 职位树查询与选择 | 查询筛选 | 职位树查询动作完成 | `AUTO-ORG-13_position_tree_query.png` |
| AUTO-ORG-14 | 职位新增表单校验 | 表单校验 | 新增职位表单可打开并触发表单校验 | `AUTO-ORG-14_position_form_validation.png` |
| AUTO-ORG-07 | 职位管理完整操作 | 综合流程 | 职位查询、弹窗、删除取消均完成 | `AUTO-ORG-07_position_management_full.png` |
| AUTO-ORG-04 | 节假日管理页面访问 | 页面可达 | 节假日列表加载完成 | `AUTO-ORG-04_festival_management.png` |
| AUTO-ORG-15 | 节假日查询与重置 | 查询筛选 | 节假日查询和重置动作完成 | `AUTO-ORG-15_festival_query_reset.png` |
| AUTO-ORG-16 | 节假日新增表单校验 | 表单校验 | 新增节假日表单可打开并触发表单校验 | `AUTO-ORG-16_festival_form_validation.png` |
| AUTO-ORG-08 | 节假日管理完整操作 | 综合流程 | 节假日查询、重置、弹窗、删除取消均完成 | `AUTO-ORG-08_festival_management_full.png` |

### 6.2.6 排班规则、任务、班次、员工与算法统计系统功能自动化测试

本模块承接第 4 章和第 5 章中排班规则、排班任务、排班结果、算法统计相关测试。单元测试验证排班算法、日期边界、任务参数等局部逻辑；集成测试验证任务、规则、结果查询和算法服务之间的协作；系统测试从页面角度验证排班规则、任务创建入口、工作日设置、客流量导入和排班结果多视图是否可操作。

| 用例编号 | 测试名称 | 设计类型 | 实际结果 | 证据截图 |
| --- | --- | --- | --- | --- |
| AUTO-SCH-01 | 排班规则页面访问 | 页面可达 | 排班规则页面加载完成 | `AUTO-SCH-01_rule_management.png` |
| AUTO-SCH-09 | 排班规则职位选择弹窗 | 弹窗交互 | 排班规则职位选择弹窗可打开 | `AUTO-SCH-09_rule_position_dialog.png` |
| AUTO-SCH-10 | 排班规则表单校验 | 表单校验 | 排班规则表单可触发必填校验 | `AUTO-SCH-10_rule_form_validation.png` |
| AUTO-SCH-06 | 排班规则完整操作 | 综合流程 | 排班规则查询、弹窗和删除取消均完成 | `AUTO-SCH-06_rule_management_full.png` |
| AUTO-SCH-03 | 查询排班任务 | 查询筛选 | 排班任务页面可查询并加载列表 | `AUTO-SCH-03_query_scheduling_task.png` |
| AUTO-SCH-04 | 新增排班任务表单 | 表单交互 | 新增排班任务表单可打开并填写主要字段 | `AUTO-SCH-04_add_scheduling_task.png` |
| AUTO-SCH-11 | 排班任务日期边界校验 | 边界输入 | 非法日期范围触发表单校验或保持在当前表单 | `AUTO-SCH-11_task_invalid_date_validation.png` |
| AUTO-SCH-12 | 排班任务工作日设置弹窗 | 弹窗交互 | 工作日设置弹窗可打开 | `AUTO-SCH-12_task_workday_dialog.png` |
| AUTO-SCH-13 | 排班任务客流量导入弹窗 | 弹窗交互 | 客流量导入弹窗可打开 | `AUTO-SCH-13_task_import_dialog.png` |
| AUTO-SCH-07 | 排班任务完整操作 | 综合流程 | 排班任务查询、重置、新增表单、工作日设置和导入入口均完成 | `AUTO-SCH-07_scheduling_task_full.png` |
| AUTO-SCH-02 | 排班结果页面访问 | 页面可达 | 排班结果页面加载完成 | `AUTO-SCH-02_scheduling_result_page.png` |
| AUTO-SCH-05 | 查看排班结果 | 正常流程 | 指定任务排班结果可打开 | `AUTO-SCH-05_view_scheduling_result.png` |
| AUTO-SCH-14 | 排班结果周视图切换 | 视图切换 | 排班结果周视图切换完成 | `AUTO-SCH-14_result_week_view_switch.png` |
| AUTO-SCH-15 | 排班结果员工岗位视图切换 | 视图切换 | 员工视图和岗位视图切换完成 | `AUTO-SCH-15_result_staff_post_view_switch.png` |
| AUTO-SCH-16 | 排班结果月视图切换 | 视图切换 | 月视图切换完成 | `AUTO-SCH-16_result_calendar_view_switch.png` |
| AUTO-SCH-08 | 排班结果完整操作 | 综合流程 | 排班结果查询和多视图切换均完成 | `AUTO-SCH-08_scheduling_result_full.png` |

### 6.2.7 消息通知、用户消息与远程协作系统功能自动化测试

本模块承接第 4 章和第 5 章中消息通知、用户消息和远程协作相关测试。前面章节主要验证消息服务、用户消息接口和远程依赖调用，本节从页面角度验证消息管理页面、查询重置、新增表单和发布入口是否能够被用户操作。

| 用例编号 | 测试名称 | 设计类型 | 实际结果 | 证据截图 |
| --- | --- | --- | --- | --- |
| AUTO-STORE-02 | 消息管理页面访问 | 页面可达 | 消息管理页面加载完成 | `AUTO-STORE-02_message_management.png` |
| AUTO-STORE-08 | 消息查询与重置 | 查询筛选 | 消息查询和重置动作完成 | `AUTO-STORE-08_message_query_reset.png` |
| AUTO-STORE-09 | 消息新增表单校验 | 表单校验 | 消息新增表单可打开并触发表单校验 | `AUTO-STORE-09_message_form_validation.png` |
| AUTO-STORE-10 | 消息发布入口 | 弹窗交互 | 消息发布入口可打开并取消 | `AUTO-STORE-10_message_publish_cancel.png` |
| AUTO-STORE-04 | 消息管理完整操作 | 综合流程 | 消息查询、重置、新增表单和发布入口均完成 | `AUTO-STORE-04_message_management_full.png` |

## 6.3 JMeter 性能测试

性能测试使用 JMeter 对智能排班系统核心接口进行压力测试，重点关注不同并发条件下的响应时间、吞吐量、错误率和稳定性。测试脚本位于 `Dev/performance/jmeter/scripts`，测试数据位于 `Dev/performance/jmeter/test-data.csv`，汇总结果位于 `Dev/performance/jmeter/results.csv`。

本轮压测选取登录、用户查询、排班任务查询、排班结果查询和排班计算 5 类接口。它们分别对应“登录认证与用户员工”和“排班规则、任务、班次、员工与算法统计”两个高频链路，能够反映系统基础访问能力和排班核心业务承载能力。

### 6.3.1 性能测试设计

| 测试编号 | 功能模块 | 测试点 | JMeter 脚本 | 并发线程数 | 样本数 | 测试目标 |
| --- | --- | --- | --- | ---: | ---: | --- |
| PERF-001 | 登录认证与用户员工 | 登录接口 | `01-login-1threads.jmx` | 1 | 100 | 验证单用户登录响应情况 |
| PERF-002 | 登录认证与用户员工 | 登录接口 | `01-login-20threads.jmx` | 20 | 2000 | 验证中等并发登录稳定性 |
| PERF-003 | 登录认证与用户员工 | 登录接口 | `01-login-50threads.jmx` | 50 | 5000 | 验证高并发登录稳定性 |
| PERF-004 | 登录认证与用户员工 | 用户查询接口 | `02-query-user-1threads.jmx` | 1 | 100 | 验证单用户查询响应情况 |
| PERF-005 | 登录认证与用户员工 | 用户查询接口 | `02-query-user-20threads.jmx` | 20 | 2000 | 验证中等并发查询稳定性 |
| PERF-006 | 登录认证与用户员工 | 用户查询接口 | `02-query-user-50threads.jmx` | 50 | 5000 | 验证高并发查询稳定性 |
| PERF-007 | 排班规则、任务、班次、员工与算法统计 | 排班任务查询接口 | `03-scheduling-task-1threads.jmx` | 1 | 200 | 验证排班任务查询基础性能 |
| PERF-008 | 排班规则、任务、班次、员工与算法统计 | 排班任务查询接口 | `03-scheduling-task-20threads.jmx` | 20 | 4000 | 验证排班任务查询并发能力 |
| PERF-009 | 排班规则、任务、班次、员工与算法统计 | 排班任务查询接口 | `03-scheduling-task-50threads.jmx` | 50 | 10000 | 验证高并发下排班任务查询稳定性 |
| PERF-010 | 排班规则、任务、班次、员工与算法统计 | 排班结果查询接口 | `04-scheduling-result-1threads.jmx` | 1 | 300 | 验证排班结果查询基础性能 |
| PERF-011 | 排班规则、任务、班次、员工与算法统计 | 排班结果查询接口 | `04-scheduling-result-20threads.jmx` | 20 | 6000 | 验证排班结果查询并发能力 |
| PERF-012 | 排班规则、任务、班次、员工与算法统计 | 排班结果查询接口 | `04-scheduling-result-50threads.jmx` | 50 | 15000 | 验证高并发下排班结果查询稳定性 |
| PERF-013 | 排班规则、任务、班次、员工与算法统计 | 排班计算接口 | `05-scheduling-calculate-1threads.jmx` | 1 | 100 | 验证排班计算接口基础性能 |
| PERF-014 | 排班规则、任务、班次、员工与算法统计 | 排班计算接口 | `05-scheduling-calculate-20threads.jmx` | 20 | 2000 | 验证排班计算接口并发能力 |
| PERF-015 | 排班规则、任务、班次、员工与算法统计 | 排班计算接口 | `05-scheduling-calculate-50threads.jmx` | 50 | 5000 | 验证高并发下排班计算稳定性 |

### 6.3.2 性能测试执行结果

| 测试编号 | 测试点 | 线程数 | 样本数 | 错误数 | 错误率 | 平均响应时间(ms) | P95(ms) | P99(ms) | 吞吐量(/s) | 执行状态 |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| PERF-001 | login | 1 | 100 | 0 | 0% | 112.46 | 277 | 313 | 6.64 | completed |
| PERF-002 | login | 20 | 2000 | 0 | 0% | 9.84 | 6 | 256 | 214.32 | completed |
| PERF-003 | login | 50 | 5000 | 0 | 0% | 5.61 | 5 | 30 | 194.48 | completed |
| PERF-004 | query-user | 1 | 100 | 0 | 0% | 40.38 | 128 | 329 | 24.28 | completed |
| PERF-005 | query-user | 20 | 2000 | 0 | 0% | 38.59 | 85 | 228 | 447.23 | completed |
| PERF-006 | query-user | 50 | 5000 | 0 | 0% | 56.50 | 160 | 216 | 556.61 | completed |
| PERF-007 | scheduling-task | 1 | 200 | 0 | 0% | 18.37 | 67 | 92 | 52.71 | completed |
| PERF-008 | scheduling-task | 20 | 4000 | 0 | 0% | 39.20 | 93 | 117 | 452.90 | completed |
| PERF-009 | scheduling-task | 50 | 10000 | 0 | 0% | 86.33 | 212 | 263 | 468.21 | completed |
| PERF-010 | scheduling-result | 1 | 300 | 0 | 0% | 10.50 | 56 | 91 | 92.14 | completed |
| PERF-011 | scheduling-result | 20 | 6000 | 0 | 0% | 35.66 | 82 | 105 | 510.51 | completed |
| PERF-012 | scheduling-result | 50 | 15000 | 0 | 0% | 99.85 | 237 | 277 | 439.65 | completed |
| PERF-013 | scheduling-calculate | 1 | 100 | 0 | 0% | 40.53 | 239 | 408 | 20.98 | completed |
| PERF-014 | scheduling-calculate | 20 | 2000 | 0 | 0% | 40.66 | 93 | 133 | 222.42 | completed |
| PERF-015 | scheduling-calculate | 50 | 5000 | 0 | 0% | 74.61 | 193 | 247 | 269.47 | completed |

### 6.3.3 性能测试分析

本次 JMeter 共执行 56,800 个请求，15 组测试场景全部完成，错误数均为 0，错误率为 0%。这说明登录、用户查询、排班任务查询、排班结果查询和排班计算接口在 1、20、50 线程并发条件下均可正常响应。

登录和用户查询属于基础访问链路。用户查询接口在 50 线程下平均响应时间为 56.50ms，P95 为 160ms，吞吐量为 556.61 次/秒，说明基础查询接口在课程测试环境下具备较好的并发响应能力。

排班业务接口在并发升高后响应时间上升更明显。排班任务查询接口在 50 线程下平均响应时间为 86.33ms，P95 为 212ms；排班结果查询接口在 50 线程下平均响应时间为 99.85ms，P95 为 237ms；排班计算接口在 50 线程下平均响应时间为 74.61ms，P95 为 193ms。整体看系统仍保持可用，但排班结果查询和排班任务查询对并发更敏感，后续可重点关注分页查询、索引设计、缓存命中率和排班结果数据量控制。

## 6.4 JProfiler 资源使用情况分析

JProfiler 资源分析用于观察系统在核心功能运行过程中的 CPU、内存、线程和 GC 状态。当前保留 5 个 HTML 报告，位置为 `Dev/performance/jprofiler`。

| 功能模块 | 测试点 | JProfiler 报告文件 | 观察内容 | 观察结论 |
| --- | --- | --- | --- | --- |
| 登录认证与用户员工 | 登录 | `Profiler-login.html` | CPU、线程、内存、GC | 登录请求执行期间 CPU 和内存曲线无明显异常，GC 活动较低 |
| 登录认证与用户员工 | 用户查询 | `Profiler-query-user.html` | 查询链路资源状态 | 查询过程运行平稳，未观察到明显线程堆积 |
| 排班规则、任务、班次、员工与算法统计 | 排班任务查询 | `Profiler-scheduling-task.html` | 并发查询下资源变化 | 高并发下响应时间上升，但服务进程保持可用 |
| 排班规则、任务、班次、员工与算法统计 | 排班结果查询 | `Profiler-scheduling-result.html` | 排班结果查询资源状态 | 50 线程下接口延迟上升，需要关注查询耗时 |
| 排班规则、任务、班次、员工与算法统计 | 排班计算 | `Profiler-scheduling-calculate.html` | 排班计算过程资源状态 | 计算接口负载相对更重，但未出现明显崩溃或 GC 异常 |

从已保存的 JProfiler HTML 报告看，服务进程在登录、用户查询、排班任务查询、排班结果查询和排班计算过程中可以持续运行，线程与内存曲线未出现失控增长，未观察到频繁 Full GC 或明显内存泄漏迹象。资源分析结果与 JMeter 性能测试结果基本一致：系统在本轮并发规模下整体稳定，排班相关接口的延迟更值得后续优化。

当前 JProfiler 报告主要作为资源运行状态和趋势佐证。如果后续需要定位具体性能瓶颈，可继续开启 CPU Call Tree、Hot Spots 和 Allocation Recording，并结合慢 SQL 日志定位热点方法、慢查询和高频对象分配。

## 6.5 缺陷与差异情况

### 6.5.1 功能自动化缺陷记录

| 缺陷编号 | 来源用例 | 所属模块 | 问题描述 | 严重程度 | 建议处理 |
| --- | --- | --- | --- | --- | --- |
| PR-SYS-001 | AUTO-RBAC-17 | 角色权限与日志审计 | 门店管理员 `two` 直接访问 `#/authority/menu` 后进入菜单管理页，未按预期拦截高权限菜单 | 高 | 检查前端路由守卫、后端接口权限注解和角色菜单数据，确保低权限账号无法访问系统菜单管理 |

### 6.5.2 工具差异说明

| 差异项 | 实际处理 | 对测试有效性的影响 |
| --- | --- | --- |
| QTP/UFT 工具替代 | 实验环境未安装商业 UFT，采用 Selenium 完成 Web 自动化回放 | Selenium 能覆盖页面打开、输入、点击、截图、断言和回放，能够满足 Web 功能自动化验证需要；若课程验收严格要求 UFT 界面，可补充 UFT 工具截图说明 |
| 写操作控制 | 删除、发布、新增等高风险操作默认只验证弹窗、校验和取消，不直接提交破坏性数据 | 避免污染共享测试库，不影响页面可达性、表单校验、权限边界和核心流程验证 |
| 性能测试覆盖范围 | JMeter 重点压测登录、用户查询和排班核心接口 | 已覆盖基础访问链路和排班核心链路，角色权限、企业门店、消息通知未单独压测，可按现有脚本模板扩展 |
| 资源分析覆盖范围 | JProfiler 重点分析登录、用户查询和排班核心接口 | 已覆盖高频基础接口和排班压力接口，后续可扩展到企业门店、日志和消息模块 |

## 6.6 系统测试综合结论

| 测试类型 | 工具 | 执行结果 | 结论 |
| --- | --- | --- | --- |
| 功能自动化测试 | Selenium | 78 条用例执行，77 条成功，1 条失败 | 大部分 Web 管理端功能流程可自动回放，发现 1 个权限控制缺陷 |
| 性能测试 | JMeter | 15 组压测全部完成，共 56,800 个请求，错误数 0 | 系统在 1、20、50 线程并发下保持可用，排班相关接口响应时间随并发增加而上升 |
| 资源使用分析 | JProfiler | 5 个核心场景生成资源分析报告 | 未观察到明显 CPU、内存、线程或 GC 失控现象，排班链路仍是后续优化重点 |

综合来看，智能排班系统在本次实验环境下能够支撑核心业务页面访问和 50 线程级别接口压测。登录、用户员工、企业门店、组织基础资料、消息通知、排班规则和排班结果等主要功能均已通过 Selenium 自动化回放；JMeter 压测表明核心接口没有出现请求失败；JProfiler 资源分析未发现明显资源失控。当前主要问题集中在角色权限边界，门店管理员可直接访问菜单管理页面，需要在缺陷跟踪中登记并回归验证。

## 6.7 附件与证据材料

| 材料类型 | 路径 |
| --- | --- |
| Selenium 自动化脚本 | `Dev/performance/selenium/selenium_uft_replacement.py` |
| Selenium 运行脚本 | `Dev/performance/selenium/run_selenium_tests.ps1` |
| Selenium 执行结果 | `Dev/performance/selenium/reports/20260601-222352/selenium_summary.json` |
| Selenium 明细结果 | `Dev/performance/selenium/reports/20260601-222352/selenium_results.csv` |
| Selenium 页面截图 | `Dev/performance/selenium/reports/20260601-222352/*.png` |
| JMeter 脚本 | `Dev/performance/jmeter/scripts/*.jmx` |
| JMeter 汇总结果 | `Dev/performance/jmeter/results.csv` |
| JMeter 测试数据 | `Dev/performance/jmeter/test-data.csv` |
| JMeter 运行脚本 | `Dev/performance/jmeter/run-all-interface-scripts.ps1` |
| JProfiler 报告 | `Dev/performance/jprofiler/*.html` |
