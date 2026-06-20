from pathlib import Path
import shutil

from docx import Document
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Pt, Inches


SOURCE = Path("智能排班系统测试报告专一版_参数化补充版.docx")
FALLBACK = Path("智能排班系统测试报告专一版.docx")
OUTPUT = Path("智能排班系统测试报告专一版_集成测试简洁版.docx")
BACKUP = Path("智能排班系统测试报告专一版_backup_before_simple_ci_integration.docx")


def set_run_font(run, size=10.5, bold=False, name="宋体"):
    run.font.name = name
    run._element.rPr.rFonts.set(qn("w:eastAsia"), name)
    run.font.size = Pt(size)
    run.bold = bold


def set_cell_text(cell, text, header=False):
    cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
    cell.text = ""
    p = cell.paragraphs[0]
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER if header else WD_ALIGN_PARAGRAPH.LEFT
    run = p.add_run(str(text))
    set_run_font(run, size=8.5, bold=header)
    p.paragraph_format.space_after = Pt(0)
    p.paragraph_format.line_spacing = 1.05
    tc_pr = cell._tc.get_or_add_tcPr()
    tc_mar = tc_pr.first_child_found_in("w:tcMar")
    if tc_mar is None:
        tc_mar = OxmlElement("w:tcMar")
        tc_pr.append(tc_mar)
    for side in ("top", "left", "bottom", "right"):
        node = tc_mar.find(qn(f"w:{side}"))
        if node is None:
            node = OxmlElement(f"w:{side}")
            tc_mar.append(node)
        node.set(qn("w:w"), "80")
        node.set(qn("w:type"), "dxa")


def insert_paragraph(doc, ref, text="", style=None, size=10.5, bold=False, first_indent=True, mono=False):
    p = doc.add_paragraph(style=style)
    if text:
        run = p.add_run(text)
        set_run_font(run, size=size, bold=bold, name="Consolas" if mono else "宋体")
    p.paragraph_format.space_after = Pt(4)
    p.paragraph_format.line_spacing = 1.15
    if first_indent:
        p.paragraph_format.first_line_indent = Pt(21)
    ref.addprevious(p._element)
    return p


def insert_heading(doc, ref, text):
    p = insert_paragraph(doc, ref, text, style="Heading 3", size=12.5, bold=True, first_indent=False)
    return p


def insert_caption(doc, ref, text):
    p = insert_paragraph(doc, ref, text, size=9.5, bold=True, first_indent=False)
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    return p


def insert_table(doc, ref, headers, rows, widths=None):
    table = doc.add_table(rows=1, cols=len(headers))
    table.style = "Table Grid"
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = True
    if widths:
        for i, width in enumerate(widths):
            for cell in table.columns[i].cells:
                cell.width = Inches(width)
    for i, header in enumerate(headers):
        set_cell_text(table.rows[0].cells[i], header, header=True)
    for row in rows:
        cells = table.add_row().cells
        for i, value in enumerate(row):
            set_cell_text(cells[i], value)
    ref.addprevious(table._element)
    return table


def find_heading(doc, text):
    for paragraph in doc.paragraphs:
        if paragraph.text.strip() == text:
            return paragraph
    raise ValueError(f"heading not found: {text}")


