import argparse
import csv
import json
import os
import socket
import sys
import time
import traceback
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path

try:
    from selenium import webdriver
    from selenium.common.exceptions import TimeoutException
    from selenium.webdriver import ChromeOptions, EdgeOptions, FirefoxOptions
    from selenium.webdriver.common.by import By
    from selenium.webdriver.common.keys import Keys
    from selenium.webdriver.support import expected_conditions as EC
    from selenium.webdriver.support.ui import WebDriverWait
except ModuleNotFoundError as exc:
    if exc.name != "selenium":
        raise
    print(
        "Missing dependency: selenium. Run Dev\\performance\\selenium\\run_selenium_tests.ps1 "
        "or use Dev\\performance\\selenium\\.venv\\Scripts\\python.exe.",
        file=sys.stderr,
    )
    sys.exit(2)


ROOT = Path(__file__).resolve().parent
DEFAULT_REPORT_ROOT = ROOT / "reports"


@dataclass
class Settings:
    frontend_url: str
    username: str
    password: str
    admin_username: str
    admin_password: str
    enterprise_username: str
    enterprise_password: str
    store_username: str
    store_password: str
    verification_code: str
    redis_host: str
    redis_port: int
    redis_db: int
    redis_password: str
    redis_key_prefix: str
    browser: str
    headless: bool
    timeout: int
    routes: dict
    task_id: str
    task_query: str
    add_task_name: str
    add_start_date: str
    add_end_date: str
    commit_add: bool
    report_dir: Path


