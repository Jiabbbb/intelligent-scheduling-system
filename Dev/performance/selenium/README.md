# Selenium 自动化功能测试说明

本目录用于补充系统功能自动化测试，并作为 UFT/QTP 工具要求的可执行替代材料。脚本覆盖 Web 管理端的核心业务入口、系统管理页面、企业门店页面、排班任务页面、排班结果页面和退出登录流程。

## 覆盖范围

当前 Selenium 套件包含 33 条自动化功能用例，分为入口级回放和页面内完整操作两类。入口级用例用于验证页面是否可访问、菜单路由是否正常、基础数据是否能加载；完整操作用例用于验证查询、重置、新增弹窗、编辑弹窗、删除确认、排班结果视图切换等页面内主要交互。

| 用例编号 | 用例名称 | 验证内容 |
| --- | --- | --- |
| 01 | login | 登录页输入用户名、密码、验证码，完成登录 |
| 02 | dashboard | 首页/仪表盘可访问 |
| 03 | user_center | 个人中心可访问 |
| 04 | user_management | 用户管理页面可访问并展示列表区域 |
| 05 | role_management | 角色管理页面可访问并展示列表区域 |
| 06 | menu_management | 菜单管理页面可访问并展示菜单/权限信息 |
| 07 | login_log | 登录日志页面可访问并展示日志列表 |
| 08 | operation_log | 操作日志页面可访问并展示日志列表 |
| 09 | enterprise_management | 企业管理页面可访问并展示企业列表 |
| 10 | store_management | 门店管理页面可访问并展示门店列表 |
| 11 | position_management | 职位管理页面可访问并展示职位列表 |
| 12 | rule_management | 排班规则页面可访问并展示规则列表 |
| 13 | festival_management | 节假日管理页面可访问并展示节假日列表 |
| 14 | store_user_management | 门店员工页面可访问并展示员工列表 |
| 15 | message_management | 消息管理页面可访问并展示消息列表 |
| 16 | scheduling_result_page | 排班结果页面入口可访问 |
| 17 | query_scheduling_task | 排班任务查询流程可执行 |
| 18 | add_scheduling_task | 新增排班任务表单可打开并填写 |
| 19 | view_scheduling_result | 排班结果弹窗/结果视图可打开 |
| 20 | logout | 退出登录后返回登录态 |
| 21 | user_management_full | 用户管理查询、重置、新增弹窗、编辑弹窗、删除确认取消可执行 |
| 22 | role_management_full | 角色管理查询、重置、新增弹窗、编辑弹窗、删除确认取消可执行 |
| 23 | menu_management_full | 菜单管理查询、重置、新增弹窗、编辑弹窗、删除确认取消可执行 |
| 24 | log_management_full | 登录日志和操作日志查询、重置、删除确认取消可执行 |
| 25 | enterprise_management_full | 企业管理查询、重置、新增弹窗、编辑弹窗、删除确认取消可执行 |
| 26 | store_management_full | 门店管理查询、重置、新增弹窗、编辑弹窗、删除确认取消可执行 |
| 27 | position_management_full | 职位管理查询、重置、新增弹窗、编辑弹窗、删除确认取消可执行 |
| 28 | rule_management_full | 排班规则页面加载、规则查看、规则修改入口可执行 |
| 29 | festival_management_full | 节假日管理查询、重置、新增弹窗、编辑弹窗、删除确认取消可执行 |
| 30 | store_user_management_full | 门店员工职位筛选、查询、重置、新增弹窗、编辑弹窗、删除确认取消可执行 |
| 31 | message_management_full | 消息管理查询、重置、删除确认取消可执行 |
| 32 | scheduling_task_full | 排班任务查询、重置、新增任务表单、结果查看入口可执行 |
| 33 | scheduling_result_full | 排班结果弹窗中月/周/职位/员工视图切换可执行 |

## 前置环境

执行脚本前需要保证：

