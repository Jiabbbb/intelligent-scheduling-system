# -*- coding: utf-8 -*-
from pathlib import Path
from shutil import copy2
import csv

from docx import Document
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Inches, Pt
from docx.text.paragraph import Paragraph


TARGET_NAME = "智能排班系统测试报告_含完整安全测试版.docx"
BEFORE_CSV = Path("Dev/performance/jmeter/jvm-memory-comparison-20260608-real-before.csv")
COMPARISON_CSV = Path("Dev/performance/jmeter/jvm-memory-comparison-20260608-real/before-after-comparison.csv")


def find_target():
    for path in Path(".").glob("*.docx"):
        if path.name == TARGET_NAME:
            return path
    raise FileNotFoundError(TARGET_NAME)


def set_run_font(run, bold=False, size=10.5):
    run.font.name = "宋体"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")
    run.font.size = Pt(size)
    run.bold = bold


def set_paragraph_text(para, text, bold=False, size=10.5):
    for run in list(para.runs):
        run._element.getparent().remove(run._element)
    run = para.add_run(text)
    set_run_font(run, bold=bold, size=size)


def paragraph_before(anchor, text="", style=None, bold=False, size=10.5):
    new_p = OxmlElement("w:p")
    anchor._p.addprevious(new_p)
    para = Paragraph(new_p, anchor._parent)
    if style:
        para.style = style
    if text:
        set_paragraph_text(para, text, bold=bold, size=size)
    return para


def make_cell_text(cell, text):
    cell.text = str(text)
    for para in cell.paragraphs:
        for run in para.runs:
            set_run_font(run, size=9)


def replace_table(table, headers, rows):
    while len(table.rows) > 1:
        table._tbl.remove(table.rows[-1]._tr)
    while len(table.columns) < len(headers):
        table.add_column(Inches(0.7))
    for i, header in enumerate(headers):
        make_cell_text(table.rows[0].cells[i], header)
    for row in rows:
        cells = table.add_row().cells
        for i, value in enumerate(row):
            make_cell_text(cells[i], value)


def table_before(anchor, headers, rows):
    table = anchor._parent.add_table(rows=1, cols=len(headers), width=Inches(6.5))
    table.style = "Table Grid"
    for i, header in enumerate(headers):
        make_cell_text(table.rows[0].cells[i], header)
    for row in rows:
        cells = table.add_row().cells
        for i, value in enumerate(row):
            make_cell_text(cells[i], value)
    anchor._p.addprevious(table._tbl)
    return table


def body_children(doc):
    return list(doc._body._element.iterchildren())


def child_text(child):
    return "".join(child.itertext()).strip()


def remove_blocks_between(doc, start_prefix, end_prefix):
    children = body_children(doc)
    start = end = None
    for i, child in enumerate(children):
        if child.tag.endswith("}p"):
            text = child_text(child)
            if start is None and text.startswith(start_prefix):
                start = i
            elif start is not None and text.startswith(end_prefix):
                end = i
                break
    if start is None or end is None:
        return False
    body = doc._body._element
    for child in children[start:end]:
        body.remove(child)
    return True


def find_para(doc, prefix):
    for para in doc.paragraphs:
        if para.text.strip().startswith(prefix):
            return para
    raise ValueError(prefix)


def fmt(value):
    return f"{float(value):.2f}"


def read_csv(path):
    with path.open(encoding="utf-8-sig", newline="") as f:
        return list(csv.DictReader(f))


target = find_target()
backup = target.with_name(target.stem + "_backup_before_selenium_jmeter_reflow.docx")
if not backup.exists():
    copy2(target, backup)

doc = Document(target)

