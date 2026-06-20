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
OUTPUT = Path("智能排班系统测试报告专一版_集成测试扩展版.docx")
BACKUP = Path("智能排班系统测试报告专一版_backup_before_integration_expand.docx")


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
    set_run_font(run, size=8.3, bold=header)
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


def keep_with_next(paragraph):
    p_pr = paragraph._p.get_or_add_pPr()
    if p_pr.find(qn("w:keepNext")) is None:
        p_pr.append(OxmlElement("w:keepNext"))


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


def insert_heading(doc, ref, text, level=3):
    p = insert_paragraph(doc, ref, text, style=f"Heading {level}", size=12.5, bold=True, first_indent=False)
    keep_with_next(p)
    return p


def insert_caption(doc, ref, text):
    p = insert_paragraph(doc, ref, text, size=9.5, bold=True, first_indent=False)
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    keep_with_next(p)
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


def insert_mermaid_as_lines(doc, ref, lines):
    insert_caption(doc, ref, "图5-1 集成测试设计与执行流程图")
    for line in lines:
        p = insert_paragraph(doc, ref, line, size=8.5, first_indent=False, mono=True)
        p.paragraph_format.left_indent = Pt(21)


def main():
    source = SOURCE if SOURCE.exists() else FALLBACK
    if not source.exists():
        raise FileNotFoundError(source)
    if not BACKUP.exists():
        shutil.copy2(source, BACKUP)
    shutil.copy2(source, OUTPUT)

    doc = Document(OUTPUT)
    ref = find_heading(doc, "5.2 集成测试环境")._element

    insert_heading(doc, ref, "5.1.4 集成测试设计过程与覆盖关系", 3)
    insert_paragraph(
        doc,
        ref,
        "集成测试不是把单元测试简单重复执行，而是在第 4 章已经验证单个 Controller、Service、Dao 和工具类行为的基础上，继续验证它们进入 Spring 容器、真实 Mapper、Web 请求链、Feign 远程契约和真实中间件后的协作关系。本项目按“容器能启动、数据能访问、Web 链路能串通、跨服务契约能匹配、真实环境能协作”的顺序设计集成测试，使问题可以从底层依赖逐步定位到业务入口。",
    )
    insert_caption(doc, ref, "表5-3a 集成测试设计步骤与输出物")
    insert_table(
        doc,
        ref,
        ["步骤", "设计输入", "执行动作", "输出物/验证点"],
        [
            ["1. 选择集成场景", "第 4 章单元测试结果、核心业务流程、跨服务依赖", "从登录用户、角色日志、企业门店、排班算法、消息远程协作中选择链路", "形成 IT-AUTH、IT-RBAC、IT-ENT、IT-SCH、IT-MS 等集成用例编号"],
            ["2. 识别调用方与被调方", "Controller、Service、Mapper、Feign、Redis、RabbitMQ、Nacos", "画出 Controller->Service->Mapper 或 Service->Feign->远程服务的调用关系", "明确每条用例验证哪几个组件之间的协作"],
            ["3. 确定真实/替身边界", "本地测试环境能力、远程服务启动成本、数据可控性", "Mapper、Spring MVC、算法落库尽量使用真实组件；跨微服务 HTTP 使用 WireMock 或 MockBean 隔离", "避免一次测试同时依赖过多服务，又能验证接口契约"],
            ["4. 准备数据和环境", "SQL 种子数据、test profile、real-it profile、中间件容器", "初始化用户、角色、门店、岗位、排班任务、班次和消息数据", "测试前置条件可重复、可回归"],
            ["5. 执行请求链", "MockMvc、TestRestTemplate、SpringBootTest、WireMock、Maven", "执行接口请求、Feign 调用、算法计算、Redis/RabbitMQ 读写", "获得 HTTP 状态、JSON 字段、数据库记录和中间件结果"],
            ["6. 复核副作用和证据", "数据库、缓存、队列、Surefire/Failsafe 报告", "检查返回值和数据库/缓存/队列副作用是否一致", "形成集成测试结果表、差异说明和最终结论"],
        ],
        widths=[0.85, 1.65, 2.35, 2.25],
    )
    insert_mermaid_as_lines(
        doc,
        ref,
        [
            "flowchart TD",
            "    A[选择集成场景] --> B[识别调用方与被调方]",
            "    B --> C[确定真实依赖与 Mock/WireMock 边界]",
            "    C --> D[准备 Spring profile、SQL 种子数据和中间件]",
            "    D --> E[执行容器、Mapper、Web、Feign、真实环境测试套件]",
            "    E --> F[校验 HTTP/JSON 返回结果]",
            "    F --> G[校验数据库、Redis、RabbitMQ 或远程契约副作用]",
            "    G --> H[收集 Surefire/Failsafe、日志和结果表证据]",
            "    H --> I[回归相关单元测试和系统测试]",
        ],
    )

    insert_heading(doc, ref, "5.1.5 服务间调用链与依赖边界设计", 3)
    insert_paragraph(
        doc,
        ref,
        "本项目的集成风险主要集中在两类协作：一类是同一服务内部的 Controller、Service、Mapper 组合，另一类是微服务之间通过 OpenFeign、RabbitMQ、Redis 或真实 HTTP 形成的远程协作。第 5 章对这两类协作分别设置集成边界：数据库访问和 Web 链路尽量使用真实 Spring 容器和测试数据库；远程服务调用则使用 WireMock 验证请求路径、请求体、查询参数和业务失败码，真实环境测试再补充 MySQL、Redis、RabbitMQ、Nacos 的可用性验证。",
    )
    insert_caption(doc, ref, "表5-3b 关键服务调用链与真实/Mock 边界表")
    insert_table(
        doc,
        ref,
        ["集成场景", "调用方", "被调方", "调用方式", "接口/操作", "真实/Mock 边界", "校验点", "证据"],
        [
            ["用户邮箱远程查询", "企业服务 MessageServiceImpl", "系统服务 SystemFeignService", "OpenFeign/HTTP POST", "/system/user/listAllMailByUserIdList", "Feign 契约用 WireMock；Service 单元中用 Mockito；真实系统链路在真实环境继续验证", "请求体用户 id 列表、mailList 解析、空列表边界", "FeignClientWireMockTest、MessageServiceImplTest、IT-MS-001"],
            ["消息邮件发送", "企业服务 MessageServiceImpl", "第三方服务 ThirdPartyFeignService", "OpenFeign/HTTP POST", "/thirdParty/mail/send", "WireMock 模拟第三方服务成功/失败；Service 层验证非法邮箱跳过", "EmailDto 序列化、成功 code=200、失败 code=201、非法邮箱不发送", "FeignClientWireMockTest、MessageServiceImplTest、IT-MS-004"],
            ["企业规则复制", "排班/聚合侧 EnterpriseFeignService", "企业服务排班规则接口", "OpenFeign/HTTP GET", "/enterprise/schedulingrule/copySchedulingRule?storeId=...", "WireMock 模拟企业服务返回规则 id 或业务失败码", "storeId 查询参数、ruleId 解析、业务失败码保留", "FeignClientWireMockTest、IT-MS-002"],
            ["忙碌员工查询", "系统/用户侧 ShiftSchedulingCalculateFeignService", "排班计算服务 ShiftUser 接口", "OpenFeign/HTTP POST", "/scheduling/shiftuser/listUserIdListIsBusy", "WireMock 模拟排班服务返回忙碌用户列表", "门店、开始结束时间请求体、userIdListIsBusy 解析", "FeignClientWireMockTest、IT-MS-003"],
            ["日志企业门店名称补全", "系统服务 LoginLog/OperationLog Controller", "企业服务 EnterpriseFeignService", "Feign/测试替身", "企业 id、门店 id 映射查询", "Web 集成中使用集成测试替身返回企业/门店名称", "日志列表返回 enterpriseName、storeName，不只返回 id", "SystemWebLayerIntegrationTest、IT-LOG-002"],
            ["排班算法端到端", "ShiftSchedulingAlgorithmService", "系统用户数据、企业规则数据、排班 Mapper", "Service 调用 + MockBean Feign + DB", "算法参数校验、buildInstance、caculate、结果落库", "系统/企业 Feign 数据用 MockBean 控制；算法 Service、Mapper、数据库真实执行", "任务状态、班次、员工班次结果表写入正确", "ShiftSchedulingAlgorithmEndToEndIntegrationTest、IT-ALG-002"],
            ["真实环境中间件协作", "真实 Spring Boot 服务", "MySQL、Redis、RabbitMQ、Nacos", "HTTP/Redis/RabbitMQ/Nacos Client", "真实接口、Redis key、RabbitMQ 队列、Nacos metrics", "使用 real-it profile 和本地中间件容器", "真实 HTTP 返回、Redis 读写、RabbitMQ 收发、Nacos 服务指标", "SystemServerRealEnvironmentIT、EnterpriseRealEnvironmentIT、ShiftSchedulingRealEnvironmentIT"],
        ],
        widths=[0.9, 1.1, 1.2, 1.05, 1.25, 1.7, 1.55, 1.15],
    )

    insert_heading(doc, ref, "5.1.6 集成测试套件与执行顺序", 3)
    insert_paragraph(
        doc,
        ref,
        "为了让集成测试能够在本地和 CI 环境中重复执行，本章把测试类按套件逻辑组织，而不是把所有测试混在一个结果表中。执行顺序遵循“先轻量、后重依赖”的原则：先启动 Spring 容器和 Mapper 测试，再执行 Web 链路和 Feign 契约测试，最后执行真实环境与中间件相关用例。这样一旦失败，可以根据套件层次判断问题更可能出现在配置、SQL、Web 绑定、远程契约还是外部中间件。",
    )
    insert_caption(doc, ref, "表5-3c 集成测试套件、执行入口与依赖边界表")
    insert_table(
        doc,
        ref,
        ["套件名称", "包含测试类/脚本", "覆盖目标", "依赖边界", "建议执行顺序", "输出证据"],
        [
            ["integration-container-suite", "SystemServerApplicationContextTest、EnterpriseApplicationContextTest、ShiftSchedulingCalculateServerApplicationContextTest", "三个核心服务 Spring 上下文启动和核心 Bean 装配", "外部 Redis/MQ/Nacos 以 test profile 或测试配置隔离", "1", "Surefire/Failsafe 报告、容器启动断言"],
            ["integration-mapper-suite", "UserDaoMapperTest、EnterpriseDaoMapperTest、ShiftSchedulingDaoMapperTest", "Mapper、SQL、实体字段、种子数据和空结果边界", "测试数据库真实执行，外部中间件排除或替换", "2", "SQL 查询结果、实体字段断言"],
            ["integration-web-suite", "SystemWebLayerIntegrationTest、EnterpriseWebLayerIntegrationTest、ShiftSchedulingWebLayerIntegrationTest", "Controller->Service->Mapper 的 Web 请求链路", "Spring MVC 和测试数据库真实；远程服务用替身", "3", "HTTP 200、JSON 字段、列表长度和业务字段断言"],
            ["integration-feign-contract-suite", "FeignClientWireMockTest", "OpenFeign 请求路径、请求体、查询参数和响应结构", "WireMock 模拟远程 HTTP 服务", "4", "WireMock verify、业务 code 和返回数据解析断言"],
            ["integration-algorithm-e2e-suite", "ShiftSchedulingAlgorithmEndToEndIntegrationTest", "算法 Service、实例构建、纯算法执行和结果落库", "系统/企业远程数据用 MockBean，排班数据库真实", "5", "任务状态、日期、班次、员工班次表结果断言"],
            ["integration-real-env-suite", "SystemServerRealEnvironmentIT、EnterpriseRealEnvironmentIT、ShiftSchedulingRealEnvironmentIT", "真实 HTTP、MySQL、Redis、RabbitMQ、Nacos 协作", "本地真实中间件和 real-it profile", "6", "真实接口返回、Redis/RabbitMQ/Nacos 验证结果"],
            ["integration-ci-suite", "Maven test / verify 命令、CI 归档目录", "命令行持续集成执行和报告归档", "依赖本地或 CI 预置环境", "7", "BUILD SUCCESS、测试报告目录、结果汇总表"],
        ],
        widths=[1.15, 1.85, 1.65, 1.35, 0.65, 1.45],
    )

    insert_paragraph(
        doc,
        ref,
        "综上，第 5 章的用例设计与第 4 章单元测试形成承接关系：单元测试证明类和方法局部逻辑正确，集成测试进一步证明这些类在真实容器、真实 SQL、Web 请求链、Feign 契约和真实中间件环境中能够协同工作。对于仍使用 WireMock 或 MockBean 的远程边界，本章明确记录其替身原因，并在真实环境测试和第 6 章系统测试中补充端到端验证。",
    )

    doc.save(OUTPUT)
    print(f"expanded={OUTPUT}")
    print(f"backup={BACKUP}")


if __name__ == "__main__":
    main()