- 前端管理端可访问，默认地址为 `http://localhost:6090`。
- 后端网关可访问，默认地址为 `http://localhost:6001`。
- MySQL、Redis、Nacos、RabbitMQ 等项目依赖组件保持运行。
- 测试账号可登录。脚本默认使用 `admin / 123456` 验证系统管理类页面，使用 `one / 123456` 验证企业与排班任务页面，使用 `two / 123456` 验证门店岗位、规则和节假日页面。
- 浏览器驱动可用。Selenium 4 会优先使用 Selenium Manager 自动处理 Chrome/Edge/Firefox 驱动。
- 首次运行 `run_selenium_tests.ps1` 时会自动创建 `.venv` 并按 `requirements.txt` 安装 Selenium 依赖。

前端启动示例：

```powershell
cd D:\MyProject\Soft_test\intelligent-scheduling-system\Dev\frontend\smart-scheduling-system-front
npm run dev
```

## 运行方式

进入 Selenium 目录：

```powershell
cd D:\MyProject\Soft_test\intelligent-scheduling-system\Dev\performance\selenium
```

执行完整套件：

```powershell
.\run_selenium_tests.ps1
```

按分组执行：

```powershell
.\run_selenium_tests.ps1 -Case smoke
.\run_selenium_tests.ps1 -Case system
.\run_selenium_tests.ps1 -Case enterprise
.\run_selenium_tests.ps1 -Case scheduling
.\run_selenium_tests.ps1 -Case entry
.\run_selenium_tests.ps1 -Case full
```

执行单个用例：

```powershell
.\run_selenium_tests.ps1 -Case login
.\run_selenium_tests.ps1 -Case user_management
.\run_selenium_tests.ps1 -Case query_task
.\run_selenium_tests.ps1 -Case add_task
.\run_selenium_tests.ps1 -Case result
```

最近一次完整执行记录：

```powershell
$env:ISS_FRONTEND_URL='http://localhost:6090'
$env:ISS_REDIS_PORT='6380'
$env:ISS_REDIS_PASSWORD='12345678'
$env:ISS_HEADLESS='1'
.\.venv\Scripts\python.exe .\selenium_uft_replacement.py --case all
```

执行结果：33 条用例全部 PASS，报告目录为 `reports\20260601-120856`。

## 输出文件

每次运行会在 `reports\yyyyMMdd-HHmmss` 目录下生成：

- `selenium_results.csv`：每条用例的开始时间、结束时间、耗时、状态和失败原因。
- `selenium_summary.json`：结构化测试结果。
- `*.png`：每条用例的执行截图。失败时会生成 `*-failed.png`。

这些文件可直接作为第 6 章“系统测试/功能自动化测试”的执行证据。

## 配置项

可通过环境变量覆盖默认配置：

```powershell
$env:ISS_FRONTEND_URL = "http://localhost:6090"
$env:ISS_USERNAME = "one"
$env:ISS_PASSWORD = "123456"
$env:ISS_ADMIN_USERNAME = "admin"
$env:ISS_ADMIN_PASSWORD = "123456"
$env:ISS_ENTERPRISE_USERNAME = "one"
$env:ISS_ENTERPRISE_PASSWORD = "123456"
$env:ISS_STORE_USERNAME = "two"
$env:ISS_STORE_PASSWORD = "123456"
$env:ISS_TASK_ID = "1043"
$env:ISS_BROWSER = "chrome"
$env:ISS_HEADLESS = "0"
```

登录验证码通过脚本读取登录页 Vue 实例中的 `uuid`，再将 Redis 中对应验证码设置为 `8888`。默认 Redis 配置如下：

```powershell
$env:ISS_REDIS_HOST = "127.0.0.1"
$env:ISS_REDIS_PORT = "6379"
$env:ISS_REDIS_DB = "0"
$env:ISS_REDIS_CAPTCHA_PREFIX = "sss:login:verificationCode:"
```

如果实际菜单路由与默认路由不一致，可以通过环境变量覆盖：

```powershell
$env:ISS_ROUTE_USER_MANAGEMENT = "enterprise/organization/user"
$env:ISS_ROUTE_ROLE_MANAGEMENT = "enterprise/organization/role"
$env:ISS_ROUTE_STORE_MANAGEMENT = "enterprise/store/store"
$env:ISS_TASK_ROUTE = "scheduling/task"
```

新增排班任务默认只打开并填写表单，不提交入库，避免污染测试数据。需要真实提交时再开启：

```powershell
$env:ISS_COMMIT_ADD = "1"
.\run_selenium_tests.ps1 -Case add_task
```