# 1. Selenium 不同类型测试点设置：插入在 6.4.2 与 6.4.3 之间。
remove_blocks_between(doc, "6.4.2.1 Selenium 不同类型测试点设置", "6.4.3 ")
anchor_643 = find_para(doc, "6.4.3 ")
paragraph_before(anchor_643, "6.4.2.1 Selenium 不同类型测试点设置", style="Heading 4", bold=True)
paragraph_before(
    anchor_643,
    "Selenium 自动化脚本不是只做页面截图，而是按不同测试点类型设置了页面访问、输入校验、点击操作、弹窗处理、权限异常、业务视图切换、断言与截图留痕等检查点。本轮结果文件 Dev/performance/selenium/reports/20260601-222352/selenium_results.csv 共记录 78 条用例，其中 77 条 PASS、1 条 FAIL，失败项为 AUTO-RBAC-17 门店角色越权访问拦截，用于暴露角色权限边界问题。",
    style="Normal",
)
paragraph_before(anchor_643, "表 6-10-1 Selenium 不同类型测试点设置表", style="Normal")
selenium_headers = ["测试点类型", "脚本设置方式", "代表用例", "断言或通过标准", "执行结果"]
selenium_rows = [
    ["页面访问与路由跳转", "open_module 打开指定路由，等待页面关键字、表格或列表区域出现", "AUTO-AUTH-02、AUTO-RBAC-01、AUTO-ORG-01、AUTO-SCH-01、AUTO-STORE-02", "页面未跳回登录页，目标模块关键字或列表区域可见，并生成截图", "代表用例均 PASS"],
    ["输入与表单校验", "clear/send_keys 输入空值、错误密码、错误验证码或不完整表单", "AUTO-AUTH-05 至 AUTO-AUTH-08、AUTO-RBAC-08、AUTO-ORG-10、AUTO-SCH-10、AUTO-STORE-09", "出现前端校验提示或登录失败提示，未产生污染数据库的真实提交", "代表用例均 PASS"],
    ["点击、查询与重置", "点击查询、重置、菜单、按钮等控件，观察列表刷新和页面状态", "AUTO-RBAC-07、AUTO-RBAC-11、AUTO-AUDIT-04、AUTO-ORG-09、AUTO-STORE-08、AUTO-SCH-03", "按钮可点击，列表或页面状态正常返回，脚本无超时异常", "代表用例均 PASS"],
    ["弹窗与对话框", "点击分配角色、分配门店、职位选择、工作日设置、导入、发布等入口", "AUTO-RBAC-09、AUTO-RBAC-10、AUTO-RBAC-13、AUTO-SCH-09、AUTO-SCH-12、AUTO-SCH-13", "弹窗可打开，标题或关键控件可见，取消或关闭后页面仍可继续操作", "代表用例均 PASS"],
    ["权限与异常路径", "使用未登录状态、错误登录信息或门店管理员角色访问受限页面", "AUTO-AUTH-09、AUTO-RBAC-17", "未登录访问应重定向；低权限角色不应直接访问菜单管理等高权限页面", "AUTO-AUTH-09 PASS；AUTO-RBAC-17 FAIL，已登记为权限边界问题"],
    ["业务视图切换与复合流程", "执行排班结果周视图、员工岗位视图、月视图切换，以及完整页面操作链路", "AUTO-SCH-14、AUTO-SCH-15、AUTO-SCH-16、AUTO-SCH-06 至 AUTO-SCH-08", "切换后页面关键字、控件或列表保持可见，未出现脚本异常", "代表用例均 PASS"],
    ["截图与结果断言", "每条用例 run_case 结束后保存 PNG 截图，并写入 CSV/JSON 汇总", "全部 AUTO-* 用例", "结果文件包含 testId、module、title、status、durationSeconds、screenshot 和 message", "已生成 selenium_results.csv 和 selenium_summary.json"],
]
table_before(anchor_643, selenium_headers, selenium_rows)

# 2. JMeter 章节：把持续压测融入 6.5.1/6.5.2/6.5.3。
before_rows = read_csv(BEFORE_CSV)
comparison_rows = read_csv(COMPARISON_CSV)

set_paragraph_text(
    find_para(doc, "性能测试使用 JMeter"),
    "性能测试使用 Apache JMeter 5.6.3 对智能排班系统核心接口进行压力测试，重点关注并发条件下的响应时间、吞吐量、错误率和稳定性。原有 Dev/performance/jmeter/scripts 中的 15 组脚本用于 1、20、50 线程分档摸底；为满足模板中“参数配置、较多并发用户数量、至少 5 分钟持续压力”的要求，本次新增 Dev/performance/jmeter/scripts-duration 作为正式持续压测脚本目录。",
)
set_paragraph_text(
    find_para(doc, "本轮压测选取登录"),
    "正式持续压测选取登录、用户查询、排班任务查询、排班结果查询和排班计算 5 类接口。它们分别对应登录认证与用户员工、排班任务、排班结果和排班算法计算等高频链路，能够反映系统基础访问能力和排班核心业务承载能力。",
)
set_paragraph_text(
    find_para(doc, "本轮 JMeter 执行时"),
    "本轮 JMeter 执行时，后端 sss-aggregation 服务运行在 127.0.0.1:6010，Redis 使用 Docker 容器 sss-performance-redis，本地端口 6380，密码 12345678，同时启动 RabbitMQ 与 Nacos 支撑服务。持续压测脚本统一采用 50 并发、30 秒 Ramp-Up、300 秒持续时间，并通过 PowerShell 参数传入网关地址、Redis 地址、Redis 密码和测试数据文件。",
)