def main():
    source = SOURCE if SOURCE.exists() else FALLBACK
    if not source.exists():
        raise FileNotFoundError(source)
    if not BACKUP.exists():
        shutil.copy2(source, BACKUP)
    shutil.copy2(source, OUTPUT)
    doc = Document(OUTPUT)
    ref = find_heading(doc, "5.9 集成测试结果汇总")._element

    insert_heading(doc, ref, "5.8.1 CI 集成测试中的典型例子")
    insert_paragraph(
        doc,
        ref,
        "为了让 CI 集成测试更容易理解，本节不再展开复杂理论，只选取几个有代表性的例子说明：集成测试主要验证多个组件放在一起后能不能正常协作，例如 Controller 能不能调用 Service，Service 能不能访问 Mapper，Feign 请求能不能按约定发送，真实 Redis 或 RabbitMQ 能不能连通。",
    )
    insert_caption(doc, ref, "表5-11a CI 集成测试典型例子表")
    insert_table(
        doc,
        ref,
        ["例子", "集成链路", "验证重点", "对应测试"],
        [
            ["用户名检查", "LoginController -> LoginService -> UserMapper", "接口返回用户名是否存在，并验证数据库查询结果能正确封装为 JSON。", "SystemWebLayerIntegrationTest / IT-AUTH-002"],
            ["门店详情查询", "StoreController -> StoreService -> StoreDao", "真实 Web 请求进入企业服务后，能根据门店 id 查到门店名称、地址和企业 id。", "EnterpriseWebLayerIntegrationTest / IT-STORE-002"],
            ["Feign 邮件列表", "SystemFeignService -> WireMock 模拟系统服务", "验证 Feign 请求路径、请求体和返回 mailList 的解析是否一致。", "FeignClientWireMockTest / IT-MS-001"],
            ["RabbitMQ 收发", "真实 RabbitMQ -> 队列声明 -> 发送 -> 接收", "验证真实中间件可用，消息发送后可以从队列中取回。", "SystemServerRealEnvironmentIT / IT-MQ-001"],
        ],
        widths=[1.1, 1.8, 2.5, 1.7],
    )

    insert_heading(doc, ref, "5.8.2 CI 集成测试执行流程")
    insert_paragraph(
        doc,
        ref,
        "CI 的作用是把集成测试固定成一条自动流程。开发者提交代码后，CI 先准备环境，再执行集成测试；如果测试通过，就归档测试报告；如果测试失败，就保留失败日志并阻止继续合并。流程如下：",
    )
    insert_caption(doc, ref, "图5-1 CI 集成测试执行流程图")
    for line in [
        "flowchart TD",
        "    A[提交代码或手动触发 CI] --> B[拉取代码并安装 JDK/Maven]",
        "    B --> C[启动 MySQL、Redis、RabbitMQ、Nacos 等依赖]",
        "    C --> D[初始化测试数据库和测试配置]",
        "    D --> E[执行集成测试套件]",
        "    E --> F{测试是否通过}",
        "    F -- 通过 --> G[归档 Surefire/Failsafe 报告]",
        "    F -- 失败 --> H[保留失败日志和失败用例截图/报告]",
        "    H --> I[定位失败原因并修复]",
        "    G --> J[允许进入后续系统测试或合并流程]",
    ]:
        insert_paragraph(doc, ref, line, size=8.5, first_indent=False, mono=True)

    insert_heading(doc, ref, "5.8.3 失败测试套件设计与使用")
    insert_paragraph(
        doc,
        ref,
        "为了验证 CI 不只是能显示“成功”，还要能发现失败，本实验设计了一个演示用失败测试套件。它不计入正式合格性测试统计，只在演示 CI 失败处理能力时临时启用。设计思路很简单：选择一个稳定通过的集成测试场景，故意把预期结果写错，使 CI 必然失败，从而观察 CI 是否能中断流程并输出失败报告。",
    )
    insert_caption(doc, ref, "表5-11b 失败测试套件设计表")
    insert_table(
        doc,
        ref,
        ["项目", "说明"],
        [
            ["套件名称", "ci-failure-demo-suite"],
            ["设计目的", "验证 CI 能识别失败用例、停止后续流程，并保留失败日志和测试报告。"],
            ["失败用例示例", "以用户名检查集成测试为例，接口实际返回 code=200，但演示用例故意断言 code=500；或 Feign 实际请求 /system/user/listAllMailByUserIdList，但演示用例故意校验错误路径。"],
            ["使用方法", "课堂演示时临时启用该套件，运行命令如 mvn -Dtest=CiFailureDemoTest test；观察控制台 BUILD FAILURE 和 surefire-reports 中的断言失败信息。"],
            ["使用后处理", "演示结束后删除该演示用例，或将其标记为 @Ignore / Disabled，避免影响正式集成测试 47 条通过结果。"],
            ["报告记录方式", "正式结果表仍记录真实集成测试结果；失败套件只用于说明 CI 失败检测机制，不作为系统质量缺陷。"],
        ],
        widths=[1.35, 5.75],
    )
    insert_paragraph(
        doc,
        ref,
        "通过这个失败测试套件，可以说明 CI 的价值不只是自动运行测试，还包括自动暴露问题、阻断错误代码进入后续流程，并为开发人员保留可追溯的失败证据。",
    )

    doc.save(OUTPUT)
    print(f"created={OUTPUT}")
    print(f"backup={BACKUP}")


if __name__ == "__main__":
    main()