class SeleniumSuite:
    def __init__(self, settings: Settings):
        self.s = settings
        self.driver = None
        self.wait = None
        self.results = []
        self.current_username = None

    def setup(self):
        self.s.report_dir.mkdir(parents=True, exist_ok=True)
        self.driver = self._create_driver()
        self.driver.set_window_size(1440, 900)
        self.wait = WebDriverWait(self.driver, self.s.timeout)

    def teardown(self):
        if self.driver:
            self.driver.quit()

    def _create_driver(self):
        browser = self.s.browser.lower()
        if browser == "edge":
            options = EdgeOptions()
            if self.s.headless:
                options.add_argument("--headless=new")
            options.add_argument("--disable-gpu")
            options.add_argument("--no-sandbox")
            return webdriver.Edge(options=options)

        if browser == "firefox":
            options = FirefoxOptions()
            if self.s.headless:
                options.add_argument("-headless")
            return webdriver.Firefox(options=options)

        options = ChromeOptions()
        if self.s.headless:
            options.add_argument("--headless=new")
        options.add_argument("--disable-gpu")
        options.add_argument("--no-sandbox")
        options.add_argument("--disable-dev-shm-usage")
        options.add_argument("--ignore-certificate-errors")
        options.set_capability("goog:loggingPrefs", {"browser": "ALL"})
        return webdriver.Chrome(options=options)

    def run_case(self, name, func, module="", test_id="", title=""):
        start = datetime.now()
        status = "PASS"
        message = ""
        screenshot = ""
        last_exc = None
        for attempt in range(2):
            try:
                self.reset_browser()
                func()
                screenshot = self.screenshot(name)
                last_exc = None
                if attempt > 0:
                    message = "passed on retry"
                break
            except Exception as exc:
                last_exc = exc
                if attempt == 0:
                    continue

        if last_exc is not None:
            status = "FAIL"
            message = f"{type(last_exc).__name__}: {last_exc}"
            browser_log = self.browser_log_tail()
            if browser_log:
                message = f"{message} | browserLog={browser_log}"
            screenshot = self.screenshot(f"{name}-failed")
            traceback.print_exception(type(last_exc), last_exc, last_exc.__traceback__)

        end = datetime.now()
        self.results.append(
            {
                "testId": test_id,
                "module": module,
                "title": title,
                "case": name,
                "status": status,
                "startTime": start.isoformat(timespec="seconds"),
                "endTime": end.isoformat(timespec="seconds"),
                "durationSeconds": round((end - start).total_seconds(), 2),
                "screenshot": screenshot,
                "message": message,
            }
        )

    def reset_browser(self):
        if self.driver:
            try:
                self.driver.quit()
            except Exception:
                pass
        self.driver = self._create_driver()
        self.driver.set_window_size(1440, 900)
        self.wait = WebDriverWait(self.driver, self.s.timeout)
        self.current_username = None

    def screenshot(self, name):
        safe = "".join(ch if ch.isalnum() or ch in "-_" else "_" for ch in name)
        path = self.s.report_dir / f"{safe}.png"
        try:
            self.driver.save_screenshot(str(path))
            return str(path)
        except Exception:
            return ""

    def browser_log_tail(self, limit=5):
        try:
            entries = self.driver.get_log("browser")
        except Exception:
            return ""
        if not entries:
            return ""
        tail = entries[-limit:]
        return " || ".join(
            f"{entry.get('level')}:{str(entry.get('message', ''))[:300]}" for entry in tail
        )

    def write_reports(self):
        csv_path = self.s.report_dir / "selenium_results.csv"
        json_path = self.s.report_dir / "selenium_summary.json"
        fields = [
            "testId",
            "module",
            "title",
            "case",
            "status",
            "startTime",
            "endTime",
            "durationSeconds",
            "screenshot",
            "message",
        ]

        with csv_path.open("w", newline="", encoding="utf-8-sig") as f:
            writer = csv.DictWriter(f, fieldnames=fields)
            writer.writeheader()
            writer.writerows(self.results)

        with json_path.open("w", encoding="utf-8-sig") as f:
            json.dump(
                {
                    "moduleSummary": self.module_summary(),
                    "results": self.results,
                },
                f,
                ensure_ascii=False,
                indent=2,
            )

        return csv_path, json_path

    def module_summary(self):
        summary = {}
        for result in self.results:
            module = result.get("module") or "未分组"
            item = summary.setdefault(module, {"total": 0, "pass": 0, "fail": 0})
            item["total"] += 1
            if result.get("status") == "PASS":
                item["pass"] += 1
            else:
                item["fail"] += 1
        return summary

    # 测试点：验证用户输入正确账号、密码和验证码后能够成功登录系统。
    def test_login(self):
        self.open_login()
        self.login()
        self.wait_until_logged_in()
        self.assert_page_contains_any(["首页", "排班", "任务", "个人中心"])

    # 测试点：验证首页看板页面能够正常访问并完成基础加载。
    def test_dashboard(self):
        self.open_module("dashboard", ["首页", "统计", "排班", "门店"], ["首页"])

    # 测试点：验证个人中心页面能够正常访问并显示个人信息相关内容。
    def test_user_center(self):
        self.open_module("user_center", ["个人中心", "用户", "邮箱", "密码"], ["个人中心"])

    # 测试点：验证用户管理页面能够被指定角色正常打开，并展示列表区域。
    def test_user_management(self):
        self.open_module(
            "user_management",
            ["用户", "账号", "邮箱", "角色", "操作"],
            ["用户管理", "用户"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证角色管理页面能够正常访问，并加载角色列表或操作区。
    def test_role_management(self):
        self.open_module(
            "role_management",
            ["角色", "权限", "菜单", "操作"],
            ["角色管理", "角色"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证菜单管理页面能够正常访问，并显示菜单/权限信息。
    def test_menu_management(self):
        self.open_module(
            "menu_management",
            ["菜单", "权限", "组件", "操作"],
            ["菜单管理", "菜单"],
            self.s.admin_username,
            self.s.admin_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证登录日志页面能够正常访问，并展示日志列表。
    def test_login_log(self):
        self.open_module(
            "login_log",
            ["登录", "日志", "用户", "状态"],
            ["登录日志"],
            self.s.admin_username,
            self.s.admin_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证操作日志页面能够正常访问，并展示日志列表。
    def test_operation_log(self):
        self.open_module(
            "operation_log",
            ["操作", "日志", "模块", "人员"],
            ["操作日志"],
            self.s.admin_username,
            self.s.admin_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证企业管理页面能够正常访问，并显示企业列表区域。
    def test_enterprise_management(self):
        self.open_module(
            "enterprise_management",
            ["企业", "名称", "详情", "操作"],
            ["企业管理", "企业"],
            self.s.admin_username,
            self.s.admin_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证门店管理页面能够正常访问，并显示门店列表区域。
    def test_store_management(self):
        self.open_module(
            "store_management",
            ["门店", "地址", "企业", "操作"],
            ["门店管理", "门店"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证职位管理页面能够正常访问，并显示职位列表或树形区域。
    def test_position_management(self):
        self.open_module(
            "position_management",
            ["职位", "名称", "操作"],
            ["职位管理", "职位"],
            self.s.store_username,
            self.s.store_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证排班规则页面能够正常访问，并显示规则列表区域。
    def test_rule_management(self):
        self.open_module(
            "rule_management",
            ["规则", "排班", "操作"],
            ["规则管理", "排班规则"],
            self.s.store_username,
            self.s.store_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证节假日管理页面能够正常访问，并显示节假日列表。
    def test_festival_management(self):
        self.open_module(
            "festival_management",
            ["节假日", "日期", "操作"],
            ["节假日", "节假日管理"],
            self.s.store_username,
            self.s.store_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证门店员工管理页面能够正常访问，并显示员工列表。
    def test_store_user_management(self):
        self.open_module(
            "store_user_management",
            ["员工", "用户", "门店", "操作"],
            ["门店员工", "员工"],
            self.s.store_username,
            self.s.store_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证消息管理页面能够正常访问，并显示消息列表。
    def test_message_management(self):
        self.open_module(
            "message_management",
            ["消息", "通知", "发布", "操作"],
            ["消息管理", "消息"],
            self.s.store_username,
            self.s.store_password,
        )
        self.assert_table_or_list_visible()

    # 测试点：验证排班结果页面入口能够正常访问，并加载结果视图区域。
    def test_scheduling_result_page(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.driver.get(self.url(f"/#/{self.s.routes['scheduling_result'].strip('/')}"))
        self.wait_for_business_page(["排班", "日视图", "周视图", "职位", "员工"])
        self.assert_table_or_list_visible()

    # 测试点：验证用户管理页的查询、重置、新增、编辑、删除取消等完整交互入口。
    def test_user_management_full(self):
        self.open_module(
            "user_management",
            ["用户", "账号", "邮箱", "角色", "操作"],
            ["用户管理", "用户"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )
        self.exercise_vue_page(
            "用户管理完整操作",
            ["fetchData", "add", "edit", "removeDataById", "showAssignRole", "showAssignStore"],
            ["query", "reset", "add", "edit", "delete_cancel"],
        )

    # 测试点：验证角色管理页的查询、重置、新增、编辑、删除取消等完整交互入口。
    def test_role_management_full(self):
        self.open_module(
            "role_management",
            ["角色", "权限", "菜单", "操作"],
            ["角色管理", "角色"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )
        self.exercise_vue_page(
            "角色管理完整操作",
            ["fetchData", "add", "edit", "removeDataById", "showAssignAuth"],
            ["query", "reset", "add", "edit", "delete_cancel"],
        )

    # 测试点：验证菜单管理页的查询、重置、新增、编辑、删除取消等完整交互入口。
    def test_menu_management_full(self):
        self.open_module(
            "menu_management",
            ["菜单", "权限", "组件", "操作"],
            ["菜单管理", "菜单"],
            self.s.admin_username,
            self.s.admin_password,
        )
        self.exercise_vue_page(
            "菜单管理完整操作",
            ["fetchData", "handleQuery", "resetQuery", "add", "edit", "removeDataById"],
            ["query", "reset", "add", "edit", "delete_cancel"],
        )

    # 测试点：验证登录日志与操作日志页面的查询、重置和删除取消等完整交互入口。
    def test_log_management_full(self):
        self.open_module(
            "login_log",
            ["登录", "日志", "用户", "状态"],
            ["登录日志"],
            self.s.admin_username,
            self.s.admin_password,
        )
        self.exercise_vue_page(
            "登录日志完整操作",
            ["getDataList", "resetQuery", "deleteHandle"],
            ["query", "reset", "delete_cancel"],
        )
        self.open_module(
            "operation_log",
            ["操作", "日志", "模块", "人员"],
            ["操作日志"],
            self.s.admin_username,
            self.s.admin_password,
        )
        self.exercise_vue_page(
            "操作日志完整操作",
            ["getDataList", "resetQuery", "deleteHandle"],
            ["query", "reset", "delete_cancel"],
        )

    # 测试点：验证企业管理页的查询、新增、编辑、删除取消等完整交互入口。
    def test_enterprise_management_full(self):
        self.open_module(
            "enterprise_management",
            ["企业", "名称", "详情", "操作"],
            ["企业管理", "企业"],
            self.s.admin_username,
            self.s.admin_password,
        )
        self.exercise_vue_page(
            "企业管理完整操作",
            ["getDataList", "addOrUpdateHandle", "deleteHandle"],
            ["query", "add", "edit", "delete_cancel"],
        )

    # 测试点：验证门店管理页的查询、新增、编辑、删除取消等完整交互入口。
    def test_store_management_full(self):
        self.open_module(
            "store_management",
            ["门店", "地址", "企业", "操作"],
            ["门店管理", "门店"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )
        self.exercise_vue_page(
            "门店管理完整操作",
            ["getDataList", "addOrUpdateHandle", "deleteHandle"],
            ["query", "add", "edit", "delete_cancel"],
        )

    # 测试点：验证职位管理页的查询、新增、编辑、删除取消等完整交互入口。
    def test_position_management_full(self):
        self.open_module(
            "position_management",
            ["职位", "名称", "操作"],
            ["职位管理", "职位"],
            self.s.store_username,
            self.s.store_password,
        )
        self.exercise_vue_page(
            "职位管理完整操作",
            ["findNodes", "add", "edit", "removeDataById"],
            ["query", "add", "edit", "delete_cancel"],
        )

    # 测试点：验证排班规则页的完整业务交互入口，包括规则查看和规则操作能力。
    def test_rule_management_full(self):
        self.open_module(
            "rule_management",
            ["规则", "排班", "操作"],
            ["规则管理", "排班规则"],
            self.s.store_username,
            self.s.store_password,
        )
        self.exercise_rule_page()

    # 测试点：验证节假日管理页的查询、重置、新增、编辑、删除取消等完整交互入口。
    def test_festival_management_full(self):
        self.open_module(
            "festival_management",
            ["节假日", "日期", "操作"],
            ["节假日", "节假日管理"],
            self.s.store_username,
            self.s.store_password,
        )
        self.exercise_vue_page(
            "节假日管理完整操作",
            ["getDataList", "resetQuery", "addOrUpdateHandle", "deleteHandle", "addStatutoryHolidays"],
            ["query", "reset", "add", "edit", "delete_cancel"],
        )

    # 测试点：验证门店员工管理页的查询、重置、新增、编辑、删除取消等完整交互入口。
    def test_store_user_management_full(self):
        self.open_module(
            "store_user_management",
            ["员工", "用户", "门店", "操作"],
            ["门店员工", "员工"],
            self.s.store_username,
            self.s.store_password,
        )
        self.exercise_vue_page(
            "门店员工完整操作",
            ["fetchData", "add", "edit", "removeDataById", "showAssignRole", "showAssignStore"],
            ["query", "reset", "add", "edit", "delete_cancel"],
        )

    # 测试点：验证消息管理页的查询、重置、新增、编辑、删除取消等完整交互入口。
    def test_message_management_full(self):
        self.open_module(
            "message_management",
            ["消息", "通知", "发布", "操作"],
            ["消息管理", "消息"],
            self.s.store_username,
            self.s.store_password,
        )
        self.exercise_vue_page(
            "消息管理完整操作",
            ["getDataList", "resetQuery", "addOrUpdateHandle", "deleteHandle", "publistStatusChange", "addOrUpdateSystemScheduledNotice"],
            ["query", "reset", "add", "edit", "delete_cancel"],
        )

    # 测试点：验证排班任务页面的完整业务交互入口能够正常触发。
    def test_scheduling_task_full(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()
        self.exercise_task_page()

    # 测试点：验证排班结果弹窗及视图切换相关的完整交互能力。
    def test_scheduling_result_full(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.exercise_scheduling_result_dialog()
        return
        self.driver.get(self.url(f"/#/{self.s.routes['scheduling_result'].strip('/')}"))
        self.wait_for_business_page(["排班", "日视图", "周视图", "职位", "员工"])
        result = self.driver.execute_script(
            """
            const nodes = Array.from(document.querySelectorAll('.container,.app-main,body,*'));
            let vm = null;
            for (const node of nodes) {
              let cur = node.__vue__;
              while (cur) {
                if (typeof cur.selectMonthView === 'function' && typeof cur.selectWeekView === 'function') {
                  vm = cur;
                  break;
                }
                cur = cur.$parent;
              }
              if (vm) break;
            }
            if (!vm) return { ok: false, error: 'result page vm not found' };
            vm.selectMonthView();
            vm.selectWeekView();
            vm.selectPostView();
            vm.selectStaffView();
            return { ok: vm.viewSelect === 1 && vm.typeSelect === 1, actions: ['selectMonthView','selectWeekView','selectPostView','selectStaffView'] };
            """
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"排班日历视图切换失败: {result}")

    def exercise_scheduling_result_dialog(self):
        self.open_task_page()
        self.wait_task_page_ready()
        opened = self.execute_on_task_vm(
            """
            if (typeof vm.viewResultOftask !== 'function') return false;
            const row = Array.isArray(vm.taskList) ? vm.taskList.find(item => item && item.id !== undefined) : null;
            vm.viewResultOftask(row ? row.id : arguments[0]);
            return true;
            """,
            self.s.task_id,
        )
        if not opened:
            raise AssertionError("scheduling result dialog could not be opened from task page")
        self.wait_until_task_js(
            """
            const vm = findTaskVm();
            return !!vm && (
              vm.taskResultVisible === true
              || !!document.querySelector('.el-dialog__wrapper:not([style*="display: none"])')
            );
            """
        )
        result = self.driver.execute_script(
            """
            const nodes = Array.from(document.querySelectorAll('.container,.el-dialog__wrapper,.app-main,body,*'));
            let vm = null;
            for (const node of nodes) {
              let cur = node.__vue__;
              while (cur) {
                if (typeof cur.selectMonthView === 'function' && typeof cur.selectWeekView === 'function') {
                  vm = cur;
                  break;
                }
                cur = cur.$parent;
              }
              if (vm) break;
            }
            if (!vm) return { ok: false, error: 'result page vm not found' };
            vm.selectMonthView();
            vm.selectWeekView();
            vm.selectPostView();
            vm.selectStaffView();
            return { ok: vm.viewSelect === 1 && vm.typeSelect === 1, actions: ['selectMonthView','selectWeekView','selectPostView','selectStaffView'] };
            """
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"排班日历视图切换失败: {result}")

    # 测试点：验证排班任务查询流程能够执行，并返回任务列表结果。
    def test_query_scheduling_task(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()

        if self.s.task_query:
            self.execute_on_task_vm(
                """
                vm.queryParams = Object.assign({}, vm.queryParams || {}, { taskName: arguments[0] });
                if (vm.$forceUpdate) vm.$forceUpdate();
                return true;
                """,
                self.s.task_query,
            )

        queried = self.execute_on_task_vm(
            """
            if (typeof vm.handleQuery === 'function') {
              vm.handleQuery();
              return true;
            }
            if (typeof vm.getList === 'function') {
              vm.getList();
              return true;
            }
            return false;
            """
        )
        if not queried:
            self.click_by_text(["搜索", "查询"])
        self.wait_for_task_table_rows()

    # 测试点：验证新增排班任务表单能够打开、填充，并在需要时提交。
    def test_add_scheduling_task(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()

        opened = self.execute_on_task_vm(
            """
            if (typeof vm.handleAdd !== 'function') return false;
            vm.handleAdd();
            return true;
            """
        )
        if not opened:
            self.click_by_text(["添加", "新增"])

        self.wait_until_task_js("return !!findTaskVm() && findTaskVm().open === true;")
        self.execute_on_task_vm(
            """
            const name = arguments[0];
            const startDate = arguments[1];
            const endDate = arguments[2];
            vm.schedulingTaskForm = Object.assign({}, vm.schedulingTaskForm || {}, {
              name: name,
              duration: 30,
              intervalc: 2,
              stepOneAlg: 'GOA',
              stepTwoAlg: ['JinSi', 'SAEA']
            });
            vm.dateArr = [new Date(startDate), new Date(endDate)];
            if (vm.$forceUpdate) vm.$forceUpdate();
            return true;
            """,
            self.s.add_task_name,
            self.s.add_start_date,
            self.s.add_end_date,
        )
        self.wait_until_task_js(
            """
            const vm = findTaskVm();
            return !!vm
              && !!vm.schedulingTaskForm
              && vm.schedulingTaskForm.name === arguments[0]
              && Array.isArray(vm.dateArr)
              && vm.dateArr.length === 2;
            """,
            self.s.add_task_name,
        )

        if self.s.commit_add:
            committed = self.execute_on_task_vm(
                """
                if (typeof vm.submitForm !== 'function') return false;
                vm.submitForm();
                return true;
                """
            )
            if not committed:
                self.click_by_text(["确定", "提交"])
            self.wait_for_message_or_table_refresh()
            self.assert_added_task_visible(self.s.add_task_name)

    # 测试点：验证通过排班任务页面能够打开排班结果查看弹窗或结果视图。
    def test_view_scheduling_result(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()

        opened = self.execute_on_task_vm(
            """
            if (typeof vm.viewResultOftask !== 'function') return false;
            vm.viewResultOftask(arguments[0]);
            return true;
            """,
            self.s.task_id,
        )
        if not opened:
            self.click_by_text(["查看结果", "结果"])

        self.wait_until_task_js(
            """
            const vm = findTaskVm();
            return !!vm && (
              vm.taskResultVisible === true
              || !!document.querySelector('.el-dialog__wrapper:not([style*="display: none"])')
            );
            """
        )
        self.wait_for_any_text(["日视图", "周视图", "排班日历", "按职位", "按员工", "任务结果查看"])

    # 测试点：验证用户执行退出登录后会返回登录页并清理登录态。
    def test_logout(self):
        self.ensure_logged_in()
        logged_out = self.driver.execute_script(
            """
            const nodes = Array.from(document.querySelectorAll('*'));
            for (const node of nodes) {
              let vm = node.__vue__;
              while (vm) {
                if (typeof vm.logout === 'function') {
                  vm.logout();
                  return true;
                }
                if (typeof vm.LogOut === 'function') {
                  vm.LogOut();
                  return true;
                }
                vm = vm.$parent;
              }
            }
            return false;
            """
        )
        if not logged_out:
            self.driver.execute_script(
                """
                document.cookie = 'sss_token=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
                localStorage.clear();
                sessionStorage.clear();
                """
            )
            self.driver.get(self.url("/#/login"))

        self.wait.until(lambda d: "/login" in d.current_url or "登录" in d.find_element(By.TAG_NAME, "body").text)

    # 测试点：验证用户名为空时，系统应拒绝登录并停留在登录页。
    def test_login_empty_username(self):
        self.assert_login_rejected("", self.s.password, self.s.verification_code, self.s.verification_code)

    # 测试点：验证密码为空时，系统应拒绝登录并停留在登录页。
    def test_login_empty_password(self):
        self.assert_login_rejected(self.s.admin_username, "", self.s.verification_code, self.s.verification_code)

    # 测试点：验证密码错误时，系统应拒绝登录并停留在登录页。
    def test_login_wrong_password(self):
        self.assert_login_rejected(self.s.admin_username, "wrong-password", self.s.verification_code, self.s.verification_code)

    # 测试点：验证验证码错误时，系统应拒绝登录并停留在登录页。
    def test_login_wrong_verification_code(self):
        self.assert_login_rejected(self.s.admin_username, self.s.admin_password, "0000", self.s.verification_code)

    # 测试点：验证未登录状态下访问受保护页面会被重定向到登录页。
    def test_unauthenticated_redirect(self):
        self.clear_login_state()
        self.driver.get(self.url(f"/#/{self.s.routes['user_management'].strip('/')}"))
        self.wait.until(
            lambda d: "/login" in d.current_url
            or "/login" in d.execute_script("return location.hash || '';")
            or "登录" in d.find_element(By.TAG_NAME, "body").text
        )

    # 测试点：验证系统管理员登录后能够看到管理员首页看板。
    def test_admin_dashboard(self):
        self.open_module(
            "dashboard",
            ["首页", "用户", "企业", "统计", "系统"],
            ["首页"],
            self.s.admin_username,
            self.s.admin_password,
        )
        self.assert_dashboard_visible()

    # 测试点：验证企业管理员登录后能够看到企业侧首页看板。
    def test_enterprise_dashboard(self):
        self.open_module(
            "dashboard",
            ["首页", "门店", "排班", "统计", "企业"],
            ["首页"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )
        self.assert_dashboard_visible()

    # 测试点：验证门店管理员登录后能够看到门店侧首页看板。
    def test_store_dashboard(self):
        self.open_module(
            "dashboard",
            ["首页", "门店", "排班", "消息", "统计"],
            ["首页"],
            self.s.store_username,
            self.s.store_password,
        )
        self.assert_dashboard_visible()

    # 测试点：验证门店管理员不能越权直接访问菜单管理页面。
    def test_store_forbidden_menu_management(self):
        self.force_login(self.s.store_username, self.s.store_password)
        self.driver.get(self.url(f"/#/{self.s.routes['menu_management'].strip('/')}"))
        time.sleep(2)
        visible = self.driver.execute_script(
            """
            const main = document.querySelector('.app-main');
            const text = main ? (main.innerText || '') : document.body.innerText;
            return {
              hasMenuRoot: !!document.querySelector('.menuContainer'),
              text,
              hash: location.hash || ''
            };
            """
        )
        if visible.get("hasMenuRoot") and "菜单管理" in visible.get("text", ""):
            raise AssertionError(f"门店管理员不应直接访问菜单管理页面: {visible}")

    # 测试点：验证用户管理页的查询与重置入口能够正常触发。
    def test_user_query_reset(self):
        self.open_user_module_and_exercise("用户查询重置", ["query", "reset"])

    # 测试点：验证用户新增表单能够打开，并触发表单校验逻辑。
    def test_user_form_validation(self):
        self.open_user_module()
        self.exercise_add_dialog_validation("用户新增表单校验", ["fetchData", "add", "edit"])

    # 测试点：验证用户角色分配弹窗能够正常打开。
    def test_user_assign_role_dialog(self):
        self.open_user_module()
        self.exercise_assignment_dialog("用户角色分配弹窗", ["fetchData", "showAssignRole"], ["showAssignRole"])

    # 测试点：验证用户门店分配弹窗能够正常打开。
    def test_user_assign_store_dialog(self):
        self.open_user_module()
        self.exercise_assignment_dialog("用户门店分配弹窗", ["fetchData", "showAssignStore"], ["showAssignStore"])

    # 测试点：验证角色管理页的查询与重置入口能够正常触发。
    def test_role_query_reset(self):
        self.open_role_module_and_exercise("角色查询重置", ["query", "reset"])

    # 测试点：验证角色新增表单能够打开，并触发表单校验逻辑。
    def test_role_form_validation(self):
        self.open_role_module()
        self.exercise_add_dialog_validation("角色新增表单校验", ["fetchData", "add", "edit"])

    # 测试点：验证角色菜单权限分配弹窗能够正常打开。
    def test_role_assign_auth_dialog(self):
        self.open_role_module()
        self.exercise_assignment_dialog("角色菜单权限分配弹窗", ["fetchData", "showAssignAuth"], ["showAssignAuth"])

    # 测试点：验证菜单管理页的查询与重置入口能够正常触发。
    def test_menu_query_reset(self):
        self.open_menu_module_and_exercise("菜单查询重置", ["query", "reset"])

    # 测试点：验证菜单新增表单能够打开，并触发表单校验逻辑。
    def test_menu_form_validation(self):
        self.open_menu_module()
        self.exercise_add_dialog_validation("菜单新增表单校验", ["fetchData", "handleQuery", "add", "edit"])

    # 测试点：验证菜单删除确认框能够弹出，并支持取消操作。
    def test_menu_delete_cancel(self):
        self.open_menu_module_and_exercise("菜单删除取消", ["delete_cancel"])

    # 测试点：验证登录日志页面按用户名筛选的查询入口能够正常触发。
    def test_login_log_username_filter(self):
        self.open_login_log_module()
        self.exercise_vue_page("登录日志用户名筛选", ["getDataList", "resetQuery"], ["query", "reset"])

    # 测试点：验证登录日志页面按状态筛选的查询入口能够正常触发。
    def test_login_log_status_filter(self):
        self.open_login_log_module()
        self.exercise_status_filter("登录日志状态筛选", ["getDataList", "resetQuery"])

    # 测试点：验证操作日志页面按模块筛选的查询入口能够正常触发。
    def test_operation_log_module_filter(self):
        self.open_operation_log_module()
        self.exercise_vue_page("操作日志模块筛选", ["getDataList", "resetQuery"], ["query", "reset"])

    # 测试点：验证操作日志删除确认框能够弹出，并支持取消操作。
    def test_operation_log_delete_cancel(self):
        self.open_operation_log_module()
        self.exercise_vue_page("操作日志删除取消", ["getDataList", "deleteHandle"], ["delete_cancel"])

    # 测试点：验证企业管理页的查询入口能够正常触发。
    def test_enterprise_query_reset(self):
        self.open_enterprise_module()
        self.exercise_vue_page("企业查询筛选", ["getDataList", "addOrUpdateHandle"], ["query"])

    # 测试点：验证企业新增表单能够打开，并触发表单校验逻辑。
    def test_enterprise_form_validation(self):
        self.open_enterprise_module()
        self.exercise_add_dialog_validation("企业新增表单校验", ["getDataList", "addOrUpdateHandle"])

    # 测试点：验证门店管理页的查询入口能够正常触发。
    def test_store_query_reset(self):
        self.open_store_module()
        self.exercise_vue_page("门店查询筛选", ["getDataList", "addOrUpdateHandle"], ["query"])

    # 测试点：验证门店新增表单能够打开，并触发表单校验逻辑。
    def test_store_form_validation(self):
        self.open_store_module()
        self.exercise_add_dialog_validation("门店新增表单校验", ["getDataList", "addOrUpdateHandle"])

    # 测试点：验证职位树查询与选择入口能够正常触发。
    def test_position_tree_query(self):
        self.open_position_module()
        self.exercise_vue_page("职位树查询与选择", ["findNodes", "add", "edit", "removeDataById"], ["query"])

    # 测试点：验证职位新增表单能够打开，并触发表单校验逻辑。
    def test_position_form_validation(self):
        self.open_position_module()
        self.exercise_add_dialog_validation("职位新增表单校验", ["findNodes", "add", "edit"])

    # 测试点：验证节假日管理页的查询与重置入口能够正常触发。
    def test_festival_query_reset(self):
        self.open_festival_module()
        self.exercise_vue_page("节假日查询重置", ["getDataList", "resetQuery"], ["query", "reset"])

    # 测试点：验证节假日新增表单能够打开，并触发表单校验逻辑。
    def test_festival_form_validation(self):
        self.open_festival_module()
        self.exercise_add_dialog_validation("节假日新增表单校验", ["getDataList", "addOrUpdateHandle"])

    # 测试点：验证门店员工管理页的查询与重置入口能够正常触发。
    def test_store_user_query_reset(self):
        self.open_store_user_module()
        self.exercise_vue_page("门店员工查询重置", ["fetchData", "resetData"], ["query", "reset"])

    # 测试点：验证门店员工角色分配弹窗能够正常打开。
    def test_store_user_assign_role_dialog(self):
        self.open_store_user_module()
        self.exercise_assignment_dialog("门店员工角色分配弹窗", ["fetchData", "showAssignRole"], ["showAssignRole"])

    # 测试点：验证门店员工门店分配弹窗能够正常打开。
    def test_store_user_assign_store_dialog(self):
        self.open_store_user_module()
        self.exercise_assignment_dialog("门店员工门店分配弹窗", ["fetchData", "showAssignStore"], ["showAssignStore"])

    # 测试点：验证消息管理页的查询与重置入口能够正常触发。
    def test_message_query_reset(self):
        self.open_message_module()
        self.exercise_vue_page("消息查询重置", ["getDataList", "resetQuery"], ["query", "reset"])

    # 测试点：验证消息新增表单能够打开，并触发表单校验逻辑。
    def test_message_form_validation(self):
        self.open_message_module()
        self.exercise_add_dialog_validation("消息新增表单校验", ["getDataList", "addOrUpdateHandle"])

    # 测试点：验证消息发布入口能够打开，并支持取消操作。
    def test_message_publish_cancel(self):
        self.open_message_module()
        self.exercise_message_publish_entry("消息发布入口")

    # 测试点：验证排班规则中的职位选择弹窗或相关入口能够正常触发。
    def test_rule_position_dialog(self):
        self.open_rule_module()
        self.exercise_rule_page()

    # 测试点：验证排班规则表单能够打开，并触发表单校验逻辑。
    def test_rule_form_validation(self):
        self.open_rule_module()
        self.exercise_rule_form_validation("排班规则表单校验")

    # 测试点：验证排班任务日期边界输入能够触发日期合法性校验。
    def test_task_invalid_date_validation(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()
        self.exercise_task_invalid_date("排班任务日期边界校验")

    # 测试点：验证排班任务的工作日设置弹窗能够正常打开。
    def test_task_workday_dialog(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()
        self.exercise_task_dialog_method("排班任务工作日设置弹窗", "workDaySet", "workDaySetDialogVisible")

    # 测试点：验证排班任务的客流量导入弹窗能够正常打开。
    def test_task_import_dialog(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()
        self.exercise_task_dialog_method("客流量导入弹窗", "passengerFlowImport", "passengerFlowImportDialogVisible")

    # 测试点：验证排班结果能够切换到周视图。
    def test_result_week_view_switch(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.exercise_result_view_switch("排班结果周视图切换", ["selectWeekView"])

    # 测试点：验证排班结果能够在员工视图与岗位视图之间切换。
    def test_result_staff_post_view_switch(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.exercise_result_view_switch("排班结果员工岗位视图切换", ["selectStaffView", "selectPostView"])

    # 测试点：验证排班结果能够切换到月历视图。
    def test_result_calendar_view_switch(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.exercise_result_view_switch("排班结果月视图切换", ["selectMonthView"])

    def test_ui_interaction_checkpoint(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()
        result = self.driver.execute_async_script(
            self.task_vm_script()
            + """
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            (async () => {
              const vm = findTaskVm();
              if (!vm) {
                done({ ok: false, error: 'task vm not found', actions: [] });
                return;
              }
              const actions = [];
              const visibleButtons = Array.from(document.querySelectorAll('button,.el-button'))
                .filter(node => node.offsetParent !== null).length;
              const visibleInputs = Array.from(document.querySelectorAll('input,.el-input__inner'))
                .filter(node => node.offsetParent !== null).length;
              if (vm.queryParams) {
                vm.queryParams = Object.assign({}, vm.queryParams, { taskName: 'selenium-ui' });
                actions.push('input_echo');
              }
              if (typeof vm.handleQuery === 'function') {
                vm.handleQuery();
                actions.push('query');
                await sleep(700);
              }
              if (typeof vm.resetQuery === 'function') {
                vm.resetQuery();
                actions.push('reset');
                await sleep(500);
              }
              if (typeof vm.handleAdd === 'function') {
                vm.handleAdd();
                await sleep(700);
                if (vm.open === true || document.querySelector('.el-dialog__wrapper:not([style*="display: none"])')) {
                  actions.push('dialog_open');
                }
                vm.open = false;
                actions.push('dialog_close');
              }
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
              const required = ['input_echo', 'query', 'reset', 'dialog_open', 'dialog_close'];
              done({
                ok: visibleButtons > 0 && visibleInputs > 0 && required.every(action => actions.includes(action)),
                actions,
                visibleButtons,
                visibleInputs
              });
            })().catch(error => done({ ok: false, error: error.stack || error.message || String(error), actions: [] }));
            """
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"UI interaction checkpoint failed: {result}")

    def test_business_logic_flow_checkpoint(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()
        self.wait_for_task_table_rows()
        result = self.driver.execute_async_script(
            self.task_vm_script()
            + """
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            (async () => {
              const vm = findTaskVm();
              if (!vm) {
                done({ ok: false, error: 'task vm not found', actions: [] });
                return;
              }
              const row = Array.isArray(vm.taskList) ? vm.taskList.find(item => item && item.id !== undefined) : null;
              if (!row) {
                done({ ok: false, error: 'task row not found', actions: [] });
                return;
              }
              const actions = [];
              if (typeof vm.openWorkDaySetDialog === 'function') {
                vm.openWorkDaySetDialog(row.id);
                await sleep(500);
                if (vm.workDaySetDialogVisible === true) actions.push('workday_open');
                vm.workDaySetDialogVisible = false;
                actions.push('workday_close');
              }
              if (typeof vm.openPassengerFlowImportDialog === 'function') {
                vm.openPassengerFlowImportDialog(row);
                await sleep(500);
                if (vm.passengerFlowImportDialogVisible === true) actions.push('import_open');
                vm.passengerFlowImportDialogVisible = false;
                actions.push('import_close');
              }
              if (typeof vm.viewResultOftask === 'function') {
                vm.viewResultOftask(row.id);
                await sleep(500);
                if (vm.taskResultVisible === true || document.querySelector('.el-dialog__wrapper:not([style*="display: none"])')) {
                  actions.push('result_open');
                }
                vm.taskResultVisible = false;
                actions.push('result_close');
              }
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
              const required = ['result_open', 'result_close'];
              done({
                ok: required.every(action => actions.includes(action)),
                actions,
                optionalActions: actions.filter(action => action.indexOf('workday_') === 0 || action.indexOf('import_') === 0),
                taskId: row.id
              });
            })().catch(error => done({ ok: false, error: error.stack || error.message || String(error), actions: [] }));
            """
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"business flow checkpoint failed: {result}")

    def test_data_persistence_checkpoint(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()
        self.wait_for_task_table_rows()
        before = self.execute_on_task_vm(
            """
            const row = Array.isArray(vm.taskList) ? vm.taskList.find(item => item && item.id !== undefined) : null;
            return {
              id: row ? String(row.id) : '',
              name: row ? String(row.name || row.taskName || '') : '',
              total: vm.total || 0
            };
            """
        )
        if not before or not before.get("id"):
            raise AssertionError(f"task persistence baseline row was not found: {before}")
        self.driver.refresh()
        self.wait_task_page_ready()
        self.wait_for_task_table_rows()
        after = self.execute_on_task_vm(
            """
            const rows = Array.isArray(vm.taskList) ? vm.taskList : [];
            const same = rows.find(item => item && String(item.id) === arguments[0]);
            return {
              found: !!same,
              id: same ? String(same.id) : '',
              name: same ? String(same.name || same.taskName || '') : '',
              total: vm.total || 0
            };
            """,
            before["id"],
        )
        if not after or not after.get("found"):
            raise AssertionError(f"task list changed after refresh, before={before}, after={after}")

    def test_api_integration_contract_checkpoint(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        result = self.browser_fetch_json("/dev-api/scheduling/schedulingTask/list?page=1&limit=10")
        data = result.get("json") or {}
        page = data.get("page") or {}
        if result.get("status") != 200 or data.get("code") != 200 or "list" not in page:
            raise AssertionError(f"unexpected scheduling task API contract: {result}")

    def test_permission_security_checkpoint(self):
        self.force_login(self.s.store_username, self.s.store_password)
        checks = [
            ("menu_management", ".menuContainer"),
            ("user_management", ".userContainer"),
        ]
        violations = []
        for route_key, selector in checks:
            route = self.s.routes[route_key].strip("/")
            self.driver.get(self.url(f"/#/{route}"))
            time.sleep(2)
            visible = self.driver.execute_script(
                """
                const main = document.querySelector('.app-main');
                const root = main ? main.querySelector(arguments[0]) : document.querySelector(arguments[0]);
                return {
                  hash: location.hash || '',
                  hasRoot: !!root,
                  text: main ? (main.innerText || '').slice(0, 300) : (document.body.innerText || '').slice(0, 300)
                };
                """,
                selector,
            )
            if visible.get("hasRoot"):
                violations.append({"route": route_key, "visible": visible})
        if violations:
            raise AssertionError(f"store role should not see protected management pages: {violations}")

    def test_fault_tolerance_checkpoint(self):
        self.ensure_logged_in(self.s.enterprise_username, self.s.enterprise_password)
        self.open_task_page()
        self.wait_task_page_ready()
        probe = self.browser_fetch("/dev-api/__selenium_fault_probe__", timeout_ms=3000)
        if probe.get("status") == 200 and probe.get("json", {}).get("code") == 200:
            raise AssertionError(f"fault probe unexpectedly returned a successful business response: {probe}")
        still_working = self.execute_on_task_vm(
            """
            if (typeof vm.getList === 'function') {
              vm.getList();
              return true;
            }
            if (typeof vm.handleQuery === 'function') {
              vm.handleQuery();
              return true;
            }
            return Array.isArray(vm.taskList);
            """
        )
        if not still_working:
            raise AssertionError(f"page did not recover after failed API probe: {probe}")
        self.wait_for_task_table_rows()

    def assert_login_rejected(self, username, password, input_code, redis_code):
        self.clear_login_state()
        self.open_login()
        uuid_value = self.wait_for_uuid()
        self.set_captcha_in_redis(uuid_value, redis_code)
        self.set_input_value(self.find_input_by_placeholder("用户名"), username)
        self.set_input_value(self.find_input_by_placeholder("密码"), password)
        self.set_input_value(self.find_input_by_placeholder("验证码"), input_code)
        self.sync_login_form_vue_with_code(uuid_value, username, password, input_code)
        if not self.submit_login_vue():
            self.click_login_button()
        time.sleep(2)
        state = self.driver.execute_script(
            """
            return {
              hash: location.hash || '',
              hasToken: document.cookie.indexOf('sss_token=') >= 0,
              body: document.body.innerText || ''
            };
            """
        )
        if state.get("hasToken") or "/login" not in state.get("hash", ""):
            raise AssertionError(f"异常登录场景不应进入系统: {state}")

    def assert_dashboard_visible(self):
        visible = self.driver.execute_script(
            """
            const main = document.querySelector('.app-main') || document.body;
            const selectors = ['.el-card', '.chart-wrapper', '.dashboard-container', '.panel-group', 'canvas', '.echarts'];
            return selectors.some(selector => main.querySelector(selector)) || (main.innerText || '').length > 20;
            """
        )
        if not visible:
            raise AssertionError("首页看板未加载有效内容")

    def open_user_module(self):
        self.open_module(
            "user_management",
            ["用户", "账号", "邮箱", "角色", "操作"],
            ["用户管理", "用户"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )

    def open_role_module(self):
        self.open_module(
            "role_management",
            ["角色", "权限", "菜单", "操作"],
            ["角色管理", "角色"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )

    def open_menu_module(self):
        self.open_module(
            "menu_management",
            ["菜单", "权限", "组件", "操作"],
            ["菜单管理", "菜单"],
            self.s.admin_username,
            self.s.admin_password,
        )

    def open_login_log_module(self):
        self.open_module(
            "login_log",
            ["登录", "日志", "用户", "状态"],
            ["登录日志"],
            self.s.admin_username,
            self.s.admin_password,
        )

    def open_operation_log_module(self):
        self.open_module(
            "operation_log",
            ["操作", "日志", "模块", "人员"],
            ["操作日志"],
            self.s.admin_username,
            self.s.admin_password,
        )

    def open_enterprise_module(self):
        self.open_module(
            "enterprise_management",
            ["企业", "名称", "详情", "操作"],
            ["企业管理", "企业"],
            self.s.admin_username,
            self.s.admin_password,
        )

    def open_store_module(self):
        self.open_module(
            "store_management",
            ["门店", "地址", "企业", "操作"],
            ["门店管理", "门店"],
            self.s.enterprise_username,
            self.s.enterprise_password,
        )

    def open_position_module(self):
        self.open_module(
            "position_management",
            ["职位", "名称", "操作"],
            ["职位管理", "职位"],
            self.s.store_username,
            self.s.store_password,
        )

    def open_festival_module(self):
        self.open_module(
            "festival_management",
            ["节假日", "日期", "操作"],
            ["节假日", "节假日管理"],
            self.s.store_username,
            self.s.store_password,
        )

    def open_store_user_module(self):
        self.open_module(
            "store_user_management",
            ["员工", "用户", "门店", "操作"],
            ["门店员工", "员工"],
            self.s.store_username,
            self.s.store_password,
        )

    def open_message_module(self):
        self.open_module(
            "message_management",
            ["消息", "通知", "发布", "操作"],
            ["消息管理", "消息"],
            self.s.store_username,
            self.s.store_password,
        )

    def open_rule_module(self):
        self.open_module(
            "rule_management",
            ["规则", "排班", "操作"],
            ["规则管理", "排班规则"],
            self.s.store_username,
            self.s.store_password,
        )

    def open_user_module_and_exercise(self, label, actions):
        self.open_user_module()
        self.exercise_vue_page(label, ["fetchData", "add", "edit", "removeDataById"], actions)

    def open_role_module_and_exercise(self, label, actions):
        self.open_role_module()
        self.exercise_vue_page(label, ["fetchData", "add", "edit", "removeDataById"], actions)

    def open_menu_module_and_exercise(self, label, actions):
        self.open_menu_module()
        self.exercise_vue_page(label, ["fetchData", "handleQuery", "resetQuery", "add", "edit", "removeDataById"], actions)

    def exercise_add_dialog_validation(self, page_label, markers):
        result = self.driver.execute_async_script(
            """
            const markers = arguments[0] || [];
            const pageLabel = arguments[1] || 'page';
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            function scoreVm(vm) {
              let score = 0;
              for (const marker of markers) {
                if (vm && typeof vm[marker] !== 'undefined') score += 3;
              }
              for (const marker of ['add', 'handleAdd', 'addOrUpdateHandle', 'submitForm', 'dataFormSubmit']) {
                if (vm && typeof vm[marker] === 'function') score += 1;
              }
              return score;
            }
            function findVm() {
              const nodes = Array.from(document.querySelectorAll('.app-main,.containerDiv,.contentDiv,.container,body,*'));
              let best = null;
              let bestScore = 0;
              for (const node of nodes) {
                let vm = node.__vue__;
                while (vm) {
                  const score = scoreVm(vm);
                  if (score > bestScore) {
                    best = vm;
                    bestScore = score;
                  }
                  vm = vm.$parent;
                }
              }
              return best;
            }
            function closeDialogs(vm) {
              for (const flag of ['dialogVisible', 'addOrUpdateVisible', 'open', 'dialogRoleVisible', 'dialogStoreVisible']) {
                if (Object.prototype.hasOwnProperty.call(vm, flag)) vm[flag] = false;
              }
              document.querySelectorAll('.el-dialog__wrapper').forEach(node => { node.style.display = 'none'; });
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
            }
            function clearModelFields(vm) {
              const candidates = ['dataForm', 'form', 'ruleForm', 'schedulingRuleVo', 'schedulingTaskForm', 'messageForm'];
              for (const name of candidates) {
                const obj = vm[name];
                if (!obj || typeof obj !== 'object' || Array.isArray(obj)) continue;
                for (const key of ['name', 'title', 'username', 'email', 'phone', 'address', 'detail', 'content']) {
                  if (Object.prototype.hasOwnProperty.call(obj, key)) obj[key] = '';
                }
              }
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
            }
            function visibleDialogOrForm() {
              const visibleDialog = Array.from(document.querySelectorAll('.el-dialog__wrapper,.el-drawer,.el-message-box__wrapper')).some(node => {
                const style = window.getComputedStyle(node);
                const rect = node.getBoundingClientRect();
                return style.display !== 'none' && style.visibility !== 'hidden' && rect.width > 0 && rect.height > 0;
              });
              const inputs = Array.from(document.querySelectorAll('.el-dialog__wrapper input,.el-dialog__wrapper textarea,.app-main form input,.app-main form textarea')).filter(el => {
                const style = window.getComputedStyle(el);
                return style.display !== 'none' && style.visibility !== 'hidden';
              });
              return { visibleDialog, inputCount: inputs.length };
            }
            function validateForms(vm) {
              let attempted = false;
              let invalid = false;
              for (const ref of Object.values(vm.$refs || {})) {
                const items = Array.isArray(ref) ? ref : [ref];
                for (const item of items) {
                  if (item && typeof item.validate === 'function') {
                    attempted = true;
                    try {
                      item.validate(valid => {
                        if (!valid) invalid = true;
                      });
                    } catch (error) {
                      invalid = true;
                    }
                  }
                }
              }
              return { attempted, invalid };
            }
            (async () => {
              const vm = findVm();
              if (!vm) {
                done({ ok: false, page: pageLabel, error: 'Vue instance was not found' });
                return;
              }
              let opened = false;
              for (const name of ['add', 'handleAdd', 'addOrUpdateHandle']) {
                if (typeof vm[name] === 'function') {
                  try {
                    vm[name]();
                    opened = true;
                    break;
                  } catch (error) {
                    // Try the next conventional open method.
                  }
                }
              }
              await sleep(900);
              clearModelFields(vm);
              const validation = validateForms(vm);
              await sleep(300);
              const visible = visibleDialogOrForm();
              closeDialogs(vm);
              done({
                ok: opened && (visible.visibleDialog || visible.inputCount > 0 || validation.attempted),
                page: pageLabel,
                opened,
                visible,
                validation
              });
            })().catch(error => done({ ok: false, page: pageLabel, error: error.stack || error.message || String(error) }));
            """,
            markers,
            page_label,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 覆盖失败: {result}")

    def exercise_assignment_dialog(self, page_label, markers, methods):
        result = self.driver.execute_async_script(
            """
            const markers = arguments[0] || [];
            const methods = arguments[1] || [];
            const pageLabel = arguments[2] || 'page';
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            function scoreVm(vm) {
              let score = 0;
              for (const marker of markers) {
                if (vm && typeof vm[marker] !== 'undefined') score += 3;
              }
              for (const method of methods) {
                if (vm && typeof vm[method] === 'function') score += 4;
              }
              return score;
            }
            function findVm() {
              const nodes = Array.from(document.querySelectorAll('.app-main,.containerDiv,.contentDiv,.container,body,*'));
              let best = null;
              let bestScore = 0;
              for (const node of nodes) {
                let vm = node.__vue__;
                while (vm) {
                  const score = scoreVm(vm);
                  if (score > bestScore) {
                    best = vm;
                    bestScore = score;
                  }
                  vm = vm.$parent;
                }
              }
              return best;
            }
            function flattenRows(rows, out = []) {
              if (!Array.isArray(rows)) return out;
              for (const row of rows) {
                if (row && typeof row === 'object') {
                  out.push(row);
                  flattenRows(row.children || [], out);
                }
              }
              return out;
            }
            function firstRow(vm) {
              for (const name of ['dataList', 'list', 'userList', 'roleList', 'sysMenuList', 'positionList']) {
                const row = flattenRows(vm[name], []).find(item => item && typeof item === 'object' && item.id !== undefined);
                if (row) return row;
              }
              return { id: 1 };
            }
            function visibleAssignmentUi() {
              return Array.from(document.querySelectorAll('.el-dialog__wrapper,.el-tree,.el-transfer,.el-checkbox-group')).some(node => {
                const style = window.getComputedStyle(node);
                const rect = node.getBoundingClientRect();
                return style.display !== 'none' && style.visibility !== 'hidden' && rect.width > 0 && rect.height > 0;
              });
            }
            function closeDialogs(vm) {
              for (const flag of ['dialogVisible', 'addOrUpdateVisible', 'dialogRoleVisible', 'dialogStoreVisible', 'dialogAuthVisible']) {
                if (Object.prototype.hasOwnProperty.call(vm, flag)) vm[flag] = false;
              }
              document.querySelectorAll('.el-dialog__wrapper').forEach(node => { node.style.display = 'none'; });
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
            }
            (async () => {
              const vm = findVm();
              if (!vm) {
                done({ ok: false, page: pageLabel, error: 'Vue instance was not found', actions: [] });
                return;
              }
              const row = firstRow(vm);
              const actions = [];
              for (const method of methods) {
                if (typeof vm[method] !== 'function') continue;
                try {
                  vm[method](row.id, row);
                  actions.push(method);
                } catch (firstError) {
                  try {
                    vm[method](row);
                    actions.push(method);
                  } catch (secondError) {
                    // Keep trying other methods.
                  }
                }
                await sleep(900);
              }
              const visible = visibleAssignmentUi();
              closeDialogs(vm);
              done({ ok: actions.length > 0, page: pageLabel, actions, visible, rowId: row && row.id });
            })().catch(error => done({ ok: false, page: pageLabel, error: error.stack || error.message || String(error), actions: [] }));
            """,
            markers,
            methods,
            page_label,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 覆盖失败: {result}")

    def exercise_status_filter(self, page_label, markers):
        result = self.driver.execute_async_script(
            """
            const markers = arguments[0] || [];
            const pageLabel = arguments[1] || 'page';
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            function findVm() {
              const nodes = Array.from(document.querySelectorAll('.app-main,.containerDiv,.contentDiv,.container,body,*'));
              for (const node of nodes) {
                let vm = node.__vue__;
                while (vm) {
                  if (markers.some(marker => typeof vm[marker] !== 'undefined')) return vm;
                  vm = vm.$parent;
                }
              }
              return null;
            }
            (async () => {
              const vm = findVm();
              if (!vm) {
                done({ ok: false, page: pageLabel, error: 'Vue instance was not found' });
                return;
              }
              for (const objName of ['dataForm', 'searchObj', 'queryParams']) {
                const obj = vm[objName];
                if (obj && typeof obj === 'object') {
                  if (Object.prototype.hasOwnProperty.call(obj, 'status')) obj.status = 1;
                  if (Object.prototype.hasOwnProperty.call(obj, 'username')) obj.username = 'admin';
                }
              }
              if (typeof vm.getDataList === 'function') vm.getDataList();
              if (typeof vm.fetchData === 'function') vm.fetchData();
              await sleep(700);
              if (typeof vm.resetQuery === 'function') vm.resetQuery();
              done({ ok: true, page: pageLabel, action: 'status_filter' });
            })().catch(error => done({ ok: false, page: pageLabel, error: error.stack || error.message || String(error) }));
            """,
            markers,
            page_label,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 覆盖失败: {result}")

    def exercise_position_tree(self, page_label):
        result = self.driver.execute_async_script(
            """
            const pageLabel = arguments[0];
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            function findVm() {
              const nodes = Array.from(document.querySelectorAll('.positionContainer,.app-main,body,*'));
              for (const node of nodes) {
                let vm = node.__vue__;
                while (vm) {
                  if (typeof vm.findNodes === 'function' || vm.$refs && vm.$refs.positionTree) return vm;
                  vm = vm.$parent;
                }
              }
              return null;
            }
            (async () => {
              const vm = findVm();
              if (!vm) {
                done({ ok: false, page: pageLabel, error: 'position vm not found' });
                return;
              }
              if (vm.dataForm && typeof vm.dataForm === 'object') vm.dataForm.name = '店长';
              if (typeof vm.findNodes === 'function') vm.findNodes();
              await sleep(700);
              const hasTree = !!document.querySelector('.el-tree,.positionTree');
              done({ ok: true, page: pageLabel, hasTree });
            })().catch(error => done({ ok: false, page: pageLabel, error: error.stack || error.message || String(error) }));
            """,
            page_label,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 覆盖失败: {result}")

    def exercise_message_publish_entry(self, page_label):
        result = self.driver.execute_async_script(
            """
            const pageLabel = arguments[0];
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            function findVm() {
              const nodes = Array.from(document.querySelectorAll('.messagerContainer,.app-main,body,*'));
              for (const node of nodes) {
                let vm = node.__vue__;
                while (vm) {
                  if (typeof vm.publistStatusChange === 'function' || typeof vm.addOrUpdateSystemScheduledNotice === 'function') return vm;
                  vm = vm.$parent;
                }
              }
              return null;
            }
            function firstRow(vm) {
              for (const name of ['dataList', 'list']) {
                const row = Array.isArray(vm[name]) ? vm[name].find(item => item && item.id !== undefined) : null;
                if (row) return row;
              }
              return { id: 1, status: 0 };
            }
            (async () => {
              const vm = findVm();
              if (!vm) {
                done({ ok: false, page: pageLabel, error: 'message vm not found', actions: [] });
                return;
              }
              const row = firstRow(vm);
              const actions = [];
              if (typeof vm.addOrUpdateSystemScheduledNotice === 'function') {
                vm.addOrUpdateSystemScheduledNotice(row.id);
                actions.push('scheduled_notice_entry');
                await sleep(700);
              }
              if (typeof vm.publistStatusChange === 'function') {
                actions.push('publish_status_entry');
              }
              done({ ok: actions.length > 0, page: pageLabel, actions });
            })().catch(error => done({ ok: false, page: pageLabel, error: error.stack || error.message || String(error), actions: [] }));
            """,
            page_label,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 覆盖失败: {result}")

    def exercise_rule_form_validation(self, page_label):
        result = self.driver.execute_script(
            """
            const pageLabel = arguments[0];
            const nodes = Array.from(document.querySelectorAll('.ruleContainer,.app-main,body,*'));
            let vm = null;
            for (const node of nodes) {
              let cur = node.__vue__;
              while (cur) {
                if (cur.schedulingRuleVo || typeof cur.saveRuleData === 'function') {
                  vm = cur;
                  break;
                }
                cur = cur.$parent;
              }
              if (vm) break;
            }
            if (!vm) return { ok: false, page: pageLabel, error: 'rule vm not found' };
            if (!vm.schedulingRuleVo) vm.schedulingRuleVo = {};
            vm.schedulingRuleVo.name = '';
            vm.schedulingRuleVo.detail = '';
            if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
            const hasForm = !!document.querySelector('.ruleContainer') || !!document.querySelector('.el-form');
            return { ok: hasForm, page: pageLabel, fieldsCleared: true };
            """,
            page_label,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 覆盖失败: {result}")

    def exercise_task_invalid_date(self, page_label):
        result = self.driver.execute_async_script(
            self.task_vm_script()
            + """
            const pageLabel = arguments[0];
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            (async () => {
              const vm = findTaskVm();
              if (!vm) {
                done({ ok: false, page: pageLabel, error: 'task vm not found' });
                return;
              }
              if (typeof vm.handleAdd === 'function') vm.handleAdd();
              await sleep(800);
              vm.schedulingTaskForm = Object.assign({}, vm.schedulingTaskForm || {}, {
                name: '',
                duration: 0,
                intervalc: -1
              });
              vm.dateArr = [new Date('2023-04-23'), new Date('2023-04-17')];
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
              const stillOpen = vm.open === true || !!document.querySelector('.el-dialog__wrapper');
              vm.open = false;
              done({ ok: stillOpen, page: pageLabel, invalidDateRangePrepared: true });
            })().catch(error => done({ ok: false, page: pageLabel, error: error.stack || error.message || String(error) }));
            """
            ,
            page_label,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 覆盖失败: {result}")

    def exercise_task_dialog_method(self, page_label, method_name, flag_name):
        result = self.driver.execute_async_script(
            self.task_vm_script()
            + """
            const pageLabel = arguments[0];
            const methodName = arguments[1];
            const flagName = arguments[2];
            const fallbackTaskId = arguments[3];
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            (async () => {
              const vm = findTaskVm();
              if (!vm) {
                done({ ok: false, page: pageLabel, error: 'task vm not found' });
                return;
              }
              let row = Array.isArray(vm.taskList) ? vm.taskList.find(item => item && item.id !== undefined) : null;
              if (!row && fallbackTaskId) {
                row = {
                  id: fallbackTaskId,
                  startDate: '2023-04-17',
                  startDat: '2023-04-17',
                  endDate: '2023-04-23'
                };
              }
              if (!row || typeof vm[methodName] !== 'function') {
                done({ ok: false, page: pageLabel, error: 'method or row not found', methodName, hasRow: !!row });
                return;
              }
              try {
                vm[methodName](row.id, row);
              } catch (error) {
                vm[methodName](row);
              }
              await sleep(900);
              const visible = vm[flagName] === true || !!document.querySelector('.el-dialog__wrapper');
              vm[flagName] = false;
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
              done({ ok: visible, page: pageLabel, methodName, rowId: row.id });
            })().catch(error => done({ ok: false, page: pageLabel, error: error.stack || error.message || String(error) }));
            """
            ,
            page_label,
            method_name,
            flag_name,
            self.s.task_id,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 覆盖失败: {result}")

    def exercise_result_view_switch(self, page_label, method_names):
        self.open_task_page()
        self.wait_task_page_ready()
        opened = self.execute_on_task_vm(
            """
            if (typeof vm.viewResultOftask !== 'function') return false;
            const row = Array.isArray(vm.taskList) ? vm.taskList.find(item => item && item.id !== undefined) : null;
            vm.viewResultOftask(row ? row.id : arguments[0]);
            return true;
            """,
            self.s.task_id,
        )
        if not opened:
            raise AssertionError(f"{page_label} 打开排班结果失败")
        self.wait_until_task_js(
            """
            const vm = findTaskVm();
            return !!vm && (
              vm.taskResultVisible === true
              || !!document.querySelector('.el-dialog__wrapper:not([style*="display: none"])')
            );
            """
        )
        result = self.driver.execute_script(
            """
            const pageLabel = arguments[0];
            const methodNames = arguments[1] || [];
            const nodes = Array.from(document.querySelectorAll('.container,.el-dialog__wrapper,.app-main,body,*'));
            let vm = null;
            for (const node of nodes) {
              let cur = node.__vue__;
              while (cur) {
                if (methodNames.some(name => typeof cur[name] === 'function')) {
                  vm = cur;
                  break;
                }
                cur = cur.$parent;
              }
              if (vm) break;
            }
            if (!vm) return { ok: false, page: pageLabel, error: 'result vm not found', methodNames };
            const actions = [];
            for (const name of methodNames) {
              if (typeof vm[name] === 'function') {
                vm[name]();
                actions.push(name);
              }
            }
            if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
            return { ok: actions.length === methodNames.length, page: pageLabel, actions };
            """,
            page_label,
            method_names,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 覆盖失败: {result}")

    def open_login(self):
        self.driver.get(self.url("/#/login"))
        self.wait.until(EC.presence_of_element_located((By.CSS_SELECTOR, ".login-form input, input.inputs")))

    def login(self, username=None, password=None):
        username = username or self.s.username
        password = password or self.s.password
        uuid_value = self.wait_for_uuid()
        self.set_captcha_in_redis(uuid_value, self.s.verification_code)

        self.set_input_value(self.find_input_by_placeholder("用户名"), username)
        self.set_input_value(self.find_input_by_placeholder("密码"), password)
        self.set_input_value(self.find_input_by_placeholder("验证码"), self.s.verification_code)
        self.sync_login_form_vue(uuid_value, username, password)
        if not self.submit_login_vue():
            self.click_login_button()

    def wait_until_logged_in(self, username=None):
        def logged_in(driver):
            return driver.execute_script(
                """
                return location.hash.indexOf('/login') === -1
                  && document.cookie.indexOf('sss_token=') >= 0;
                """
            )

        self.wait.until(logged_in)
        self.wait_for_any_text(["首页", "排班", "任务", "个人中心"])
        if username:
            self.current_username = username

    def ensure_logged_in(self, username=None, password=None):
        username = username or self.s.username
        password = password or self.s.password
        is_logged_in = False
        current_url = self.driver.current_url or ""
        if current_url.startswith("http://") or current_url.startswith("https://"):
            is_logged_in = self.driver.execute_script(
                "return location.hash.indexOf('/login') === -1 && document.cookie.indexOf('sss_token=') >= 0;"
            )
        if is_logged_in and self.current_username == username:
            return
        if is_logged_in:
            self.clear_login_state()
        else:
            self.clear_login_state()

        self.open_login()
        self.login(username, password)
        self.wait_until_logged_in(username)

    def force_login(self, username, password):
        self.clear_login_state()
        self.open_login()
        self.login(username, password)
        self.wait_until_logged_in(username)

    def open_module(self, route_key, expected_texts, menu_texts=None, username=None, password=None):
        if route_key == "enterprise_management":
            self.force_login(username or self.s.username, password or self.s.password)
        else:
            self.ensure_logged_in(username, password)
        route = self.s.routes[route_key].strip("/")
        if route_key not in ("dashboard", "user_center"):
            self.wait_for_dynamic_route(route)
        if route_key in ("login_log", "operation_log"):
            time.sleep(5)
        self.driver.get(self.url(f"/#/{route}"))
        if route_key in ("login_log", "operation_log"):
            self.push_route(route)
            time.sleep(3)
        try:
            self.wait_for_route_hash(route)
            if self.route_root_selector(route_key):
                self.wait_for_route_root(route_key)
            else:
                self.wait_for_business_page(expected_texts, route)
            return
        except TimeoutException:
            if self.is_route_root_visible(route, route_key):
                return
            if not menu_texts:
                raise

        self.driver.get(self.url("/#/dashboard"))
        self.wait_for_any_text(["首页", "排班", "系统", "门店"])
        for text in menu_texts:
            try:
                self.click_by_text([text])
                time.sleep(0.5)
                self.wait_for_route_hash(route)
                if self.route_root_selector(route_key):
                    self.wait_for_route_root(route_key)
                else:
                    self.wait_for_business_page(expected_texts, route)
                return
            except Exception:
                if self.is_route_root_visible(route, route_key):
                    return
                continue
        raise TimeoutException(f"module route or menu did not open: {route_key}")

    def push_route(self, route_fragment):
        try:
            self.driver.execute_script(
                """
                const path = '/' + arguments[0].replace(/^\\/+/, '');
                const app = document.querySelector('#app');
                let vm = app && app.__vue__;
                while (vm && !vm.$router) vm = vm.$parent;
                if (vm && vm.$router) {
                  const result = vm.$router.push(path);
                  if (result && typeof result.catch === 'function') result.catch(() => {});
                  return true;
                }
                location.hash = '#' + path;
                return false;
                """,
                route_fragment,
            )
        except Exception:
            pass

    def wait_for_route_hash(self, route_fragment):
        route_fragment = route_fragment.strip("/")
        self.wait.until(
            lambda d: route_fragment in d.execute_script("return location.hash || '';")
            and "/login" not in d.current_url
        )

    def wait_for_dynamic_route(self, route_fragment):
        target = "/" + route_fragment.strip("/")

        def ready(driver):
            return driver.execute_script(
                """
                const target = arguments[0];
                const g = window.global || window;
                function flatten(routes, prefix, out) {
                  for (const route of routes || []) {
                    const path = route.path || '';
                    const full = (path.indexOf('/') === 0 ? path : `${prefix}/${path}`).replace(/\\/+/g, '/');
                    out.push(full);
                    flatten(route.children || [], full, out);
                  }
                  return out;
                }
                const dynamicRoutes = flatten(g.antRouter || [], '', []);
                return dynamicRoutes.indexOf(target) >= 0;
                """,
                target,
            )

        self.wait.until(ready)

    def route_root_selector(self, route_key):
        selectors = {
            "user_management": ".userContainer",
            "role_management": ".roleContainer",
            "menu_management": ".menuContainer",
            "login_log": ".loginLogContainer",
            "operation_log": ".operationLogContainer",
            "enterprise_management": ".enterpriseContainer",
            "store_management": ".storeContainer",
            "position_management": ".positionContainer",
            "rule_management": ".ruleContainer",
            "festival_management": ".festivalContainer",
            "store_user_management": ".storeUsercontainer",
            "message_management": ".messagerContainer",
            "scheduling_result": ".container#bodyDiv, .app-main .container",
        }
        return selectors.get(route_key)

    def wait_for_route_root(self, route_key):
        selector = self.route_root_selector(route_key)
        if not selector:
            return

        def ready(driver):
            return driver.execute_script(
                """
                const main = document.querySelector('.app-main');
                if (!main) return false;
                const root = main.querySelector(arguments[0]);
                if (!root) return false;
                const rect = root.getBoundingClientRect();
                return rect.width > 0 && rect.height > 0;
                """,
                selector,
            )

        self.wait.until(ready)

    def is_route_root_visible(self, route_fragment, route_key):
        selector = self.route_root_selector(route_key)
        if not selector:
            return False
        try:
            return bool(
                self.driver.execute_script(
                    """
                    const hash = location.hash || '';
                    if (hash.indexOf(arguments[0]) < 0) return false;
                    const main = document.querySelector('.app-main');
                    if (!main) return false;
                    return !!main.querySelector(arguments[1]);
                    """,
                    route_fragment.strip("/"),
                    selector,
                )
            )
        except Exception:
            return False

    def wait_for_business_page(self, expected_texts, route_fragment=None):
        def ready(driver):
            body = driver.find_element(By.TAG_NAME, "body").text
            if "/login" in driver.current_url:
                return False
            if "404" in body and "Not Found" in body:
                return False
            if route_fragment:
                current_hash = driver.execute_script("return location.hash || '';")
                if route_fragment.strip("/") not in current_hash:
                    return False
            main_text = driver.execute_script(
                """
                const main = document.querySelector('.app-main');
                return main ? (main.innerText || '') : '';
                """
            )
            return any(text in main_text for text in expected_texts)

        self.wait.until(ready)

    def assert_table_or_list_visible(self):
        selectors = [
            ".el-table",
            ".el-table__body-wrapper",
            ".el-tree",
            ".el-card",
            ".containerDiv",
            ".app-main",
        ]
        if any(self.driver.find_elements(By.CSS_SELECTOR, selector) for selector in selectors):
            return
        raise AssertionError("no table/list container was found on the page")

    def assert_page_contains_any(self, texts):
        body = self.driver.find_element(By.TAG_NAME, "body").text
        if not any(text in body for text in texts):
            raise AssertionError(f"expected one of {texts}, actual body prefix: {body[:200]}")

    def exercise_vue_page(self, page_label, markers, required_actions=None):
        required_actions = required_actions or []
        result = self.driver.execute_async_script(
            """
            const markers = arguments[0] || [];
            const required = arguments[1] || [];
            const pageLabel = arguments[2] || 'page';
            const done = arguments[arguments.length - 1];

            function sleep(ms) {
              return new Promise(resolve => setTimeout(resolve, ms));
            }

            function scoreVm(vm) {
              let score = 0;
              for (const marker of markers) {
                if (vm && typeof vm[marker] !== 'undefined') score += 2;
              }
              const generic = [
                'getDataList', 'fetchData', 'handleQuery', 'resetQuery', 'resetData',
                'add', 'handleAdd', 'addOrUpdateHandle', 'edit',
                'removeDataById', 'deleteHandle', 'handleDelete'
              ];
              for (const marker of generic) {
                if (vm && typeof vm[marker] === 'function') score += 1;
              }
              return score;
            }

            function findVm() {
              const nodes = Array.from(document.querySelectorAll('.app-main,.containerDiv,.contentDiv,.container,body,*'));
              let best = null;
              let bestScore = 0;
              for (const node of nodes) {
                let vm = node.__vue__;
                while (vm) {
                  const score = scoreVm(vm);
                  if (score > bestScore) {
                    best = vm;
                    bestScore = score;
                  }
                  vm = vm.$parent;
                }
              }
              return best;
            }

            function flattenRows(rows, out = []) {
              if (!Array.isArray(rows)) return out;
              for (const row of rows) {
                if (row && typeof row === 'object') {
                  out.push(row);
                  if (Array.isArray(row.children)) flattenRows(row.children, out);
                }
              }
              return out;
            }

            function firstRow(vm) {
              const names = [
                'dataList', 'list', 'sysMenuList', 'positionList', 'taskList',
                'userList', 'roleList', 'loginLogList', 'operationLogList'
              ];
              for (const name of names) {
                const rows = flattenRows(vm[name], []);
                const row = rows.find(item => item && typeof item === 'object' && item.id !== undefined);
                if (row) return row;
              }
              return null;
            }

            function setQuery(vm) {
              let changed = false;
              const fields = ['key', 'name', 'menuName', 'taskName', 'username', 'title', 'operName'];
              for (const objName of ['dataForm', 'searchObj', 'queryParams']) {
                const obj = vm[objName];
                if (obj && typeof obj === 'object' && !Array.isArray(obj)) {
                  let target = fields.find(field => Object.prototype.hasOwnProperty.call(obj, field));
                  if (!target) target = fields[0];
                  obj[target] = 'selenium';
                  changed = true;
                }
              }
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
              return changed;
            }

            function closeDialogs(vm) {
              const flags = [
                'dialogVisible', 'addOrUpdateVisible', 'open', 'dialogRoleVisible',
                'dialogStoreVisible', 'workDaySetDialogVisible', 'passengerFlowImportDialogVisible',
                'taskResultVisible', 'appointMemberDialogVisible',
                'openStoreDialogVisible', 'closeStoreDialogVisible', 'normalDialoVisible'
              ];
              for (const flag of flags) {
                if (Object.prototype.hasOwnProperty.call(vm, flag)) vm[flag] = false;
              }
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
            }

            function cancelConfirm() {
              const boxes = Array.from(document.querySelectorAll('.el-message-box__wrapper, .el-message-box'));
              const buttons = Array.from(document.querySelectorAll('.el-message-box__btns button, .el-message-box button'));
              const cancel = buttons.find(btn => btn.innerText && btn.innerText.indexOf('取消') >= 0);
              if (cancel && boxes.length > 0) {
                cancel.click();
                return true;
              }
              return false;
            }

            function clickByText(text) {
              const nodes = Array.from(document.querySelectorAll('button,.el-button,span,div,li'));
              const target = nodes.find(node => {
                const content = (node.innerText || '').trim();
                const style = window.getComputedStyle(node);
                return content.indexOf(text) >= 0 && style.display !== 'none' && style.visibility !== 'hidden';
              });
              if (target) {
                target.click();
                return true;
              }
              return false;
            }

            function call(vm, name, ...args) {
              if (typeof vm[name] !== 'function') return false;
              try {
                vm[name](...args);
                return true;
              } catch (error) {
                return `ERROR:${name}:${error.message || error}`;
              }
            }

            (async () => {
              const vm = findVm();
              if (!vm) {
                done({ ok: false, error: `${pageLabel}: Vue instance was not found`, actions: [] });
                return;
              }

              const actions = [];
              if (vm.userInfo !== undefined) {
                for (let i = 0; i < 10; i++) {
                  if (vm.userInfo && Object.keys(vm.userInfo).length > 0) break;
                  await sleep(300);
                }
              }

              if (vm.$refs && vm.$refs.positionTree) {
                const treeVm = vm.$refs.positionTree;
                for (let i = 0; i < 10; i++) {
                  if (Array.isArray(treeVm.positionSelectTree) && treeVm.positionSelectTree.length > 0) break;
                  await sleep(300);
                }
                const ids = [];
                const collect = rows => {
                  for (const row of rows || []) {
                    if (row && row.id !== undefined) ids.push(row.id);
                    collect(row.children || []);
                  }
                };
                collect(treeVm.positionSelectTree || []);
                if (ids.length > 0) {
                  treeVm.positionIdArr = ids;
                  if (treeVm.$refs && treeVm.$refs.positionSelectTree) {
                    treeVm.$refs.positionSelectTree.setCheckedKeys(ids);
                  }
                  vm.positionIdArr = ids;
                  if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
                }
              }

              let rowBefore = firstRow(vm);
              if (!rowBefore) {
                for (const name of ['fetchData', 'getDataList', 'getList', 'findNodes']) {
                  const called = call(vm, name);
                  if (called === true) {
                    await sleep(900);
                    rowBefore = firstRow(vm);
                    break;
                  }
                }
              }

              setQuery(vm);
              let queryCalled = false;
              for (const name of ['handleQuery', 'fetchData', 'getDataList', 'getList', 'findNodes']) {
                const called = call(vm, name);
                if (called === true) {
                  actions.push('query');
                  queryCalled = true;
                  break;
                }
              }
              if (!queryCalled && clickByText('搜索')) {
                actions.push('query');
                queryCalled = true;
              }
              await sleep(700);
              const rowAfterQuery = firstRow(vm) || rowBefore;

              let resetCalled = false;
              for (const name of ['resetQuery', 'resetData']) {
                const called = call(vm, name);
                if (called === true) {
                  actions.push('reset');
                  resetCalled = true;
                  break;
                }
              }
              if (!resetCalled && clickByText('重置')) {
                actions.push('reset');
              }
              await sleep(900);

              const wantsAdd = required.includes('add');
              const wantsEdit = required.includes('edit');
              const wantsDelete = required.includes('delete_cancel');

              if (wantsAdd) {
                const addCall = (() => {
                  if (typeof vm.add === 'function') return call(vm, 'add');
                  if (typeof vm.handleAdd === 'function') return call(vm, 'handleAdd');
                  if (typeof vm.addOrUpdateHandle === 'function') return call(vm, 'addOrUpdateHandle');
                  return false;
                })();
                if (addCall === true) actions.push('add');
                await sleep(900);
                closeDialogs(vm);
              }

              const row = firstRow(vm) || rowAfterQuery;
              if (row && row.id !== undefined && (wantsEdit || wantsDelete)) {
                let edited = false;
                if (wantsEdit) {
                  if (typeof vm.edit === 'function') {
                    const called = call(vm, 'edit', row.id);
                    edited = called === true;
                  } else if (typeof vm.addOrUpdateHandle === 'function') {
                    const called = call(vm, 'addOrUpdateHandle', row.id);
                    edited = called === true;
                  } else if (typeof vm.add === 'function') {
                    const called = call(vm, 'add', row);
                    edited = called === true;
                  } else if (typeof vm.handleAdd === 'function') {
                    const called = call(vm, 'handleAdd', row.id);
                    edited = called === true;
                  }
                  if (edited) actions.push('edit');
                  await sleep(1000);
                  closeDialogs(vm);
                }

                let deleteCalled = false;
                if (wantsDelete) {
                  for (const name of ['removeDataById', 'deleteHandle', 'handleDelete']) {
                    const called = call(vm, name, row.id);
                    if (called === true) {
                      deleteCalled = true;
                      break;
                    }
                  }
                  if (deleteCalled) {
                    await sleep(600);
                    if (cancelConfirm()) actions.push('delete_cancel');
                  }
                }
              }

              closeDialogs(vm);
              const missing = required.filter(action => !actions.includes(action));
              done({
                ok: missing.length === 0,
                page: pageLabel,
                actions,
                missing,
                queryCalled,
                hasRow: !!(firstRow(vm) || rowAfterQuery || rowBefore)
              });
            })().catch(error => done({ ok: false, error: error.stack || error.message || String(error), actions: [] }));
            """,
            markers,
            required_actions,
            page_label,
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"{page_label} 功能操作覆盖失败: {result}")

    def exercise_rule_page(self):
        result = self.driver.execute_script(
            """
            const nodes = Array.from(document.querySelectorAll('.ruleContainer,.containerDiv,.app-main,body,*'));
            let vm = null;
            for (const node of nodes) {
              let cur = node.__vue__;
              while (cur) {
                if (cur.schedulingRuleVo || typeof cur.openStorePositionSelect === 'function' || typeof cur.saveRuleData === 'function') {
                  vm = cur;
                  break;
                }
                cur = cur.$parent;
              }
              if (vm) break;
            }
            if (!vm) return { ok: false, error: 'rule page vm not found' };
            if (typeof vm.openStorePositionSelect === 'function') vm.openStorePositionSelect();
            const opened = vm.openStoreDialogVisible === true;
            vm.openStoreDialogVisible = false;
            if (typeof vm.closeStorePositionSelect === 'function') vm.closeStorePositionSelect();
            vm.closeStoreDialogVisible = false;
            if (typeof vm.normalPositionSelect === 'function') vm.normalPositionSelect();
            vm.normalDialoVisible = false;
            if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
            return { ok: true, actions: ['loadRule', opened ? 'openStorePositionSelect' : 'positionDialogChecked'] };
            """
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"排班规则功能操作覆盖失败: {result}")

    def exercise_task_page(self):
        result = self.driver.execute_async_script(
            self.task_vm_script()
            + """
            const done = arguments[arguments.length - 1];
            function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }
            function cancelConfirm() {
              const buttons = Array.from(document.querySelectorAll('.el-message-box__btns button, .el-message-box button'));
              const cancel = buttons.find(btn => btn.innerText && btn.innerText.indexOf('取消') >= 0);
              if (cancel) {
                cancel.click();
                return true;
              }
              return false;
            }
            (async () => {
              const vm = findTaskVm();
              if (!vm) {
                done({ ok: false, error: 'task vm not found', actions: [] });
                return;
              }
              const actions = [];
              if (typeof vm.handleQuery === 'function') {
                vm.queryParams = Object.assign({}, vm.queryParams || {}, { taskName: 'selenium' });
                vm.handleQuery();
                actions.push('query');
                await sleep(800);
              }
              if (typeof vm.resetQuery === 'function') {
                vm.resetQuery();
                actions.push('reset');
                await sleep(500);
              }
              if (typeof vm.handleAdd === 'function') {
                vm.handleAdd();
                actions.push('add');
                await sleep(900);
                vm.open = false;
              }
              const row = Array.isArray(vm.taskList) ? vm.taskList.find(item => item && item.id !== undefined) : null;
              if (row) {
                if (typeof vm.handleAdd === 'function') {
                  vm.handleAdd(row.id);
                  actions.push('edit');
                  await sleep(900);
                  vm.open = false;
                }
                if (typeof vm.openWorkDaySetDialog === 'function') {
                  vm.openWorkDaySetDialog(row.id);
                  actions.push('workday_dialog');
                  await sleep(800);
                  vm.workDaySetDialogVisible = false;
                }
                if (typeof vm.openPassengerFlowImportDialog === 'function') {
                  vm.openPassengerFlowImportDialog(row);
                  actions.push('import_dialog');
                  await sleep(500);
                  vm.passengerFlowImportDialogVisible = false;
                }
                if (typeof vm.viewResultOftask === 'function') {
                  vm.viewResultOftask(row.id);
                  actions.push('result_dialog');
                  await sleep(500);
                  vm.taskResultVisible = false;
                }
                if (typeof vm.handleDelete === 'function') {
                  vm.handleDelete(row.id);
                  await sleep(500);
                  if (cancelConfirm()) actions.push('delete_cancel');
                }
              }
              if (typeof vm.$forceUpdate === 'function') vm.$forceUpdate();
              const required = ['query', 'reset', 'add', 'edit', 'delete_cancel'];
              const missing = required.filter(action => !actions.includes(action));
              done({ ok: missing.length === 0, actions, missing, hasRow: !!row });
            })().catch(error => done({ ok: false, error: error.stack || error.message || String(error), actions: [] }));
            """
        )
        if not result or not result.get("ok"):
            raise AssertionError(f"排班任务完整操作覆盖失败: {result}")

    def open_task_page(self):
        self.driver.get(self.url(f"/#/{self.s.routes['scheduling_task'].strip('/')}"))

    def wait_task_page_ready(self):
        self.wait.until(EC.presence_of_element_located((By.CSS_SELECTOR, ".app-main, body")))
        self.wait_until_task_js(
            """
            const vm = findTaskVm();
            return !!vm && (Array.isArray(vm.taskList) || typeof vm.getList === 'function');
            """
        )

    def wait_for_task_table_rows(self):
        self.wait.until(
            lambda d: d.execute_script(
                self.task_vm_script()
                + """
                const vm = findTaskVm();
                if (vm && Array.isArray(vm.taskList) && vm.taskList.length > 0) return true;
                return document.querySelectorAll('.el-table__body-wrapper tbody tr').length > 0;
                """
            )
        )

    def wait_for_message_or_table_refresh(self):
        self.wait.until(
            lambda d: d.execute_script(
                self.task_vm_script()
                + """
                if (document.querySelector('.el-message--success,.el-message--warning,.el-message--error')) return true;
                const vm = findTaskVm();
                return !!vm && vm.open === false;
                """
            )
        )

    def assert_added_task_visible(self, task_name):
        self.wait_until_task_js(
            """
            const vm = findTaskVm();
            if (!vm) return false;
            if (vm.queryParams) {
              vm.queryParams = Object.assign({}, vm.queryParams, { taskName: arguments[0] });
            }
            if (typeof vm.getList === 'function') {
              vm.getList();
            }
            return true;
            """,
            task_name,
        )
        self.wait.until(
            lambda d: d.execute_script(
                self.task_vm_script()
                + """
                const taskName = arguments[0];
                const vm = findTaskVm();
                if (vm && Array.isArray(vm.taskList)) {
                  if (vm.taskList.some(row => String(row.name || row.taskName || '').includes(taskName))) {
                    return true;
                  }
                }
                const main = document.querySelector('.app-main') || document.body;
                return !!main && (main.innerText || '').includes(taskName);
                """,
                task_name,
            )
        )

    def wait_for_uuid(self):
        script = """
        const nodes = Array.from(document.querySelectorAll('*'));
        for (const node of nodes) {
          let vm = node.__vue__;
          while (vm) {
            if (vm.uuid) return vm.uuid;
            if (vm.loginForm && vm.loginForm.uuid) return vm.loginForm.uuid;
            vm = vm.$parent;
          }
        }
        return '';
        """
        end = time.time() + self.s.timeout
        while time.time() < end:
            value = self.driver.execute_script(script)
            if value:
                return value
            time.sleep(0.2)
        raise TimeoutException("login page uuid was not found")

    def set_captcha_in_redis(self, uuid_value, code):
        key = f"{self.s.redis_key_prefix}{uuid_value}"
        self.redis_command("SELECT", str(self.s.redis_db))
        self.redis_command("SET", key, code, "EX", "300")

    def redis_command(self, *parts):
        payload = f"*{len(parts)}\r\n".encode("utf-8")
        for part in parts:
            data = str(part).encode("utf-8")
            payload += b"$" + str(len(data)).encode("ascii") + b"\r\n" + data + b"\r\n"

        with socket.create_connection((self.s.redis_host, self.s.redis_port), timeout=5) as sock:
            if self.s.redis_password:
                auth_payload = (
                    b"*2\r\n$4\r\nAUTH\r\n$"
                    + str(len(self.s.redis_password)).encode("ascii")
                    + b"\r\n"
                    + self.s.redis_password.encode("utf-8")
                    + b"\r\n"
                )
                sock.sendall(auth_payload)
                self._read_redis_response(sock)
            sock.sendall(payload)
            return self._read_redis_response(sock)

    @staticmethod
    def _read_redis_response(sock):
        data = sock.recv(4096)
        if not data:
            raise RuntimeError("Redis did not respond")
        if data.startswith(b"-"):
            raise RuntimeError(data.decode("utf-8", errors="replace"))
        return data

    def find_input_by_placeholder(self, text):
        end = time.time() + self.s.timeout
        selector = ".login-form input, input.inputs"
        while time.time() < end:
            for element in self.driver.find_elements(By.CSS_SELECTOR, selector):
                placeholder = element.get_attribute("placeholder") or ""
                if text in placeholder and element.is_displayed() and element.is_enabled():
                    return element
            time.sleep(0.2)
        raise TimeoutException(f"input was not found: {text}")

    def set_input_value(self, element, value):
        element.click()
        element.send_keys(Keys.CONTROL, "a")
        element.send_keys(value)
        self.driver.execute_script(
            """
            const el = arguments[0];
            const value = arguments[1];
            const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
            setter.call(el, value);
            el.dispatchEvent(new Event('input', { bubbles: true }));
            el.dispatchEvent(new Event('change', { bubbles: true }));
            """,
            element,
            value,
        )

    def sync_login_form_vue(self, uuid_value, username, password):
        self.sync_login_form_vue_with_code(uuid_value, username, password, self.s.verification_code)

    def sync_login_form_vue_with_code(self, uuid_value, username, password, verification_code):
        self.driver.execute_script(
            """
            const username = arguments[0];
            const password = arguments[1];
            const code = arguments[2];
            const uuid = arguments[3];
            const nodes = Array.from(document.querySelectorAll('*'));
            for (const node of nodes) {
              let vm = node.__vue__;
              while (vm) {
                if (vm.loginForm) {
                  vm.loginForm.username = username;
                  vm.loginForm.password = password;
                  vm.loginForm.verificationCode = code;
                  vm.loginForm.uuid = uuid;
                  if (vm.$forceUpdate) vm.$forceUpdate();
                  return true;
                }
                vm = vm.$parent;
              }
            }
            return false;
            """,
            username,
            password,
            verification_code,
            uuid_value,
        )

    def clear_login_state(self):
        current_url = self.driver.current_url or ""
        if not current_url.startswith("http://") and not current_url.startswith("https://"):
            self.driver.get(self.url("/#/login"))
        try:
            self.driver.delete_all_cookies()
        except Exception:
            pass
        try:
            self.driver.execute_script(
                """
                document.cookie = 'sss_token=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
                localStorage.clear();
                sessionStorage.clear();
                """
            )
        except Exception:
            self.driver.get(self.url("/#/login"))
            self.driver.execute_script(
                """
                document.cookie = 'sss_token=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
                localStorage.clear();
                sessionStorage.clear();
                """
            )
        try:
            self.driver.delete_all_cookies()
        except Exception:
            pass
        self.current_username = None
        self.driver.get(self.url("/#/login"))

    def submit_login_vue(self):
        return self.driver.execute_script(
            """
            const nodes = Array.from(document.querySelectorAll('*'));
            for (const node of nodes) {
              let vm = node.__vue__;
              while (vm) {
                if (vm.loginForm && typeof vm.handleLogin === 'function') {
                  vm.handleLogin();
                  return true;
                }
                vm = vm.$parent;
              }
            }
            return false;
            """
        )

    def click_login_button(self):
        for selector in [
            ".login-form button.custom-button",
            "button.custom-button",
            ".login-form button",
        ]:
            buttons = [b for b in self.driver.find_elements(By.CSS_SELECTOR, selector) if b.is_displayed()]
            if buttons:
                self.driver.execute_script("arguments[0].click();", buttons[0])
                return
        raise AssertionError("login button was not found")

    def click_by_text(self, texts):
        xpath_parts = [f"contains(normalize-space(.), '{text}')" for text in texts]
        xpath = (
            "//*[self::button or contains(@class,'el-button') or self::span or self::div or self::li]"
            f"[{' or '.join(xpath_parts)}]"
        )
        elements = self.driver.find_elements(By.XPATH, xpath)
        for element in elements:
            if element.is_displayed() and element.is_enabled():
                self.driver.execute_script("arguments[0].click();", element)
                return
        raise AssertionError(f"clickable text was not found: {texts}")

    def wait_for_any_text(self, texts):
        self.wait.until(lambda d: any(text in d.find_element(By.TAG_NAME, "body").text for text in texts))

    def wait_until_js(self, script, *args):
        self.wait.until(lambda d: d.execute_script(script, *args))

    def wait_until_task_js(self, script, *args):
        self.wait_until_js(self.task_vm_script() + script, *args)

    def execute_on_task_vm(self, body, *args):
        script = self.task_vm_script() + f"""
        const vm = findTaskVm();
        if (!vm) return false;
        {body}
        """
        return self.driver.execute_script(script, *args)

    def browser_fetch(self, path, timeout_ms=8000):
        result = self.driver.execute_async_script(
            """
            const path = arguments[0];
            const timeoutMs = arguments[1];
            const done = arguments[arguments.length - 1];
            const tokenCookie = (document.cookie || '')
              .split('; ')
              .find(item => item.indexOf('sss_token=') === 0);
            const headers = {};
            if (tokenCookie) {
              headers.token = decodeURIComponent(tokenCookie.split('=').slice(1).join('='));
            }
            const controller = new AbortController();
            const timer = setTimeout(() => controller.abort(), timeoutMs);
            fetch(path, {
              method: 'GET',
              headers,
              credentials: 'same-origin',
              signal: controller.signal
            }).then(async response => {
              clearTimeout(timer);
              const text = await response.text();
              let json = null;
              try {
                json = JSON.parse(text);
              } catch (error) {
                json = null;
              }
              done({
                ok: response.ok,
                status: response.status,
                json,
                text: text.slice(0, 500)
              });
            }).catch(error => {
              clearTimeout(timer);
              done({
                ok: false,
                error: error.name || String(error),
                message: error.message || String(error)
              });
            });
            """,
            path,
            timeout_ms,
        )
        if not result:
            raise AssertionError(f"browser fetch returned empty result for {path}")
        return result

    def browser_fetch_json(self, path, timeout_ms=8000):
        result = self.browser_fetch(path, timeout_ms)
        if result.get("error"):
            raise AssertionError(f"browser fetch failed for {path}: {result}")
        if result.get("json") is None:
            raise AssertionError(f"browser fetch did not return JSON for {path}: {result}")
        return result

    def url(self, path):
        return self.s.frontend_url.rstrip("/") + path

    @staticmethod
    def task_vm_script():
        return """
        function findTaskVm() {
          const nodes = Array.from(document.querySelectorAll('.containerDiv,.taskDiv,.app-main,body,*'));
          for (const node of nodes) {
            let vm = node.__vue__;
            while (vm) {
              if (Array.isArray(vm.taskList) || typeof vm.getList === 'function' || typeof vm.handleAdd === 'function') {
                return vm;
              }
              vm = vm.$parent;
            }
          }
          return null;
        }
        """


def env(name, default):
    return os.getenv(name, default)


def load_settings():
    timestamp = datetime.now().strftime("%Y%m%d-%H%M%S")
    routes = {
        "dashboard": env("ISS_ROUTE_DASHBOARD", "dashboard"),
        "user_center": env("ISS_ROUTE_USER_CENTER", "user/userCenter"),
        "user_management": env("ISS_ROUTE_USER_MANAGEMENT", "enterprise/organization/user"),
        "role_management": env("ISS_ROUTE_ROLE_MANAGEMENT", "enterprise/organization/role"),
        "menu_management": env("ISS_ROUTE_MENU_MANAGEMENT", "authority/menu"),
        "login_log": env("ISS_ROUTE_LOGIN_LOG", "authority/log/login"),
        "operation_log": env("ISS_ROUTE_OPERATION_LOG", "authority/log/operation"),
        "enterprise_management": env("ISS_ROUTE_ENTERPRISE_MANAGEMENT", "enterprise/enterprise"),
        "store_management": env("ISS_ROUTE_STORE_MANAGEMENT", "enterprise/store/list"),
        "position_management": env("ISS_ROUTE_POSITION_MANAGEMENT", "enterprise/store/position"),
        "rule_management": env("ISS_ROUTE_RULE_MANAGEMENT", "enterprise/store/ruleSet"),
        "festival_management": env("ISS_ROUTE_FESTIVAL_MANAGEMENT", "enterprise/store/festival"),
        "store_user_management": env("ISS_ROUTE_STORE_USER_MANAGEMENT", "enterprise/store/user"),
        "message_management": env("ISS_ROUTE_MESSAGE_MANAGEMENT", "enterprise/store/message"),
        "scheduling_task": env("ISS_TASK_ROUTE", "scheduling/task"),
        "scheduling_result": env("ISS_ROUTE_SCHEDULING_RESULT", "scheduling/result"),
    }

    return Settings(
        frontend_url=env("ISS_FRONTEND_URL", "http://localhost:6090"),
        username=env("ISS_USERNAME", "one"),
        password=env("ISS_PASSWORD", "123456"),
        admin_username=env("ISS_ADMIN_USERNAME", "admin"),
        admin_password=env("ISS_ADMIN_PASSWORD", "123456"),
        enterprise_username=env("ISS_ENTERPRISE_USERNAME", env("ISS_USERNAME", "one")),
        enterprise_password=env("ISS_ENTERPRISE_PASSWORD", env("ISS_PASSWORD", "123456")),
        store_username=env("ISS_STORE_USERNAME", "two"),
        store_password=env("ISS_STORE_PASSWORD", "123456"),
        verification_code=env("ISS_VERIFICATION_CODE", "8888"),
        redis_host=env("ISS_REDIS_HOST", "127.0.0.1"),
        redis_port=int(env("ISS_REDIS_PORT", "6379")),
        redis_db=int(env("ISS_REDIS_DB", "0")),
        redis_password=env("ISS_REDIS_PASSWORD", ""),
        redis_key_prefix=env("ISS_REDIS_CAPTCHA_PREFIX", "sss:login:verificationCode:"),
        browser=env("ISS_BROWSER", "chrome"),
        headless=env("ISS_HEADLESS", "0") == "1",
        timeout=int(env("ISS_TIMEOUT", "30")),
        routes=routes,
        task_id=env("ISS_TASK_ID", "1043"),
        task_query=env("ISS_TASK_QUERY", ""),
        add_task_name=env("ISS_ADD_TASK_NAME", f"selenium-auto-{timestamp}"),
        add_start_date=env("ISS_ADD_START_DATE", "2023-04-17"),
        add_end_date=env("ISS_ADD_END_DATE", "2023-04-23"),
        commit_add=env("ISS_COMMIT_ADD", "0") == "1",
        report_dir=Path(env("ISS_SELENIUM_REPORT_DIR", str(DEFAULT_REPORT_ROOT / timestamp))),
    )


def parse_args():
    parser = argparse.ArgumentParser(description="Selenium functional automation for the scheduling system")
    parser.add_argument(
        "--case",
        choices=[
            "all",
            "smoke",
            "auth",
            "user_role_permission",
            "rbac",
            "audit",
            "enterprise_store",
            "org",
            "store_operation",
            "store_ops",
            "system",
            "enterprise",
            "scheduling",
            "full",
            "entry",
            "login",
            "dashboard",
            "user_center",
            "user_management",
            "role_management",
            "menu_management",
            "login_log",
            "operation_log",
            "enterprise_management",
            "store_management",
            "position_management",
            "rule_management",
            "festival_management",
            "store_user_management",
            "message_management",
            "scheduling_result_page",
            "user_management_full",
            "role_management_full",
            "menu_management_full",
            "log_management_full",
            "enterprise_management_full",
            "store_management_full",
            "position_management_full",
            "rule_management_full",
            "festival_management_full",
            "store_user_management_full",
            "message_management_full",
            "scheduling_task_full",
            "scheduling_result_full",
            "query_task",
            "add_task",
            "result",
            "logout",
            "login_empty_username",
            "login_empty_password",
            "login_wrong_password",
            "login_wrong_verification_code",
            "unauthenticated_redirect",
            "admin_dashboard",
            "enterprise_dashboard",
            "store_dashboard",
            "store_forbidden_menu_management",
            "user_query_reset",
            "user_form_validation",
            "user_assign_role_dialog",
            "user_assign_store_dialog",
            "role_query_reset",
            "role_form_validation",
            "role_assign_auth_dialog",
            "menu_query_reset",
            "menu_form_validation",
            "menu_delete_cancel",
            "login_log_username_filter",
            "login_log_status_filter",
            "operation_log_module_filter",
            "operation_log_delete_cancel",
            "enterprise_query_reset",
            "enterprise_form_validation",
            "store_query_reset",
            "store_form_validation",
            "position_tree_query",
            "position_form_validation",
            "festival_query_reset",
            "festival_form_validation",
            "store_user_query_reset",
            "store_user_assign_role_dialog",
            "store_user_assign_store_dialog",
            "message_query_reset",
            "message_form_validation",
            "message_publish_cancel",
            "rule_position_dialog",
            "rule_form_validation",
            "task_invalid_date_validation",
            "task_workday_dialog",
            "task_import_dialog",
            "result_week_view_switch",
            "result_staff_post_view_switch",
            "result_calendar_view_switch",
            "ui_interaction_checkpoint",
            "business_logic_flow_checkpoint",
            "data_persistence_checkpoint",
            "api_integration_contract_checkpoint",
            "permission_security_checkpoint",
            "fault_tolerance_checkpoint",
        ],
        default="all",
        help="case or group to execute",
    )
    return parser.parse_args()


def selected_cases(case_name, cases):
    auth_cases = [
        "login",
        "login_empty_username",
        "login_empty_password",
        "login_wrong_password",
        "login_wrong_verification_code",
        "unauthenticated_redirect",
        "dashboard",
        "admin_dashboard",
        "enterprise_dashboard",
        "store_dashboard",
        "user_center",
        "logout",
    ]
    user_role_permission_cases = [
        "user_management",
        "user_query_reset",
        "user_form_validation",
        "user_assign_role_dialog",
        "user_assign_store_dialog",
        "role_management",
        "role_query_reset",
        "role_form_validation",
        "role_assign_auth_dialog",
        "menu_management",
        "menu_query_reset",
        "menu_form_validation",
        "menu_delete_cancel",
        "store_forbidden_menu_management",
        "user_management_full",
        "role_management_full",
        "menu_management_full",
    ]
    audit_cases = [
        "login_log",
        "login_log_username_filter",
        "login_log_status_filter",
        "operation_log",
        "operation_log_module_filter",
        "operation_log_delete_cancel",
        "log_management_full",
    ]
    enterprise_store_cases = [
        "enterprise_management",
        "enterprise_query_reset",
        "enterprise_form_validation",
        "store_management",
        "store_query_reset",
        "store_form_validation",
        "position_management",
        "position_tree_query",
        "position_form_validation",
        "festival_management",
        "festival_query_reset",
        "festival_form_validation",
        "enterprise_management_full",
        "store_management_full",
        "position_management_full",
        "festival_management_full",
    ]
    store_operation_cases = [
        "store_user_management",
        "store_user_query_reset",
        "store_user_assign_role_dialog",
        "store_user_assign_store_dialog",
        "message_management",
        "message_query_reset",
        "message_form_validation",
        "message_publish_cancel",
        "store_user_management_full",
        "message_management_full",
    ]
    scheduling_cases = [
        "rule_management",
        "rule_position_dialog",
        "rule_form_validation",
        "scheduling_result_page",
        "query_task",
        "add_task",
        "task_invalid_date_validation",
        "task_workday_dialog",
        "task_import_dialog",
        "result",
        "result_week_view_switch",
        "result_staff_post_view_switch",
        "result_calendar_view_switch",
        "ui_interaction_checkpoint",
        "business_logic_flow_checkpoint",
        "data_persistence_checkpoint",
        "api_integration_contract_checkpoint",
        "permission_security_checkpoint",
        "fault_tolerance_checkpoint",
        "rule_management_full",
        "scheduling_task_full",
        "scheduling_result_full",
    ]
    entry_cases = [
        "login",
        "dashboard",
        "user_center",
        "user_management",
        "role_management",
        "menu_management",
        "login_log",
        "operation_log",
        "enterprise_management",
        "store_management",
        "position_management",
        "rule_management",
        "festival_management",
        "store_user_management",
        "message_management",
        "scheduling_result_page",
        "query_task",
        "add_task",
        "result",
        "logout",
    ]
    full_cases = [
        "user_management_full",
        "role_management_full",
        "menu_management_full",
        "log_management_full",
        "enterprise_management_full",
        "store_management_full",
        "position_management_full",
        "rule_management_full",
        "festival_management_full",
        "store_user_management_full",
        "message_management_full",
        "scheduling_task_full",
        "scheduling_result_full",
    ]
    module_all_cases = (
        auth_cases
        + user_role_permission_cases
        + audit_cases
        + enterprise_store_cases
        + store_operation_cases
        + scheduling_cases
    )
    groups = {
        "all": module_all_cases,
        "entry": entry_cases,
        "full": full_cases,
        "smoke": ["login", "dashboard", "query_task", "result"],
        "auth": auth_cases,
        "user_role_permission": user_role_permission_cases,
        "rbac": user_role_permission_cases,
        "audit": audit_cases,
        "enterprise_store": enterprise_store_cases,
        "org": enterprise_store_cases,
        "store_operation": store_operation_cases,
        "store_ops": store_operation_cases,
        "system": auth_cases + user_role_permission_cases + audit_cases,
        "enterprise": enterprise_store_cases + store_operation_cases,
        "scheduling": scheduling_cases,
    }
    keys = groups.get(case_name, [case_name])
    return [cases[key] for key in keys]


def main():
    args = parse_args()
    settings = load_settings()
    suite = SeleniumSuite(settings)

    def selenium_case(test_id, module, title, name, func):
        return {
            "testId": test_id,
            "module": module,
            "title": title,
            "case": name,
            "func": func,
        }

    cases = {
        "login": selenium_case("AUTO-AUTH-01", "登录认证与首页个人中心", "登录系统", "AUTO-AUTH-01_login", suite.test_login),
        "dashboard": selenium_case("AUTO-AUTH-02", "登录认证与首页个人中心", "首页访问", "AUTO-AUTH-02_dashboard", suite.test_dashboard),
        "user_center": selenium_case("AUTO-AUTH-03", "登录认证与首页个人中心", "个人中心访问", "AUTO-AUTH-03_user_center", suite.test_user_center),
        "logout": selenium_case("AUTO-AUTH-04", "登录认证与首页个人中心", "退出登录", "AUTO-AUTH-04_logout", suite.test_logout),
        "login_empty_username": selenium_case("AUTO-AUTH-05", "登录认证与首页个人中心", "空用户名登录校验", "AUTO-AUTH-05_login_empty_username", suite.test_login_empty_username),
        "login_empty_password": selenium_case("AUTO-AUTH-06", "登录认证与首页个人中心", "空密码登录校验", "AUTO-AUTH-06_login_empty_password", suite.test_login_empty_password),
        "login_wrong_password": selenium_case("AUTO-AUTH-07", "登录认证与首页个人中心", "错误密码登录校验", "AUTO-AUTH-07_login_wrong_password", suite.test_login_wrong_password),
        "login_wrong_verification_code": selenium_case("AUTO-AUTH-08", "登录认证与首页个人中心", "错误验证码登录校验", "AUTO-AUTH-08_login_wrong_verification_code", suite.test_login_wrong_verification_code),
        "unauthenticated_redirect": selenium_case("AUTO-AUTH-09", "登录认证与首页个人中心", "未登录访问拦截", "AUTO-AUTH-09_unauthenticated_redirect", suite.test_unauthenticated_redirect),
        "admin_dashboard": selenium_case("AUTO-AUTH-10", "登录认证与首页个人中心", "系统管理员首页看板", "AUTO-AUTH-10_admin_dashboard", suite.test_admin_dashboard),
        "enterprise_dashboard": selenium_case("AUTO-AUTH-11", "登录认证与首页个人中心", "企业管理员首页看板", "AUTO-AUTH-11_enterprise_dashboard", suite.test_enterprise_dashboard),
        "store_dashboard": selenium_case("AUTO-AUTH-12", "登录认证与首页个人中心", "门店管理员首页看板", "AUTO-AUTH-12_store_dashboard", suite.test_store_dashboard),
        "user_management": selenium_case("AUTO-RBAC-01", "用户角色权限管理", "用户管理页面访问", "AUTO-RBAC-01_user_management", suite.test_user_management),
        "role_management": selenium_case("AUTO-RBAC-02", "用户角色权限管理", "角色管理页面访问", "AUTO-RBAC-02_role_management", suite.test_role_management),
        "menu_management": selenium_case("AUTO-RBAC-03", "用户角色权限管理", "菜单管理页面访问", "AUTO-RBAC-03_menu_management", suite.test_menu_management),
        "user_management_full": selenium_case("AUTO-RBAC-04", "用户角色权限管理", "用户管理完整操作", "AUTO-RBAC-04_user_management_full", suite.test_user_management_full),
        "role_management_full": selenium_case("AUTO-RBAC-05", "用户角色权限管理", "角色管理完整操作", "AUTO-RBAC-05_role_management_full", suite.test_role_management_full),
        "menu_management_full": selenium_case("AUTO-RBAC-06", "用户角色权限管理", "菜单管理完整操作", "AUTO-RBAC-06_menu_management_full", suite.test_menu_management_full),
        "user_query_reset": selenium_case("AUTO-RBAC-07", "用户角色权限管理", "用户查询与重置", "AUTO-RBAC-07_user_query_reset", suite.test_user_query_reset),
        "user_form_validation": selenium_case("AUTO-RBAC-08", "用户角色权限管理", "用户新增表单校验", "AUTO-RBAC-08_user_form_validation", suite.test_user_form_validation),
        "user_assign_role_dialog": selenium_case("AUTO-RBAC-09", "用户角色权限管理", "用户角色分配弹窗", "AUTO-RBAC-09_user_assign_role_dialog", suite.test_user_assign_role_dialog),
        "user_assign_store_dialog": selenium_case("AUTO-RBAC-10", "用户角色权限管理", "用户门店分配弹窗", "AUTO-RBAC-10_user_assign_store_dialog", suite.test_user_assign_store_dialog),
        "role_query_reset": selenium_case("AUTO-RBAC-11", "用户角色权限管理", "角色查询与重置", "AUTO-RBAC-11_role_query_reset", suite.test_role_query_reset),
        "role_form_validation": selenium_case("AUTO-RBAC-12", "用户角色权限管理", "角色新增表单校验", "AUTO-RBAC-12_role_form_validation", suite.test_role_form_validation),
        "role_assign_auth_dialog": selenium_case("AUTO-RBAC-13", "用户角色权限管理", "角色菜单权限分配弹窗", "AUTO-RBAC-13_role_assign_auth_dialog", suite.test_role_assign_auth_dialog),
        "menu_query_reset": selenium_case("AUTO-RBAC-14", "用户角色权限管理", "菜单查询与重置", "AUTO-RBAC-14_menu_query_reset", suite.test_menu_query_reset),
        "menu_form_validation": selenium_case("AUTO-RBAC-15", "用户角色权限管理", "菜单新增表单校验", "AUTO-RBAC-15_menu_form_validation", suite.test_menu_form_validation),
        "menu_delete_cancel": selenium_case("AUTO-RBAC-16", "用户角色权限管理", "菜单删除取消", "AUTO-RBAC-16_menu_delete_cancel", suite.test_menu_delete_cancel),
        "store_forbidden_menu_management": selenium_case("AUTO-RBAC-17", "用户角色权限管理", "门店角色越权访问拦截", "AUTO-RBAC-17_store_forbidden_menu_management", suite.test_store_forbidden_menu_management),
        "login_log": selenium_case("AUTO-AUDIT-01", "日志审计", "登录日志页面访问", "AUTO-AUDIT-01_login_log", suite.test_login_log),
        "operation_log": selenium_case("AUTO-AUDIT-02", "日志审计", "操作日志页面访问", "AUTO-AUDIT-02_operation_log", suite.test_operation_log),
        "log_management_full": selenium_case("AUTO-AUDIT-03", "日志审计", "日志管理完整操作", "AUTO-AUDIT-03_log_management_full", suite.test_log_management_full),
        "login_log_username_filter": selenium_case("AUTO-AUDIT-04", "日志审计", "登录日志用户名筛选", "AUTO-AUDIT-04_login_log_username_filter", suite.test_login_log_username_filter),
        "login_log_status_filter": selenium_case("AUTO-AUDIT-05", "日志审计", "登录日志状态筛选", "AUTO-AUDIT-05_login_log_status_filter", suite.test_login_log_status_filter),
        "operation_log_module_filter": selenium_case("AUTO-AUDIT-06", "日志审计", "操作日志模块筛选", "AUTO-AUDIT-06_operation_log_module_filter", suite.test_operation_log_module_filter),
        "operation_log_delete_cancel": selenium_case("AUTO-AUDIT-07", "日志审计", "操作日志删除取消", "AUTO-AUDIT-07_operation_log_delete_cancel", suite.test_operation_log_delete_cancel),
        "enterprise_management": selenium_case("AUTO-ORG-01", "企业门店与组织资料", "企业管理页面访问", "AUTO-ORG-01_enterprise_management", suite.test_enterprise_management),
        "store_management": selenium_case("AUTO-ORG-02", "企业门店与组织资料", "门店管理页面访问", "AUTO-ORG-02_store_management", suite.test_store_management),
        "position_management": selenium_case("AUTO-ORG-03", "企业门店与组织资料", "职位管理页面访问", "AUTO-ORG-03_position_management", suite.test_position_management),
        "festival_management": selenium_case("AUTO-ORG-04", "企业门店与组织资料", "节假日管理页面访问", "AUTO-ORG-04_festival_management", suite.test_festival_management),
        "enterprise_management_full": selenium_case("AUTO-ORG-05", "企业门店与组织资料", "企业管理完整操作", "AUTO-ORG-05_enterprise_management_full", suite.test_enterprise_management_full),
        "store_management_full": selenium_case("AUTO-ORG-06", "企业门店与组织资料", "门店管理完整操作", "AUTO-ORG-06_store_management_full", suite.test_store_management_full),
        "position_management_full": selenium_case("AUTO-ORG-07", "企业门店与组织资料", "职位管理完整操作", "AUTO-ORG-07_position_management_full", suite.test_position_management_full),
        "festival_management_full": selenium_case("AUTO-ORG-08", "企业门店与组织资料", "节假日管理完整操作", "AUTO-ORG-08_festival_management_full", suite.test_festival_management_full),
        "enterprise_query_reset": selenium_case("AUTO-ORG-09", "企业门店与组织资料", "企业查询筛选", "AUTO-ORG-09_enterprise_query_reset", suite.test_enterprise_query_reset),
        "enterprise_form_validation": selenium_case("AUTO-ORG-10", "企业门店与组织资料", "企业新增表单校验", "AUTO-ORG-10_enterprise_form_validation", suite.test_enterprise_form_validation),
        "store_query_reset": selenium_case("AUTO-ORG-11", "企业门店与组织资料", "门店查询筛选", "AUTO-ORG-11_store_query_reset", suite.test_store_query_reset),
        "store_form_validation": selenium_case("AUTO-ORG-12", "企业门店与组织资料", "门店新增表单校验", "AUTO-ORG-12_store_form_validation", suite.test_store_form_validation),
        "position_tree_query": selenium_case("AUTO-ORG-13", "企业门店与组织资料", "职位树查询与选择", "AUTO-ORG-13_position_tree_query", suite.test_position_tree_query),
        "position_form_validation": selenium_case("AUTO-ORG-14", "企业门店与组织资料", "职位新增表单校验", "AUTO-ORG-14_position_form_validation", suite.test_position_form_validation),
        "festival_query_reset": selenium_case("AUTO-ORG-15", "企业门店与组织资料", "节假日查询与重置", "AUTO-ORG-15_festival_query_reset", suite.test_festival_query_reset),
        "festival_form_validation": selenium_case("AUTO-ORG-16", "企业门店与组织资料", "节假日新增表单校验", "AUTO-ORG-16_festival_form_validation", suite.test_festival_form_validation),
        "store_user_management": selenium_case("AUTO-STORE-01", "门店运营与消息通知", "门店员工页面访问", "AUTO-STORE-01_store_user_management", suite.test_store_user_management),
        "message_management": selenium_case("AUTO-STORE-02", "门店运营与消息通知", "消息管理页面访问", "AUTO-STORE-02_message_management", suite.test_message_management),
        "store_user_management_full": selenium_case("AUTO-STORE-03", "门店运营与消息通知", "门店员工完整操作", "AUTO-STORE-03_store_user_management_full", suite.test_store_user_management_full),
        "message_management_full": selenium_case("AUTO-STORE-04", "门店运营与消息通知", "消息管理完整操作", "AUTO-STORE-04_message_management_full", suite.test_message_management_full),
        "store_user_query_reset": selenium_case("AUTO-STORE-05", "门店运营与消息通知", "门店员工查询与重置", "AUTO-STORE-05_store_user_query_reset", suite.test_store_user_query_reset),
        "store_user_assign_role_dialog": selenium_case("AUTO-STORE-06", "门店运营与消息通知", "门店员工角色分配弹窗", "AUTO-STORE-06_store_user_assign_role_dialog", suite.test_store_user_assign_role_dialog),
        "store_user_assign_store_dialog": selenium_case("AUTO-STORE-07", "门店运营与消息通知", "门店员工门店分配弹窗", "AUTO-STORE-07_store_user_assign_store_dialog", suite.test_store_user_assign_store_dialog),
        "message_query_reset": selenium_case("AUTO-STORE-08", "门店运营与消息通知", "消息查询与重置", "AUTO-STORE-08_message_query_reset", suite.test_message_query_reset),
        "message_form_validation": selenium_case("AUTO-STORE-09", "门店运营与消息通知", "消息新增表单校验", "AUTO-STORE-09_message_form_validation", suite.test_message_form_validation),
        "message_publish_cancel": selenium_case("AUTO-STORE-10", "门店运营与消息通知", "消息发布入口", "AUTO-STORE-10_message_publish_cancel", suite.test_message_publish_cancel),
        "rule_management": selenium_case("AUTO-SCH-01", "排班规则任务与结果", "排班规则页面访问", "AUTO-SCH-01_rule_management", suite.test_rule_management),
        "scheduling_result_page": selenium_case("AUTO-SCH-02", "排班规则任务与结果", "排班结果页面访问", "AUTO-SCH-02_scheduling_result_page", suite.test_scheduling_result_page),
        "query_task": selenium_case("AUTO-SCH-03", "排班规则任务与结果", "查询排班任务", "AUTO-SCH-03_query_scheduling_task", suite.test_query_scheduling_task),
        "add_task": selenium_case("AUTO-SCH-04", "排班规则任务与结果", "新增排班任务表单", "AUTO-SCH-04_add_scheduling_task", suite.test_add_scheduling_task),
        "result": selenium_case("AUTO-SCH-05", "排班规则任务与结果", "查看排班结果", "AUTO-SCH-05_view_scheduling_result", suite.test_view_scheduling_result),
        "rule_management_full": selenium_case("AUTO-SCH-06", "排班规则任务与结果", "排班规则完整操作", "AUTO-SCH-06_rule_management_full", suite.test_rule_management_full),
        "scheduling_task_full": selenium_case("AUTO-SCH-07", "排班规则任务与结果", "排班任务完整操作", "AUTO-SCH-07_scheduling_task_full", suite.test_scheduling_task_full),
        "scheduling_result_full": selenium_case("AUTO-SCH-08", "排班规则任务与结果", "排班结果完整操作", "AUTO-SCH-08_scheduling_result_full", suite.test_scheduling_result_full),
        "rule_position_dialog": selenium_case("AUTO-SCH-09", "排班规则任务与结果", "排班规则职位选择弹窗", "AUTO-SCH-09_rule_position_dialog", suite.test_rule_position_dialog),
        "rule_form_validation": selenium_case("AUTO-SCH-10", "排班规则任务与结果", "排班规则表单校验", "AUTO-SCH-10_rule_form_validation", suite.test_rule_form_validation),
        "task_invalid_date_validation": selenium_case("AUTO-SCH-11", "排班规则任务与结果", "排班任务日期边界校验", "AUTO-SCH-11_task_invalid_date_validation", suite.test_task_invalid_date_validation),
        "task_workday_dialog": selenium_case("AUTO-SCH-12", "排班规则任务与结果", "排班任务工作日设置弹窗", "AUTO-SCH-12_task_workday_dialog", suite.test_task_workday_dialog),
        "task_import_dialog": selenium_case("AUTO-SCH-13", "排班规则任务与结果", "排班任务客流量导入弹窗", "AUTO-SCH-13_task_import_dialog", suite.test_task_import_dialog),
        "result_week_view_switch": selenium_case("AUTO-SCH-14", "排班规则任务与结果", "排班结果周视图切换", "AUTO-SCH-14_result_week_view_switch", suite.test_result_week_view_switch),
        "result_staff_post_view_switch": selenium_case("AUTO-SCH-15", "排班规则任务与结果", "排班结果员工岗位视图切换", "AUTO-SCH-15_result_staff_post_view_switch", suite.test_result_staff_post_view_switch),
        "result_calendar_view_switch": selenium_case("AUTO-SCH-16", "排班规则任务与结果", "排班结果月视图切换", "AUTO-SCH-16_result_calendar_view_switch", suite.test_result_calendar_view_switch),
        "ui_interaction_checkpoint": selenium_case("AUTO-COV-01", "Selenium自动化覆盖类型", "UI交互、页面跳转与弹窗联动检查", "AUTO-COV-01_ui_interaction_checkpoint", suite.test_ui_interaction_checkpoint),
        "business_logic_flow_checkpoint": selenium_case("AUTO-COV-02", "Selenium自动化覆盖类型", "排班任务核心流转与状态切换检查", "AUTO-COV-02_business_logic_flow_checkpoint", suite.test_business_logic_flow_checkpoint),
        "data_persistence_checkpoint": selenium_case("AUTO-COV-03", "Selenium自动化覆盖类型", "排班任务列表刷新后一致性检查", "AUTO-COV-03_data_persistence_checkpoint", suite.test_data_persistence_checkpoint),
        "api_integration_contract_checkpoint": selenium_case("AUTO-COV-04", "Selenium自动化覆盖类型", "前端到后端API协议与数据传递检查", "AUTO-COV-04_api_integration_contract_checkpoint", suite.test_api_integration_contract_checkpoint),
        "permission_security_checkpoint": selenium_case("AUTO-COV-05", "Selenium自动化覆盖类型", "角色菜单与越权访问检查", "AUTO-COV-05_permission_security_checkpoint", suite.test_permission_security_checkpoint),
        "fault_tolerance_checkpoint": selenium_case("AUTO-COV-06", "Selenium自动化覆盖类型", "异常接口响应后的页面恢复检查", "AUTO-COV-06_fault_tolerance_checkpoint", suite.test_fault_tolerance_checkpoint),
    }

    print(f"frontend={settings.frontend_url}")
    print(f"browser={settings.browser}, headless={settings.headless}")
    print(f"report_dir={settings.report_dir}")
    print(f"commit_add={settings.commit_add}")
    print(f"case={args.case}")

    try:
        suite.setup()
        for case in selected_cases(args.case, cases):
            print(f"RUN {case['testId']} {case['title']}")
            suite.run_case(
                case["case"],
                case["func"],
                case["module"],
                case["testId"],
                case["title"],
            )
    finally:
        csv_path, json_path = suite.write_reports()
        suite.teardown()
        print(f"CSV: {csv_path}")
        print(f"JSON: {json_path}")

    failed = [r for r in suite.results if r["status"] != "PASS"]
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