design_headers = ["测试编号", "功能模块", "测试点", "JMeter 脚本", "并发线程数", "持续时间/循环配置", "参数化配置"]
design_rows = [
    ["PERF-DUR-01", "登录认证", "登录接口持续压测", "01-login-duration-50threads.jmx", "50", "scheduler=true，duration=300s，loops=-1", "CSV 用户数据；Redis 验证码；网关与 Redis 参数"],
    ["PERF-DUR-02", "用户员工", "用户查询持续压测", "02-query-user-duration-50threads.jmx", "50", "scheduler=true，duration=300s，loops=-1", "CSV Token/用户上下文；网关参数"],
    ["PERF-DUR-03", "排班任务", "排班任务查询持续压测", "03-scheduling-task-duration-50threads.jmx", "50", "scheduler=true，duration=300s，loops=-1", "CSV Token/门店/任务参数；网关参数"],
    ["PERF-DUR-04", "排班结果", "排班结果查询持续压测", "04-scheduling-result-duration-50threads.jmx", "50", "scheduler=true，duration=300s，loops=-1", "CSV Token/任务/日期参数；网关参数"],
    ["PERF-DUR-05", "排班计算", "排班计算接口持续压测", "05-scheduling-calculate-duration-50threads.jmx", "50", "scheduler=true，duration=300s，loops=-1", "CSV Token/排班任务参数；网关参数"],
]
replace_table(doc.tables[61], design_headers, design_rows)

set_paragraph_text(
    find_para(doc, "说明：上表来自本次真实生成的"),
    "说明：表 6-18 采用本次 2026-06-08 真实执行的持续压测基线结果，来源文件为 Dev/performance/jmeter/jvm-memory-comparison-20260608-real-before.csv。该轮后端 JVM 参数为 -Xms512m -Xmx1024m，5 个业务点均执行 300 秒以上，目标接口错误数均为 0。",
)

result_headers = ["测试编号", "测试点", "线程数", "样本数", "错误数", "错误率", "平均响应(ms)", "P95(ms)", "吞吐量/s", "持续时间(s)"]
result_rows = []
for i, row in enumerate(before_rows, 1):
    result_rows.append([
        f"PERF-DUR-{i:02d}",
        row["testPoint"],
        row["threads"],
        row["samples"],
        row["errors"],
        fmt(row["errorRate"]),
        fmt(row["avgMs"]),
        fmt(row["p95Ms"]),
        fmt(row["throughputPerSec"]),
        fmt(row["durationSeconds"]),
    ])
replace_table(doc.tables[62], result_headers, result_rows)

set_paragraph_text(
    find_para(doc, "从实测结果看，登录接口"),
    "从持续压测结果看，5 个业务点均完成 300 秒以上执行且目标接口错误数为 0，说明参数化脚本、验证码写入、Token/业务数据复用和 Docker 依赖服务在本轮环境下能够支撑连续自动化压测。与前期 1、20、50 线程摸底脚本相比，本轮结果更能体现稳定压力下的接口表现。",
)
set_paragraph_text(
    find_para(doc, "用户查询、排班任务、排班结果和排班计算接口均出现失败样本"),
    "响应时间方面，登录接口平均响应时间为 18.22ms，P95 为 32ms；用户查询平均响应时间为 57.46ms，P95 为 127ms；排班任务、排班结果和排班计算平均响应时间分别为 41.35ms、39.56ms 和 42.02ms，P95 分别为 89ms、82ms 和 93ms，未出现持续响应时间爬升。",
)
set_paragraph_text(
    find_para(doc, "从响应时间看，排班任务"),
    "吞吐量方面，排班结果查询最高，为 1201.67/s；排班任务查询为 1148.66/s；用户查询为 823.57/s；排班计算为 555.00/s。登录接口吞吐量为 10.02/s，明显低于查询类接口，主要因为登录脚本包含验证码写入、认证处理和会话生成等步骤，不能与纯查询接口直接按吞吐量横向等同评价。",
)

# 3. 6.5.4 只保留 JVM 优化，重新生成这一小节。
remove_blocks_between(doc, "6.5.4 ", "6.6 JProfiler")
anchor_66 = find_para(doc, "6.6 JProfiler")
paragraph_before(anchor_66, "6.5.4 JVM 内存优化前后性能对比", style="Heading 3", bold=True)
paragraph_before(
    anchor_66,
    "在完成持续压测基线后，为验证增加 Tomcat/JVM 内存分配是否能够改善接口性能，本次使用 Dev/performance/jmeter/run-jvm-memory-comparison.ps1 自动完成两轮对比。优化前使用 -Xms512m -Xmx1024m 启动 sss-aggregation；优化后使用 -Xms1024m -Xmx2048m 启动同一后端 Jar。两轮均使用相同 scripts-duration 脚本、相同 50 并发、相同 300 秒持续时间和相同 Docker 依赖环境。",
    style="Normal",
)
paragraph_before(
    anchor_66,
    "本轮真实执行时间为 2026-06-08 00:48 至 01:48。优化前结果文件为 Dev/performance/jmeter/jvm-memory-comparison-20260608-real-before.csv，优化后结果文件为 Dev/performance/jmeter/jvm-memory-comparison-20260608-real-after.csv，汇总对比文件为 Dev/performance/jmeter/jvm-memory-comparison-20260608-real/before-after-comparison.csv。",
    style="Normal",
)
paragraph_before(anchor_66, "表 6-18-1 JVM 内存优化前后 5 分钟持续压测对比表", style="Normal")
comparison_headers = [
    "测试点", "并发数", "优化前时长(s)", "优化后时长(s)", "优化前错误数", "优化后错误数",
    "优化前 Avg(ms)", "优化后 Avg(ms)", "优化前 P95(ms)", "优化后 P95(ms)", "优化前吞吐量/s", "优化后吞吐量/s",
]
comparison_table_rows = []
for row in comparison_rows:
    comparison_table_rows.append([
        row["testPoint"], row["threads"], fmt(row["beforeDurationSeconds"]), fmt(row["afterDurationSeconds"]),
        row["beforeErrors"], row["afterErrors"], fmt(row["beforeAvgMs"]), fmt(row["afterAvgMs"]),
        fmt(row["beforeP95Ms"]), fmt(row["afterP95Ms"]), fmt(row["beforeThroughputPerSec"]), fmt(row["afterThroughputPerSec"]),
    ])
table_before(anchor_66, comparison_headers, comparison_table_rows)
paragraph_before(
    anchor_66,
    "从表 6-18-1 可以看出，增加 JVM 堆内存后，用户查询链路提升最明显，平均响应时间由 57.46ms 降至 42.15ms，P95 由 127ms 降至 90ms，吞吐量由 823.57/s 提升至 1124.44/s；排班任务链路也有小幅改善，平均响应时间由 41.35ms 降至 41.17ms，P95 由 89ms 降至 85ms，吞吐量由 1148.66/s 提升至 1156.14/s。",
    style="Normal",
)
paragraph_before(
    anchor_66,
    "但登录、排班结果和排班计算链路在优化后吞吐量下降、P95 上升，说明单纯增加 JVM 堆内存并不会对所有接口产生正向提升。后续代码优化重点应放在排班结果、排班计算和登录链路中的业务校验、Redis 访问、数据库查询和对象装配过程，并结合 JProfiler 的 CPU、Memory、线程和 GC 监测继续定位瓶颈。",
    style="Normal",
)

# 4. 同步后文总结，避免仍然只写“15 组短压测”。
for prefix, text in [
    (
        "综合来看，智能排班系统的 Selenium 功能自动化",
        "综合来看，智能排班系统的 Selenium 功能自动化、单元测试、集成测试、JMeter 性能测试和 JProfiler 资源分析已经形成较完整证据链。当前主要已发现问题集中在角色权限边界、统计返回结构，以及部分接口在 JVM 内存优化后未获得稳定正向收益的问题，需要在缺陷跟踪和后续优化中继续登记、定位并回归验证。",
    ),
    (
        "从任务完成情况看，课程要求中的测试环境搭建",
        "从任务完成情况看，课程要求中的测试环境搭建、JUnit 单元测试、Mock 高级单元测试、集成测试、系统功能测试、Selenium 自动化回放、JMeter 持续压力测试、JProfiler 资源分析和 JIRA 缺陷跟踪均已形成对应任务和证据材料。JMeter 与 JProfiler 已在当前环境重新执行，并生成可追溯结果文件。",
    ),
    (
        "从测试结果看，系统大部分功能能够正常运行",
        "从测试结果看，系统大部分功能能够正常运行。集成测试全部通过，Selenium 自动化测试中绝大多数页面流程可稳定回放，说明 Web 管理端主要功能具备可操作性。JMeter 已完成 5 组 50 并发、300 秒以上持续压测，目标接口错误数均为 0；JVM 内存优化对用户查询接口提升明显，但对登录、排班结果和排班计算接口未形成稳定正向收益；JProfiler 已在核心业务负载下完成 CPU 采样和堆转储，可支撑资源使用分析结论。",
    ),
    (
        "本轮测试已经完成测试环境搭建",
        "本轮测试已经完成测试环境搭建、JUnit 单元测试、Mock 高级单元测试、集成测试、系统功能测试、Selenium 自动化测试、JMeter 持续压力测试、JVM 内存优化对比、JProfiler 资源分析和 JIRA 缺陷跟踪。JMeter 生成了持续压测结果 CSV、JTL 和日志；JProfiler 生成了 CPU 采样 .jps 快照和 .hprof 堆转储，能够作为最终性能和资源分析证据。",
    ),
]:
    try:
        set_paragraph_text(find_para(doc, prefix), text)
    except ValueError:
        pass

try:
    doc.save(target)
    print(target)
except PermissionError:
    fallback = target.with_name(target.stem + "_selenium压测重排待写回.docx")
    doc.save(fallback)
    print(fallback)
print(backup)
