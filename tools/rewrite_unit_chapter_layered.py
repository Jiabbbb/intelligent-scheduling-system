from pathlib import Path

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_CELL_VERTICAL_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Pt, Inches


TARGET_SIZE = 12345082


def find_target_docx() -> Path:
    candidates = [
        p
        for p in Path(".").glob("*.docx")
        if p.stat().st_size == TARGET_SIZE and "backup" not in p.name
    ]
    if not candidates:
        raise FileNotFoundError("Cannot locate target docx by known size")
    return candidates[0]


def set_run_font(run, size=10.5, bold=False):
    run.font.name = "宋体"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")
    run.font.size = Pt(size)
    run.bold = bold


def set_paragraph_font(paragraph, size=10.5, bold=False):
    if not paragraph.runs:
        run = paragraph.add_run("")
        set_run_font(run, size=size, bold=bold)
    for run in paragraph.runs:
        set_run_font(run, size=size, bold=bold)


def set_cell_text(cell, text, header=False):
    cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
    cell.text = ""
    p = cell.paragraphs[0]
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER if header else WD_ALIGN_PARAGRAPH.LEFT
    run = p.add_run(str(text))
    set_run_font(run, size=8.5 if not header else 8.5, bold=header)
    p.paragraph_format.space_after = Pt(0)
    p.paragraph_format.line_spacing = 1.05
    tc_pr = cell._tc.get_or_add_tcPr()
    tc_mar = tc_pr.first_child_found_in("w:tcMar")
    if tc_mar is None:
        tc_mar = OxmlElement("w:tcMar")
        tc_pr.append(tc_mar)
    for m in ("top", "left", "bottom", "right"):
        node = tc_mar.find(qn(f"w:{m}"))
        if node is None:
            node = OxmlElement(f"w:{m}")
            tc_mar.append(node)
        node.set(qn("w:w"), "80")
        node.set(qn("w:type"), "dxa")


def keep_with_next(paragraph):
    p_pr = paragraph._p.get_or_add_pPr()
    if p_pr.find(qn("w:keepNext")) is None:
        p_pr.append(OxmlElement("w:keepNext"))


def insert_paragraph(doc, ref, text="", style=None, size=10.5, bold=False):
    p = doc.add_paragraph(style=style)
    if text:
        run = p.add_run(text)
        set_run_font(run, size=size, bold=bold)
    p.paragraph_format.space_after = Pt(4)
    p.paragraph_format.line_spacing = 1.15
    ref.addprevious(p._element)
    return p


def insert_heading(doc, ref, text, level):
    style = f"Heading {level}"
    p = insert_paragraph(doc, ref, text, style=style, size=16 if level == 1 else 12.5, bold=True)
    keep_with_next(p)
    return p


def insert_caption(doc, ref, text):
    p = insert_paragraph(doc, ref, text, style="Normal", size=9.5, bold=True)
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
    for i, h in enumerate(headers):
        set_cell_text(table.rows[0].cells[i], h, header=True)
    for row in rows:
        cells = table.add_row().cells
        for i, value in enumerate(row):
            set_cell_text(cells[i], value)
    ref.addprevious(table._element)
    return table


def _segment(text, label):
    start = text.find(label)
    if start < 0:
        return ""
    start += len(label)
    stops = [
        idx
        for marker in ["；有效类：", "；边界类：", "；无效类："]
        for idx in [text.find(marker, start)]
        if idx >= 0
    ]
    end = min(stops) if stops else len(text)
    return text[start:end].strip(" ；。")


def _standard_equivalence_rows(module):
    rows = []
    for i, row in enumerate(module["eq"], 1):
        method, input_item, class_text, representatives, cases = row
        valid = _segment(class_text, "有效类：") or class_text
        invalid = _segment(class_text, "无效类：") or "空值、格式错误或业务状态不满足接口约束"
        boundary = _segment(class_text, "边界类：")
        if boundary:
            valid = f"{valid}；边界有效类：{boundary}"
        rows.append(
            [
                f"E{i:02d}/I{i:02d}",
                method,
                input_item,
                "按必填性、格式、状态、集合规模或业务上下文划分输入域",
                f"E{i:02d}：{valid}",
                f"I{i:02d}：{invalid}",
                representatives,
                cases,
            ]
        )
    return rows


def _boundary_rows(module):
    rows = []
    for i, row in enumerate(module["eq"], 1):
        method, input_item, _, _, cases = row
        item = input_item.lower()
        if "month" in item or "月份" in input_item:
            rule, below, at, above, expected = "月份取值范围为 1-12", "0", "1、12", "13", "1/12 正常；0/13 应被拒绝或返回空结果"
        elif "page" in item or "limit" in item or "分页" in input_item:
            rule, below, at, above, expected = "分页从第 1 页和正整数条数开始", "page=0 或 limit=0", "page=1，limit=1", "超大 page/limit", "边界页正常返回；非法分页被拦截或按默认值处理"
        elif "list" in item or "数组" in input_item or "集合" in input_item or "ids" in item:
            rule, below, at, above, expected = "集合输入以空集合、单元素、多元素作为边界", "null", "[]、[1]", "[1,2,...]", "空集合返回空结果或不执行副作用；非空集合按元素处理"
        elif "password" in item or "密码" in input_item:
            rule, below, at, above, expected = "密码长度与复杂度存在最小合法边界", "短于规则或缺少字符类型", "最短合法密码", "更长合法密码", "合法密码通过；离点值被拒绝"
        elif "token" in item:
            rule, below, at, above, expected = "认证头存在性和可解析性构成边界", "空 token", "合法 token", "格式错误或过期 token", "合法 token 返回用户上下文；异常 token 返回未认证或空信息"
        elif "file" in item or "文件" in input_item:
            rule, below, at, above, expected = "上传文件按空文件、合法 Excel、超限或类型错误取边界", "空文件", "xls/xlsx 且大小在限制内", "非 Excel 或超过 50MB", "合法文件进入解析；非法文件返回失败"
        elif "date" in item or "日期" in input_item or "时间" in input_item:
            rule, below, at, above, expected = "日期按缺失、单日、跨日或跨月取边界", "开始或结束日期为空", "开始日期=结束日期", "结束日期早于开始日期或跨月", "单日正常展开；非法区间被拒绝"
        elif "id" in item:
            rule, below, at, above, expected = "主键或路径变量按空值、存在值、不存在值取边界", "null", "已存在 id", "不存在 id", "存在值返回记录；空值或不存在值返回失败/空结果"
        else:
            rule, below, at, above, expected = "字符串或状态输入按空值、合法值、非法值取边界", "空值", "合法代表值", "非法格式或未知状态", "合法值正常处理；非法值触发失败或空结果"
        rows.append([f"B{i:02d}", method, input_item, rule, below, at, above, expected, cases])
    return rows


def _white_rows(module):
    return [[f"W{i:02d}", *row] for i, row in enumerate(module["white"], 1)]


METHOD_BRIDGES = {
    "AUTH/USER": [
        ["场景法", "用户注册成功、token 获取用户信息、密码修改等流程需要按真实业务顺序组合输入", "先给出合法验证码、合法用户资料和未占用用户名/邮箱，再验证保存用户、写入布隆过滤器或返回用户信息", "UT-AUTH-001、UT-USER-C-03"],
        ["错误推测法", "验证码错误、旧密码错误、token 异常是登录认证中最容易出错的异常路径", "构造 Redis 验证码与请求验证码不一致、原密码错误、空 token 或坏 token", "UT-AUTH-002、UT-USER-C-03/04"],
        ["Mock 交互验证", "注册、保存用户、绑定默认角色等方法不仅返回结果，还会调用协作者产生副作用", "模拟 Redis、UserService、UserRoleService、BloomFilter，断言 save/add/doAssign 是否被调用", "UT-AUTH-001、UT-USER-W-02"],
        ["参数化测试", "用户名存在性判断和密码规则有多组同结构输入", "将 Bloom 命中/未命中、DB 命中/未命中作为参数组输入同一断言模板", "UT-AUTH-005"],
    ],
    "ROLE/LOG": [
        ["场景法", "按 token 获取待分配角色、待分配菜单和日志查询需要模拟真实管理操作入口", "准备系统/企业/门店管理员 token，再查询角色、菜单或日志视图", "UT-ROLE-003、UT-ROLE-004、UT-LOG-C-01"],
        ["错误推测法", "角色重复、Service 抛出业务异常、日志查询无结果是权限模块常见异常", "让 RoleService 抛出角色已存在异常，或构造无匹配日志条件", "UT-ROLE-001、UT-LOG-C-02"],
        ["Mock 交互验证", "角色分配、菜单分配和权限缓存写入的正确性主要体现在协作者调用和缓存副作用", "断言 roleService.doAssign、menuService.doAssign、RedisTemplate 写入权限 key", "UT-ROLE-002、UT-ROLE-005、UT-ROLE-006"],
        ["分支覆盖", "系统管理员、企业管理员、门店管理员对应不同角色范围和菜单查询路径", "按不同用户类型触发 getRolesByUserId 和 getUserMenuList 的分支", "UT-ROLE-W-01、UT-ROLE-W-02、UT-MENU-W-01"],
    ],
    "ENT/STORE/POS/FESTIVAL/AREA": [
        ["场景法", "企业审核、门店新增、岗位树、节假日和区域树都来自连续业务动作", "准备 token、Redis 企业申请、门店对象或树形基础数据，再验证返回视图和副作用", "UT-ENT-001、UT-ENT-002、UT-STORE-001、UT-STORE-002"],
        ["错误推测法", "企业审核拒绝失败、id 不存在、日期缺失容易导致错误路径", "模拟审核拒绝失败、传入不存在 id 或缺失节假日日期", "UT-ENT-003、UT-STORE-C-01、UT-FEST-C-01"],
        ["Mock 交互验证", "企业保存、门店保存、岗位关系保存要验证请求是否正确转发到 Service", "捕获传给 Service 的对象，断言企业 id、门店 id 或参数集合已写入", "UT-ENT-004、UT-STORE-001"],
        ["分支覆盖", "门店地域名称封装、岗位树递归、节假日日期展开存在条件和循环", "构造含省市区编码的门店、多层岗位节点、单日/多日节假日", "UT-STORE-002、UT-POS-S-01、UT-FEST-C-01"],
    ],
    "RULE/SCHED/ALG/STAT": [
        ["场景法", "排班规则复制、排班任务创建、班次查询和统计查询都需要贴近排班业务流程", "准备门店 token、模板规则、任务日期和班次数据，验证规则、任务、班次和统计返回", "UT-RULE-006、UT-RULE-007、UT-TASK-C-01、UT-STAT-C-01"],
        ["错误推测法", "算法参数缺失、月份越界、上传非 Excel、空员工集合是核心排班中高风险输入", "构造 taskId/ruleId/date/算法参数缺失、month=0/13、empty/txt 文件、空 userIdList", "UT-ALG-W、UT-TASK-C-02、UT-SUSER-C-01"],
        ["Mock 交互验证", "规则 CRUD、任务保存和班次员工关系维护需要确认 Service/Dao 副作用", "断言 save、updateById、removeByIds、replaceOrAddMembersForShift 的调用参数", "UT-RULE-002、UT-RULE-003、UT-RULE-004、UT-SUSER-C-01"],
        ["判定表/参数化", "任务更新和算法计算由多个条件共同决定是否清理结果或抛异常", "把更新类型、日期变化、客流数据和算法参数完整性转为规则列或参数组", "UT-TASK-S、UT-ALG-W"],
    ],
    "MSG/USERMSG/FEIGN": [
        ["场景法", "消息保存、门店消息分页、用户消息查询和按用户列表发送消息都要体现真实通知流程", "准备企业/门店/user token、消息体和用户 id 列表，验证查询参数和保存字段", "UT-MSGCTRL-001、UT-MSGCTRL-002、UT-MSGCTRL-003、UT-MSGCTRL-005"],
        ["错误推测法", "非法邮箱、未知邮件类型、第三方发送失败和 MQ 消费异常是消息链路高风险点", "构造 bad-mail、type=99、EmailService 抛异常或 Feign 返回业务失败码", "UT-MAIL-C-01、UT-MAIL-W、UT-MQ-W-01"],
        ["Mock 交互验证", "消息发送、发布状态修改、批量删除和邮件发送都依赖协作者调用", "断言 messageService、userMessageService、emailService、Channel.basicAck/basicReject 的调用", "UT-MSGCTRL-004、UT-MSGCTRL-006、UT-MQ-W-01"],
        ["契约/远程协作验证", "SystemFeign、EnterpriseFeign、第三方邮件 Feign 需要保证调用失败码和请求头透传", "用 WireMock 或 Feign Mock 固定远端返回，验证本服务保留业务语义", "FeignClientWireMockTest、UT-SUP-W-04"],
    ],
    "SUPPORT": [
        ["等价类与边界值", "密码、邮箱、token、日期工具属于规则函数，输入域清晰", "按合法/非法格式、最小/最大长度、空 token、1 月/12 月/闰年日期选值", "UT-BASE-PWD-01 至 UT-BASE-PWD-08、UT-SUP-C-03/04"],
        ["错误推测法", "null、空字符串、格式错误 token、异常时间段容易触发工具类缺陷", "构造 null password、bad-token、结束时间早于开始时间等异常输入", "UT-BASE-PWD-07、UT-SUP-W-03"],
        ["参数化测试", "规则函数多组输入共享同一断言逻辑", "将密码长度、字符类型、邮箱格式、月份边界组织为参数组", "CheckUtilParameterizedTest、TimeUtilTest"],
        ["白盒/契约测试", "过滤器、Feign 配置和 BloomFilter Bean 的正确性需要覆盖分支和启动契约", "分别触发空 token、合法 token、异常 token，以及请求头透传和 Bean 加载路径", "UT-SUP-W-03、UT-SUP-W-04、UT-SUP-W-05"],
    ],
}


def insert_note(doc, ref, text):
    p = insert_paragraph(doc, ref, text, style="Normal", size=10.5)
    p.paragraph_format.first_line_indent = Pt(21)
    return p


def delete_old_chapter(doc):
    body = doc._body._element
    start_p = None
    end_p = None
    for p in doc.paragraphs:
        text = p.text.strip()
        if text == "4、单元测试":
            start_p = p
        elif text == "5、集成测试":
            end_p = p
            break
    if start_p is None or end_p is None:
        raise RuntimeError("Cannot locate chapter 4 or chapter 5 heading")
    start_idx = body.index(start_p._element)
    end_idx = body.index(end_p._element)
    for el in list(body)[start_idx:end_idx]:
        body.remove(el)
    return list(body)[start_idx]


def add_overview(doc, ref):
    insert_heading(doc, ref, "4、单元测试", 1)
    insert_note(
        doc,
        ref,
        "本章重新按照“功能模块内部分层”的思路组织单元测试设计。每个功能模块先识别代码对象，再分别说明 Controller、Service、Dao 或支撑类承担的职责，并把等价类划分、判定表、白盒分支覆盖和数据访问边界测试放到对应层次中。这样处理可以说明测试用例不是凭经验罗列，而是由代码结构、输入约束、业务判定条件和分支路径逐步推导出来。",
    )
    insert_note(
        doc,
        ref,
        "本章所称单元测试包括 JUnit 参数化测试、Mockito Mock 测试、MockMvc standalone 控制器测试、Mapper 层种子数据测试和少量契约类测试。Controller 层主要验证参数解析、token 上下文、路径变量、请求体和返回封装；Service 层主要验证业务规则、状态分流、远程调用和副作用；Dao 层主要验证 SQL 条件、分页、空结果、关联查询和软删除过滤；基础支撑类主要验证规则函数、token、时间和过滤器等独立行为。",
    )
    insert_heading(doc, ref, "4.1 单元测试范围、环境与分层方法", 2)
    insert_caption(doc, ref, "表4-1 单元测试范围与环境说明表")
    insert_table(
        doc,
        ref,
        ["项目", "说明"],
        [
            ["测试范围", "登录认证与用户员工、角色权限与日志审计、企业门店与组织基础资料、排班规则任务班次员工与算法统计、消息通知用户消息与远程协作、基础支撑能力。"],
            ["执行框架", "JUnit、Mockito、MockMvc、MyBatis-Plus Mapper 测试、Spring Boot Test、WireMock 或 Feign Mock。"],
            ["隔离原则", "被测类真实执行，只模拟旁边一层协作者；Controller 不启动完整网关，Service 不连接真实外部中间件，Dao 使用测试数据验证 SQL。"],
            ["证据来源", "Dev/backend/smart-scheduling-system-server/**/src/test/java 下的测试类、Surefire 报告、JaCoCo 报告和章节对应截图。"],
        ],
        widths=[1.3, 5.8],
    )
    insert_caption(doc, ref, "表4-2 分层测试设计方法选择表")
    insert_table(
        doc,
        ref,
        ["层次", "主要测试对象", "采用方法", "方法选择依据"],
        [
            ["Controller", "请求参数、token、path/body/query、返回 JSON", "等价类划分、边界值、MockMvc", "接口入口的风险集中在输入合法性、空值、集合边界、权限上下文和返回封装。"],
            ["Service", "业务规则、多条件决策、状态更新、远程调用", "判定表、白盒分支覆盖、Mock 交互验证", "多个条件共同决定结果，且存在数据库、缓存、Feign、MQ 等副作用。"],
            ["Dao/Mapper", "SQL 条件、分页、关联查询、空结果", "数据访问边界、CRUD、种子数据验证", "Dao 层职责是数据读取和落库，不适合强行套复杂业务判定表。"],
            ["工具/支撑", "密码、JWT、时间、邮箱、过滤器、配置 Bean", "参数化测试、白盒覆盖、契约测试", "规则函数输入空间清晰，适合用参数组覆盖有效类、无效类和边界值。"],
        ],
        widths=[0.9, 1.8, 1.6, 2.8],
    )
    insert_note(
        doc,
        ref,
        "参数化测试不是一种新的测试设计方法，而是用来承载等价类、边界值或白盒分支输入的一种执行组织方式。例如密码校验的多个输入值来自等价类划分，算法参数校验的多个输入值来自判定条件覆盖，JUnit 参数化只是把这些输入统一注入同一测试方法。",
    )
    insert_note(
        doc,
        ref,
        "因此，后续原用例表中出现的“场景法、错误推测法、Mock 交互验证、参数化测试”不是与等价类、边界值、判定表、白盒测试并列堆砌，而是承担不同环节：等价类和边界值用于确定输入样本，判定表用于推导多条件组合，白盒表用于覆盖代码分支；场景法把这些输入放入真实业务流程，错误推测法补充经验上最可能出错的异常路径，Mock 交互验证则验证保存、缓存、远程调用和 MQ 确认等副作用是否发生。",
    )
    insert_caption(doc, ref, "表4-3 单元测试设计方法与原用例表字段对应关系")
    insert_table(
        doc,
        ref,
        ["原用例表中的设计方法", "在本章设计过程中的位置", "推导方式", "典型对应内容"],
        [
            ["等价类划分", "Controller 层或工具规则层等价类划分表", "根据输入是否必填、格式是否合法、状态是否存在划分有效类和无效类", "用户名存在/不存在、合法邮箱/非法邮箱、合法 id/不存在 id"],
            ["边界值分析", "Controller 层或工具规则层边界值分析表", "在等价类基础上选取空值、单元素、最小合法值、最大合法值和越界值", "密码 5/6/30/31 位、month=0/1/12/13、空集合/单元素集合"],
            ["判定表", "Service 层判定表", "把多个业务条件列为条件桩，把异常、保存、缓存写入等列为动作桩", "注册校验、角色范围、任务更新、邮件发送"],
            ["白盒分支覆盖", "白盒分支覆盖设计表", "选择 if/else、循环、异常处理和副作用明显的方法，给出触发条件和预期结果", "Bloom 命中分支、岗位树递归、MQ ack/reject、token 过滤器"],
            ["场景法", "每个模块的补充方法映射表和原执行用例表", "把已选输入和条件放入连续业务路径，验证从入口到返回或副作用的完整行为", "注册成功、企业审核通过、保存排班规则、消息分页查询"],
            ["错误推测法", "每个模块的补充方法映射表和原执行用例表", "根据历史经验和代码风险补充最可能被漏测的异常输入和失败依赖", "验证码错误、角色重复、审核拒绝失败、非法邮箱、算法参数缺失"],
            ["Mock 交互验证", "Service/Controller 侧副作用验证", "隔离真实依赖，验证被测对象是否调用协作者并传入正确参数", "调用 save、写 Redis、发送 Feign、MQ basicAck/basicReject"],
            ["参数化测试", "等价类、边界值、判定表或白盒分支的执行承载", "同一断言逻辑对应多组输入时，用参数组减少重复并清楚呈现覆盖来源", "密码校验 12 组、用户名存在性 3 组、算法参数缺失 7 组"],
        ],
        widths=[1.15, 1.65, 2.25, 2.05],
    )


MODULES = [
    {
        "heading": "4.2 登录认证与用户员工模块单元测试",
        "code": "AUTH/USER",
        "classes": [
            ["Controller", "LoginController、UserController", "注册、用户名检查、验证码、token 用户信息、用户保存、状态修改、密码修改、门店用户查询。"],
            ["Service", "LoginServiceImpl、UserServiceImpl、UserRoleServiceImpl", "注册校验、用户名存在性判断、用户信息封装、密码修改、默认角色绑定。"],
            ["Dao", "UserDao、UserRoleDao", "用户读取、邮箱列表、未分配岗位用户、用户角色关系落库。"],
            ["支撑依赖", "CheckUtil、EncryptionUtil、JwtUtil、RBloomFilter、StringRedisTemplate", "密码规则、加密、token 解析、验证码缓存、布隆过滤器。"],
        ],
        "intro": "本模块的测试目标是验证用户能否正确注册、识别、查询和维护。Controller 层先处理用户名、密码、验证码、token、id 集合等输入；Service 层再根据 Redis 验证码、用户名是否存在、邮箱是否注册等条件决定注册是否成功；Dao 层负责用户、邮箱和角色关系数据读取。因此本节按 Controller、Service、Dao 分层展开设计。",
        "eq": [
            ["LoginController.usernameCheck", "username", "有效类：用户名存在、用户名不存在；无效类：空字符串、null", "alice、new_user、空值", "UT-AUTH-C-01/02"],
            ["LoginController.info/getUserByToken", "token", "有效类：可解析 token；无效类：空 token、格式错误 token、过期 token", "合法 JWT、空 header、bad-token", "UT-AUTH-C-03/04"],
            ["LoginController.sendMailCode", "mail", "有效类：合法邮箱且未频繁发送；无效类：邮箱格式错误、Redis 中已有验证码", "user@test.com、bad-mail、缓存命中", "UT-AUTH-C-05/06"],
            ["UserController.getUserMapByIdList", "userIdList", "有效类：非空 id 集合；边界类：空集合；无效类：集合中含不存在 id", "[1,2]、[]、[99999]", "UT-USER-C-01/02"],
            ["UserController.changePassword", "oldPassword/newPassword", "有效类：原密码正确且新密码合法；无效类：原密码错误、新密码不符合规则", "Old123456/New123456、wrong/short", "UT-USER-C-03/04"],
            ["UserController.index", "busyStatus、isNeedSearchBusyStatus", "有效类：直接查忙/闲、需要远程判断忙闲、不需要忙闲；边界类：空用户页", "busyStatus=0/1/null", "UT-USER-C-05/06"],
        ],
        "decision": {
            "title": "表4-4b Service 层 userRegister 判定表",
            "headers": ["条件/动作", "R1", "R2", "R3", "R4", "R5", "R6", "R7", "R8"],
            "rows": [
                ["用户名为空", "Y", "N", "N", "N", "N", "N", "N", "N"],
                ["密码为空", "-", "Y", "N", "N", "N", "N", "N", "N"],
                ["密码规则通过", "-", "-", "N", "Y", "Y", "Y", "Y", "Y"],
                ["邮箱为空", "-", "-", "-", "Y", "N", "N", "N", "N"],
                ["验证码为空/错误", "-", "-", "-", "-", "Y", "N", "N", "N"],
                ["用户名已存在", "-", "-", "-", "-", "-", "Y", "N", "N"],
                ["邮箱已注册", "-", "-", "-", "-", "-", "-", "Y", "N"],
                ["抛出对应业务异常", "X", "X", "X", "X", "X", "X", "X", ""],
                ["保存用户并写入布隆过滤器", "", "", "", "", "", "", "", "X"],
                ["对应用例", "UT-AUTH-S-01", "UT-AUTH-S-02", "UT-AUTH-S-03", "UT-AUTH-S-04", "UT-AUTH-S-05", "UT-AUTH-S-06", "UT-AUTH-S-07", "UT-AUTH-S-08"],
            ],
        },
        "white": [
            ["LoginServiceImpl.isUserNameExit", "Bloom 未命中", "分支覆盖", "contains=false", "直接返回 false，不查数据库", "UT-AUTH-W-01"],
            ["LoginServiceImpl.isUserNameExit", "Bloom 命中且 DB 命中", "分支覆盖", "contains=true，UserService 返回用户", "返回 true", "UT-AUTH-W-02"],
            ["LoginServiceImpl.isUserNameExit", "Bloom 命中但 DB 未命中", "分支覆盖", "contains=true，UserService 返回 null", "返回 false", "UT-AUTH-W-03"],
            ["UserController.save", "用户名重复分支", "分支覆盖/副作用验证", "count(username)>0", "返回失败，不调用 save", "UT-USER-W-01"],
            ["UserController.directSave", "默认角色绑定副作用", "语句覆盖/交互验证", "用户保存成功", "保存 UserRole(roleId=3)", "UT-USER-W-02"],
            ["UserController.index", "Feign 返回忙闲用户", "条件覆盖", "isNeedSearchBusyStatus=true 且 Feign 成功", "用户 VO 标记 isBusy", "UT-USER-W-03"],
        ],
        "dao": [
            ["UserDao", "getUserInfoByUsername/getUserInfoByMail", "存在值、空结果、重复约束", "确保注册前置检查能区分重复与未注册。"],
            ["UserDao", "listAllMailByUserIdList", "空集合、单用户、多用户", "支撑消息通知模块批量发送邮箱。"],
            ["UserDao", "getUserListWithoutPosition", "门店有未分配用户、无未分配用户", "支撑岗位分配边界。"],
            ["UserRoleDao", "用户角色关系保存/查询", "保存默认角色、按 user_id 查询", "支撑 directSave 与角色分配。"],
        ],
        "summary": [
            ["Controller", "LoginControllerTest、LoginControllerMockMvcTest、UserControllerTest、UserControllerMockMvcTest", "UT-AUTH-C、UT-USER-C", "参数等价类、token 边界、返回封装"],
            ["Service", "LoginServiceMockTest、LoginServiceMockParameterizedTest", "UT-AUTH-S、UT-AUTH-W", "注册判定表、Bloom 分支、验证码缓存"],
            ["Dao", "UserDaoMapperTest", "UT-USER-D", "用户、邮箱、角色关系 SQL 边界"],
        ],
    },
    {
        "heading": "4.3 角色权限与日志审计模块单元测试",
        "code": "ROLE/LOG",
        "classes": [
            ["Controller", "RoleController、RoleMenuController、MenuController、LoginLogController、OperationLogController", "角色保存、角色分配、菜单分配、登录日志与操作日志查询。"],
            ["Service", "RoleServiceImpl、MenuServiceImpl、RoleMenuServiceImpl、LoginLogServiceImpl、OperationLogServiceImpl", "可分配角色范围、菜单树、按钮权限、日志封装。"],
            ["Dao", "RoleDao、RoleMenuDao、MenuDao、LoginLogDao、OperationLogDao", "权限菜单查询、角色菜单关系、日志分页。"],
            ["支撑依赖", "JwtUtil、RedisTemplate、MenuHelper、RouterHelper", "token 用户类型、权限缓存、菜单树和路由构造。"],
        ],
        "intro": "本模块的测试目标是验证不同身份用户的角色、菜单和日志审计能力。Controller 层的输入主要是 roleId、menuId、分页参数和查询条件；Service 层的核心风险是不同用户类型对应不同可分配范围；Dao 层重点验证角色、菜单和日志查询条件。",
        "eq": [
            ["RoleController.save", "token userId、enterpriseId、storeId", "系统管理员、企业管理员、门店管理员；enterpriseId/storeId 空值", "type=0/1/2，enterpriseId=null", "UT-ROLE-C-01"],
            ["RoleMenuController.doAssign", "roleId、menuIdList", "合法角色+非空菜单；合法角色+空菜单；菜单集合含 null", "roleId=3，[1,2]、[]、[1,null]", "UT-ROLE-C-02"],
            ["MenuController.findNodes", "菜单查询条件", "查询有结果、查询无结果、状态过滤", "status=1、name=不存在", "UT-MENU-C-01"],
            ["LoginLogController.list", "分页与企业/门店条件", "正常分页、空结果、含企业门店名称", "page=1 limit=10", "UT-LOG-C-01"],
            ["OperationLogController.list", "操作日志条件", "按用户、按模块、按企业门店、无匹配", "title=用户管理", "UT-LOG-C-02"],
        ],
        "decision": {
            "title": "表4-6b Service 层角色保存与可分配范围判定表",
            "headers": ["条件/动作", "R1", "R2", "R3", "R4", "R5", "R6"],
            "rows": [
                ["当前用户为系统管理员", "Y", "N", "N", "N", "N", "N"],
                ["当前用户为企业管理员", "N", "Y", "Y", "N", "N", "N"],
                ["当前用户为门店管理员", "N", "N", "N", "Y", "Y", "N"],
                ["企业 id 有效", "-", "Y", "N", "-", "-", "-"],
                ["门店 id 有效", "-", "-", "-", "Y", "N", "-"],
                ["设置系统级角色", "X", "", "", "", "", ""],
                ["设置企业级角色", "", "X", "", "", "", ""],
                ["设置门店级角色", "", "", "", "X", "", ""],
                ["抛出上下文缺失异常", "", "", "X", "", "X", ""],
                ["返回可分配角色为空", "", "", "", "", "", "X"],
                ["对应用例", "UT-ROLE-S-01", "UT-ROLE-S-02", "UT-ROLE-S-03", "UT-ROLE-S-04", "UT-ROLE-S-05", "UT-ROLE-S-06"],
            ],
        },
        "white": [
            ["RoleServiceImpl.getRolesByUserId", "系统管理员分支", "分支覆盖", "user.type=系统管理员", "查询系统角色", "UT-ROLE-W-01"],
            ["RoleServiceImpl.getRolesByUserId", "企业管理员给门店管理员分配", "条件覆盖", "cur=企业管理员，to=门店管理员", "查询企业级角色并限定企业 id", "UT-ROLE-W-02"],
            ["RoleServiceImpl.doAssign", "roleIdList 含 null", "循环分支覆盖", "roleIdList=[1,null,2]", "跳过 null，只保存合法关系", "UT-ROLE-W-03"],
            ["MenuServiceImpl.getUserMenuList", "系统管理员/非系统管理员", "分支覆盖", "user.type=0 或非 0", "分别查询全部菜单或用户菜单", "UT-MENU-W-01"],
            ["MenuServiceImpl.findSysMenuByRoleId", "角色已选菜单标记", "语句覆盖", "roleMenuIds 包含部分菜单", "select 字段 true/false 正确", "UT-MENU-W-02"],
            ["日志 Service", "企业/门店名称封装", "分支覆盖", "日志记录含企业 id 和门店 id", "返回日志 VO 中包含企业门店名称", "UT-LOG-W-01"],
        ],
        "dao": [
            ["RoleDao", "角色分页/按类型查询", "系统级、企业级、门店级、空结果", "保证角色范围隔离。"],
            ["RoleMenuDao", "按 role_id 查询菜单关系", "无菜单、单菜单、多菜单", "保证菜单分配与回显。"],
            ["MenuDao", "findListByUserId", "用户有权限、无权限、停用菜单过滤", "支撑按钮权限和路由树。"],
            ["LoginLogDao/OperationLogDao", "日志分页", "按企业、门店、用户、模块过滤", "支撑审计查询。"],
        ],
        "summary": [
            ["Controller", "RoleMenuControllerTest、LogControllerTest", "UT-ROLE-C、UT-LOG-C", "角色菜单输入等价类、日志查询边界"],
            ["Service", "RoleServiceImpl、MenuServiceImpl 相关测试", "UT-ROLE-S、UT-MENU-W", "角色判定表、菜单树白盒分支"],
            ["Dao", "系统管理 Mapper 测试", "UT-ROLE-D、UT-LOG-D", "权限与日志 SQL 边界"],
        ],
    },
    {
        "heading": "4.4 企业、门店与组织基础资料模块单元测试",
        "code": "ENT/STORE/POS/FESTIVAL/AREA",
        "classes": [
            ["Controller", "EnterpriseController、StoreController、PositionController、FestivalController、ProvinceCityRegionController、EnterpriseStatisticsController、UserPositionController", "企业审核、门店管理、岗位树、节假日、区域字典、用户岗位关系。"],
            ["Service", "EnterpriseServiceImpl、StoreServiceImpl、PositionServiceImpl、FestivalServiceImpl、ProvinceCityRegionServiceImpl、UserPositionServiceImpl", "企业审核、门店地域封装、岗位树递归、节假日日期扩展。"],
            ["Dao", "EnterpriseDao、StoreDao、PositionDao、FestivalDao、ProvinceCityRegionDao、UserPositionDao", "基础资料 CRUD、树节点、软删除与空结果。"],
            ["远程依赖", "SystemFeignService、ThirdPartyFeignService、ShiftSchedulingCalculateFeignService", "企业注册通知、用户信息、排班规则或统计协作。"],
        ],
        "intro": "本模块为排班业务提供组织基础数据。Controller 层要验证企业、门店、岗位、区域、节假日等入口参数；Service 层要验证 token 上下文写入、岗位树递归、节假日扩展和地域名称封装；Dao 层要验证基础资料查询和软删除过滤。",
        "eq": [
            ["EnterpriseController.passEnterpriseRegister", "企业申请对象", "有效类：申请完整且审核通过；无效类：申请缺字段、Service 返回失败", "完整申请、缺企业名、拒绝", "UT-ENT-C-01"],
            ["StoreController.save/info/deleteBatch", "门店对象、id、id 数组", "有效类：合法门店和 id；边界类：空 id 数组；无效类：id 不存在", "storeId=1、[]、999", "UT-STORE-C-01"],
            ["PositionController.getPositionMapByIdList", "positionIdList", "有效类：非空集合；边界类：空集合；无效类：含不存在 id", "[1,2]、[]、[999]", "UT-POS-C-01"],
            ["FestivalController.save/listAllHolidaysOfOneStore", "节假日日期范围", "有效类：合法开始结束日期；边界类：单日节假日；无效类：日期缺失", "2026-01-01 至 2026-01-03", "UT-FEST-C-01"],
            ["ProvinceCityRegionController.getAreaTree", "区域层级", "有效类：省市区均有子节点；边界类：叶子节点；空结果", "广东/深圳/南山", "UT-AREA-C-01"],
        ],
        "decision": {
            "title": "表4-8b Service 层岗位查询条件判定表",
            "headers": ["条件/动作", "R1", "R2", "R3", "R4", "R5"],
            "rows": [
                ["name 为空", "Y", "N", "Y", "N", "N"],
                ["detail 为空", "Y", "Y", "N", "N", "-"],
                ["查询结果为空", "-", "-", "-", "-", "Y"],
                ["仅按门店查询", "X", "", "", "", ""],
                ["按 name 模糊查询", "", "X", "", "", ""],
                ["按 detail 模糊查询", "", "", "X", "", ""],
                ["name/detail 组合查询", "", "", "", "X", ""],
                ["返回 null", "", "", "", "", "X"],
                ["对应用例", "UT-POS-S-01", "UT-POS-S-02", "UT-POS-S-03", "UT-POS-S-04", "UT-POS-S-05"],
            ],
        },
        "white": [
            ["StoreController.list", "门店地域名称封装", "语句覆盖", "门店含省市区 id", "StoreVo 包含省、市、区名称", "UT-STORE-W-01"],
            ["StoreController.save", "token 写入 enterpriseId", "副作用验证", "token 中 enterpriseId=10", "保存对象 enterpriseId=10", "UT-STORE-W-02"],
            ["PositionServiceImpl.buildTree", "父子岗位递归", "路径覆盖", "存在一级、二级、三级岗位", "返回层级 PositionVo", "UT-POS-W-01"],
            ["PositionServiceImpl.findNodes", "查询结果空集合", "分支覆盖", "baseMapper 返回空", "返回 null", "UT-POS-W-02"],
            ["FestivalController.listAllHolidaysOfOneStore", "节假日前后日期修正", "循环覆盖", "一个节假日范围", "调用 correctionDate 并合并结果", "UT-FEST-W-01"],
            ["UserPositionController.save", "先删除旧岗位再保存新岗位", "交互验证", "用户已有岗位", "remove 后 save", "UT-UPOS-W-01"],
        ],
        "dao": [
            ["EnterpriseDao", "企业分页与审核对象读取", "待审核、已审核、空结果", "支撑企业注册审核。"],
            ["StoreDao", "按 enterprise_id 查询门店", "企业有门店、无门店、软删除过滤", "支撑门店隔离。"],
            ["PositionDao", "listAllSonPosition", "父节点、叶子节点、空岗位", "支撑岗位树和排班岗位过滤。"],
            ["FestivalDao", "按 store_id 查询节假日", "单日、多日、无节假日", "支撑排班日期休息日判断。"],
            ["ProvinceCityRegionDao", "区域树读取", "省市区层级、叶子节点", "支撑门店地域封装。"],
        ],
        "summary": [
            ["Controller", "EnterpriseControllerTest、StoreControllerTest、StoreControllerMockMvcTest、PositionControllerMockMvcTest、FestivalControllerMockMvcTest、ProvinceCityRegionControllerMockMvcTest", "UT-ENT-C 至 UT-AREA-C", "基础资料接口等价类和边界值"],
            ["Service", "PositionServiceImplTest、EnterpriseServiceImplContractTest", "UT-POS-S、UT-STORE-W", "岗位树、企业审核、节假日扩展"],
            ["Dao", "EnterpriseDaoMapperTest", "UT-ENT-D", "基础资料 SQL 与空结果"],
        ],
    },
    {
        "heading": "4.5 排班规则、任务、班次、员工与算法统计模块单元测试",
        "code": "RULE/SCHED/ALG/STAT",
        "classes": [
            ["Controller", "RuleController、SchedulingRuleController、SchedulingTaskController、SchedulingDateController、SchedulingShiftController、ShiftUserController、ShiftSchedulingAlgorithmController、ShiftSchedulingStatisticsController", "规则、任务、日期、班次、员工班次、算法和统计接口。"],
            ["Service", "SchedulingRuleServiceImpl、SchedulingTaskServiceImpl、SchedulingDateServiceImpl、SchedulingShiftServiceImpl、ShiftUserServiceImpl、ShiftSchedulingAlgorithmServiceImpl、ShiftSchedulingStatisticsServiceImpl", "任务更新分流、日期查询、员工忙闲、算法参数与结果保存。"],
            ["Dao", "SchedulingRuleDao、SchedulingTaskDao、SchedulingDateDao、SchedulingShiftDao、ShiftUserDao", "任务、日期、班次、员工班次关系和统计 SQL。"],
            ["远程依赖", "EnterpriseFeignService、SystemFeignService、WebSocketServer、ThreadPoolExecutor", "规则复制、用户信息、算法完成通知、异步执行。"],
        ],
        "intro": "本模块是系统核心业务。Controller 层输入复杂，包括任务名称、年月、日期范围、任务 id、岗位集合、用户集合、文件类型和算法参数；Service 层存在任务更新后是否清理结果、算法参数是否完整、员工替换是否合法等判定；Dao 层涉及排班日期、班次和员工关系的关联查询。",
        "eq": [
            ["SchedulingTaskController.list", "taskName、year、month", "有效类：按名称、按月份、组合查询；边界类：无筛选；无效类：月份越界", "taskName=早班、year=2026 month=6", "UT-TASK-C-01"],
            ["SchedulingTaskController.uploadExcelFile", "文件", "有效类：xls/xlsx；无效类：空文件、超过 50MB、非 Excel", "flow.xlsx、empty、flow.txt", "UT-TASK-C-02"],
            ["SchedulingDateController.listDateByCondition", "taskId、positionIdList、userIdList、isSearchUnAssignedShifts", "指定任务/未指定任务，岗位过滤/用户过滤/未分配过滤", "taskId=null，positionIdList=[1]", "UT-DATE-C-01"],
            ["ShiftUserController.replaceOrAddMembersForShift", "shiftId、userIdList、appointType", "有效类：替换/追加；无效类：缺 shiftId、空员工集合", "shiftId=1、shiftId='1|tmp'、[]", "UT-SUSER-C-01"],
            ["ShiftSchedulingStatisticsController", "year、month、type、num", "有效类：合法年月；边界类：1月/12月；无效类：month=0/13", "2026-06、2026-01、month=13", "UT-STAT-C-01"],
        ],
        "decision": {
            "title": "表4-10b Service 层排班任务更新判定表",
            "headers": ["条件/动作", "R1", "R2", "R3", "R4", "R5", "R6"],
            "rows": [
                ["updateType=1", "Y", "Y", "Y", "N", "N", "N"],
                ["起止日期变化", "Y", "N", "N", "-", "-", "-"],
                ["duration/interval 变化", "N", "Y", "N", "-", "-", "-"],
                ["updateType=2", "N", "N", "N", "Y", "Y", "N"],
                ["datevolist 变化", "-", "-", "-", "Y", "N", "-"],
                ["清空 datevolist", "X", "", "", "", "", ""],
                ["删除任务计算结果", "X", "X", "", "X", "", ""],
                ["仅更新任务", "", "", "X", "", "X", "X"],
                ["对应用例", "UT-TASK-S-01", "UT-TASK-S-02", "UT-TASK-S-03", "UT-TASK-S-04", "UT-TASK-S-05", "UT-TASK-S-06"],
            ],
        },
        "white": [
            ["ShiftSchedulingAlgorithmServiceImpl.judgeWhetherSchedulingCalculateVoEffective", "taskId/rule/算法/date/客流缺失", "条件覆盖", "逐项置空", "抛出对应 SSSException", "UT-ALG-W-01"],
            ["SchedulingDateController.listDateByCondition", "无已发布真实任务", "分支覆盖", "taskId=null 且任务列表为空", "返回空 dateEntityMap", "UT-DATE-W-01"],
            ["SchedulingDateController.listDateByCondition", "岗位/用户/未分配筛选", "路径覆盖", "三类筛选分别输入", "调用对应班次查询方法", "UT-DATE-W-02"],
            ["ShiftUserController.replaceOrAddMembersForShift", "复合 shiftId 解析", "分支覆盖", "shiftId='12|virtual'", "取 12 作为真实班次 id", "UT-SUSER-W-01"],
            ["ShiftSchedulingAlgorithmServiceImpl.caculate", "算法成功/异常", "异常分支覆盖", "算法返回 solution 或抛异常", "成功保存结果，异常设置任务状态 3", "UT-ALG-W-02"],
            ["ShiftSchedulingStatisticsController", "月午餐晚餐统计", "回归覆盖", "合法年月", "返回 lunchList/dinnerList 字段", "UT-STAT-W-01"],
        ],
        "dao": [
            ["SchedulingTaskDao", "任务列表、最大结束日期、真实/虚拟任务", "无任务、单任务、多任务、type=0", "支撑任务管理与性能测试查询点。"],
            ["SchedulingDateDao", "日期按月和 task_id 查询", "指定任务、全部已发布任务、空任务", "支撑日历视图。"],
            ["SchedulingShiftDao", "未分配班次、按岗位/用户查询日期", "有未分配、无未分配、岗位/用户过滤", "支撑甘特图和日历标记。"],
            ["ShiftUserDao", "员工忙闲、工作日员工、日期段员工", "时间重叠、不重叠、跨天边界", "支撑员工替换和忙闲状态。"],
        ],
        "summary": [
            ["Controller", "SchedulingTaskControllerMockMvcTest、SchedulingDateControllerMockMvcTest、SchedulingShiftControllerMockMvcTest、ShiftUserControllerMockMvcTest、ShiftSchedulingStatisticsControllerMockMvcTest", "UT-TASK-C 至 UT-STAT-C", "任务、日期、班次、员工和统计入口等价类"],
            ["Service", "ShiftSchedulingAlgorithmServiceImplTest、ShiftSchedulingAlgorithmServiceParameterizedTest、SchedulingShiftServiceImplTest", "UT-TASK-S、UT-ALG-W", "任务更新判定表、算法参数白盒覆盖"],
            ["Dao", "ShiftSchedulingDaoMapperTest", "UT-SCHED-D", "任务、日期、班次、员工关系 SQL"],
        ],
    },
    {
        "heading": "4.6 消息通知、用户消息与远程协作模块单元测试",
        "code": "MSG/USERMSG/FEIGN",
        "classes": [
            ["Controller", "MessageController、UserMessageController、SystemScheduledNoticeController、QuartzController、MailController、OssController、WxApiController", "站内消息、用户消息、定时通知、邮件、OSS、微信入口。"],
            ["Service/Listener", "MessageServiceImpl、UserMessageServiceImpl、SystemScheduledNoticeServiceImpl、QuartzNoticeServiceImpl、EmailServiceImpl、MailSenderListener", "邮件过滤、消息发布、用户消息封装、MQ ack/reject。"],
            ["Dao", "MessageDao、UserMessageDao、SystemScheduledNoticeDao", "消息、用户消息关系、定时通知配置。"],
            ["远程依赖", "SystemFeignService、ThirdPartyFeignService、RabbitMQ Channel、JavaMailSenderImpl", "用户邮箱查询、第三方邮件发送、MQ 确认、邮件服务器。"],
        ],
        "intro": "本模块横跨企业服务和第三方服务。Controller 层重点验证消息和邮件接口入参；Service 层重点验证系统服务 Feign、第三方邮件 Feign、邮箱合法性、发布状态和 MQ 确认逻辑；Dao 层验证消息和用户消息关系。",
        "eq": [
            ["MessageController.save/list", "消息类型、发布状态、分页参数", "企业公开、门店公开、指定用户消息；已发布/未发布；分页边界", "type=0/1/2，page=1", "UT-MSG-C-01"],
            ["UserMessageController", "userMessage id、ids", "详情存在/不存在，保存合法关系，删除空/非空数组", "id=1、ids=[1,2]", "UT-UMSG-C-01"],
            ["MailController.send", "EmailDto", "合法纯文本、合法 HTML、未知 type、非法邮箱", "type=0/1/99", "UT-MAIL-C-01"],
            ["SystemScheduledNoticeController", "通知类型与 cron", "工作通知、休息通知、非法 cron", "workNoticeType=1、bad cron", "UT-NOTICE-C-01"],
        ],
        "decision": {
            "title": "表4-12b Service 层邮件消息发送判定表",
            "headers": ["条件/动作", "R1", "R2", "R3", "R4", "R5", "R6"],
            "rows": [
                ["系统 Feign 返回成功", "N", "Y", "Y", "Y", "Y", "Y"],
                ["邮箱列表为空", "-", "Y", "N", "N", "N", "N"],
                ["邮箱格式合法", "-", "-", "N", "Y", "Y", "Y"],
                ["邮件类型 type=0", "-", "-", "-", "Y", "N", "N"],
                ["邮件类型 type=1", "-", "-", "-", "N", "Y", "N"],
                ["邮件发送器异常", "-", "-", "-", "N", "N", "Y"],
                ["直接返回不发送", "X", "X", "X", "", "", ""],
                ["发送纯文本邮件", "", "", "", "X", "", ""],
                ["发送 HTML 邮件", "", "", "", "", "X", ""],
                ["抛出业务异常", "", "", "", "", "", "X"],
                ["对应用例", "UT-MSG-S-01", "UT-MSG-S-02", "UT-MSG-S-03", "UT-MAIL-S-01", "UT-MAIL-S-02", "UT-MAIL-S-03"],
            ],
        },
        "white": [
            ["MessageServiceImpl.updateMessagePublishStatus", "发布/取消发布", "分支覆盖", "isPublish=1 或 0", "设置 publishTime 或清空 publishTime", "UT-MSG-W-01"],
            ["MessageServiceImpl.buildMessageItemVoList", "机器人兜底", "分支覆盖", "publishUserId=-1 或 null", "发布人显示为系统机器人", "UT-MSG-W-02"],
            ["MessageServiceImpl.listMessageOfUser", "企业公开、门店公开、用户定向消息合并", "路径覆盖", "三类消息均存在", "按发布时间升序返回", "UT-MSG-W-03"],
            ["EmailServiceImpl.send", "type=0/type=1/其他", "分支覆盖", "三类 EmailDto", "分别发送文本、HTML 或返回 false", "UT-MAIL-W-01"],
            ["MailSenderListener.handleStockLockedRelease", "发送成功/失败", "异常分支覆盖", "emailService 成功或抛异常", "basicAck 或 basicReject(requeue=true)", "UT-MQ-W-01"],
        ],
        "dao": [
            ["MessageDao", "按企业、门店、发布状态查询", "企业公开、门店公开、未发布、空结果", "支撑消息列表和用户消息聚合。"],
            ["UserMessageDao", "按 user_id 查询消息关系", "用户有定向消息、无定向消息", "支撑 listMessageOfUser。"],
            ["SystemScheduledNoticeDao", "定时通知配置 CRUD", "启用、停用、删除", "支撑 Quartz 通知配置。"],
        ],
        "summary": [
            ["Controller", "MessageControllerMockMvcTest、UserMessageControllerMockMvcTest、ThirdPartyControllerContractTest", "UT-MSG-C、UT-MAIL-C", "消息和第三方入口等价类"],
            ["Service/Listener", "MessageServiceImplTest、EmailServiceMockTest、MailSenderListenerMockTest", "UT-MSG-S、UT-MAIL-W、UT-MQ-W", "邮件判定表、MQ 白盒分支"],
            ["Dao", "消息相关 Mapper 测试", "UT-MSG-D", "消息与用户消息 SQL 边界"],
        ],
    },
    {
        "heading": "4.7 基础支撑与执行结果汇总",
        "code": "SUPPORT",
        "classes": [
            ["工具类", "CheckUtil、JwtUtil、EncryptionUtil、TimeUtil、DateUtil、MailUtil", "密码规则、token 解析、加密、时间段和邮箱判断。"],
            ["过滤器/配置", "TokenLoginFilter、TokenAuthenticationFilter、IpFlowLimitFilter、FeignConfig、RBloomFilterConfiguration、MailRabbitMQConfig", "认证入口、token 鉴权、限流、Feign 透传、布隆过滤器和 MQ 配置。"],
            ["辅助类", "PageUtils、Query、MenuHelper、RouterHelper、PositionHelper", "分页、查询参数、树结构和路由构造。"],
            ["测试承载", "CheckUtilTest、CheckUtilParameterizedTest、JwtUtilTest、TimeUtilTest、SystemControllerContractTest", "参数化、白盒和契约测试。"],
        ],
        "intro": "基础支撑不属于单一业务功能，但所有业务测试都依赖它。本节不再按 Controller/Service/Dao 强行划分，而按工具规则、过滤器配置和辅助结构三个层次说明测试设计；其中工具规则适合等价类和参数化测试，过滤器配置适合白盒和契约测试。",
        "eq": [
            ["CheckUtil.passwordCheck", "password", "有效类：长度和字符组合满足规则；无效类：过短、无数字、无字母、含非法字符、空值", "Abc12345、123、abcdefg、12345678、空", "UT-SUP-C-01"],
            ["MailUtil.judgeWhetherTheMailIsLegal", "mail", "有效类：标准邮箱；无效类：缺 @、缺域名、空值", "a@b.com、abc、a@", "UT-SUP-C-02"],
            ["JwtUtil", "token", "有效类：含 username/userId/type/storeId；无效类：空 token、格式错误、缺字段", "合法 JWT、bad-token", "UT-SUP-C-03"],
            ["TimeUtil/DateUtil", "日期和时间", "有效类：月初月末、跨月、正常时间段；边界类：1月、12月、闰年", "2026-01、2026-12、2024-02", "UT-SUP-C-04"],
        ],
        "decision": {
            "title": "表4-14b 基础支撑规则判定表",
            "headers": ["条件/动作", "R1", "R2", "R3", "R4", "R5"],
            "rows": [
                ["密码非空", "N", "Y", "Y", "Y", "Y"],
                ["长度满足要求", "-", "N", "Y", "Y", "Y"],
                ["包含字母", "-", "-", "N", "Y", "Y"],
                ["包含数字", "-", "-", "-", "N", "Y"],
                ["返回 false", "X", "X", "X", "X", ""],
                ["返回 true", "", "", "", "", "X"],
                ["对应用例", "UT-SUP-S-01", "UT-SUP-S-02", "UT-SUP-S-03", "UT-SUP-S-04", "UT-SUP-S-05"],
            ],
        },
        "white": [
            ["JwtUtil", "token 字段解析", "语句覆盖", "token 中包含 username、enterpriseId、storeId、userType", "分别返回字段值", "UT-SUP-W-01"],
            ["TimeUtil", "月份首尾日期", "边界覆盖", "1月、12月、闰年2月", "返回正确月初月末", "UT-SUP-W-02"],
            ["TokenAuthenticationFilter", "空 token/合法 token/异常 token", "分支覆盖", "三类请求", "放行、建立认证或返回未认证", "UT-SUP-W-03"],
            ["FeignConfig", "请求头透传", "契约覆盖", "当前请求含 token", "Feign RequestTemplate 携带 token", "UT-SUP-W-04"],
            ["RBloomFilterConfiguration", "Bean 加载", "配置覆盖", "RedissonClient 可用", "创建用户注册布隆过滤器", "UT-SUP-W-05"],
        ],
        "dao": [
            ["PageUtils/Query", "分页参数", "page/limit 正常、缺省、非法值", "支撑所有列表接口。"],
            ["MenuHelper/RouterHelper/PositionHelper", "树结构构造", "有根节点、无根节点、多层级、空集合", "支撑菜单、路由和岗位树。"],
            ["过滤器/配置 Bean", "Spring Bean 加载", "Bean 存在、依赖缺失、配置值缺省", "支撑系统启动和契约测试。"],
        ],
        "summary": [
            ["工具规则", "CheckUtilTest、CheckUtilParameterizedTest、JwtUtilTest、TimeUtilTest", "UT-SUP-C、UT-SUP-S", "密码、token、时间等价类和判定表"],
            ["过滤器/配置", "SystemControllerContractTest、ApplicationContextTest", "UT-SUP-W", "鉴权、限流、Feign、BloomFilter 配置"],
            ["辅助结构", "MenuHelper、RouterHelper、PositionHelper 相关用例", "UT-SUP-D", "分页和树结构边界"],
        ],
    },
]


def add_module(doc, ref, idx, module):
    insert_heading(doc, ref, module["heading"], 2)
    insert_note(doc, ref, module["intro"])
    insert_heading(doc, ref, f"{module['heading'].split()[0]}.1 代码对象与分层职责", 3)
    insert_caption(doc, ref, f"表4-{idx}a {module['code']} 模块代码对象分层表")
    insert_table(doc, ref, ["层次", "类/对象", "本模块职责"], module["classes"], widths=[0.9, 2.3, 3.9])

    if module["code"] == "SUPPORT":
        black_box_heading = "工具规则层等价类划分与边界值分析"
        black_box_note = "基础支撑模块没有统一的 HTTP Controller 入口，主要测试对象是规则函数、token 工具、时间工具和过滤器配置。因此本层仍采用黑盒输入域分析，但先用等价类划分表确定有效类和无效类，再用边界值表补充长度、空值、月份、token 等临界输入。"
        table_scope = "工具规则层"
    else:
        black_box_heading = "Controller 层等价类划分与边界值分析"
        black_box_note = "Controller 层是 HTTP 请求进入业务代码的第一层，主要风险不是复杂算法，而是请求字段是否完整、token 上下文是否能解析、集合参数是否为空、路径变量是否越界以及返回 JSON 是否包含预期字段。因此本层先用等价类划分法确定有效输入类和无效输入类，再用边界值分析法补充空值、单元素、最小合法值、越界值等临界样本，并通过 MockMvc 或直接控制器调用验证。"
        table_scope = "Controller 层"
    insert_heading(doc, ref, f"{module['heading'].split()[0]}.2 {black_box_heading}", 3)
    insert_note(
        doc,
        ref,
        black_box_note,
    )
    insert_caption(doc, ref, f"表4-{idx}b-1 {module['code']} {table_scope}等价类划分表")
    insert_table(
        doc,
        ref,
        ["编号", "测试对象", "输入项", "划分依据/规则", "有效等价类", "无效等价类", "代表值", "推导用例"],
        _standard_equivalence_rows(module),
        widths=[0.55, 1.35, 0.9, 1.55, 1.65, 1.65, 1.1, 0.8],
    )
    insert_note(
        doc,
        ref,
        "上表的作用是把输入域先分成互不交叉、能代表同类处理结果的有效类和无效类。后续测试用例不是随意挑值，而是从每个等价类中选择代表值；若一个输入同时存在集合规模、日期范围或长度限制，则继续在边界值表中细化临界点。",
    )
    insert_caption(doc, ref, f"表4-{idx}b-2 {module['code']} {table_scope}边界值分析表")
    insert_table(
        doc,
        ref,
        ["编号", "测试对象", "输入项", "边界规则", "下点/离点", "边界点", "上点/离点", "预期结果", "推导用例"],
        _boundary_rows(module),
        widths=[0.45, 1.2, 0.8, 1.45, 0.85, 0.85, 0.9, 1.45, 0.75],
    )

    insert_heading(doc, ref, f"{module['heading'].split()[0]}.3 Service 层判定表设计", 3)
    insert_note(
        doc,
        ref,
        "Service 层承担业务规则组合和状态分流。凡是多个条件共同决定结果的逻辑，均先列出条件和动作，再合并不可能或等价的组合，最后把每一条规则映射为测试用例。这样可以避免只测“正常成功”而遗漏失败路径。",
    )
    insert_caption(doc, ref, module["decision"]["title"])
    insert_table(doc, ref, module["decision"]["headers"], module["decision"]["rows"])
    insert_note(
        doc,
        ref,
        "判定表中 Y 表示条件满足，N 表示条件不满足，空白动作表示该规则下不执行该动作。互斥条件或前置条件已经在规则列中合并，例如上游必填项不满足时，后续数据库、缓存或远程依赖不再继续判定；每条规则最终都映射到一个可执行的单元测试用例。",
    )

    insert_heading(doc, ref, f"{module['heading'].split()[0]}.4 白盒分支覆盖设计", 3)
    insert_note(
        doc,
        ref,
        "白盒测试选择本模块中有 if/else、循环、异常处理或副作用的真实方法。覆盖目标以分支覆盖和条件覆盖为主，同时验证数据库保存、缓存写入、Feign 调用、MQ 确认等副作用是否发生。",
    )
    insert_caption(doc, ref, f"表4-{idx}c {module['code']} 白盒分支覆盖设计表")
    insert_table(
        doc,
        ref,
        ["编号", "类/方法", "分支或条件描述", "覆盖目标", "触发输入/前置条件", "预期结果", "对应用例"],
        _white_rows(module),
        widths=[0.5, 1.35, 1.25, 0.9, 1.45, 1.25, 0.75],
    )

    insert_heading(doc, ref, f"{module['heading'].split()[0]}.5 Dao 层与数据访问边界设计", 3)
    insert_note(
        doc,
        ref,
        "Dao 层不承担复杂业务决策，重点验证 SQL 条件、分页、空结果、软删除过滤和关联查询是否正确。该层用例主要通过 Mapper 测试、种子数据和断言结果集完成。",
    )
    insert_caption(doc, ref, f"表4-{idx}d {module['code']} Dao 层数据访问测试设计表")
    insert_table(doc, ref, ["Dao/对象", "验证点", "边界场景", "设计目的"], module["dao"], widths=[1.3, 1.8, 1.8, 2.2])

    insert_heading(doc, ref, f"{module['heading'].split()[0]}.6 本模块用例设计方法与执行用例汇总", 3)
    insert_note(
        doc,
        ref,
        "前面的等价类表、边界值表、判定表和白盒表解决“测试输入和覆盖目标从哪里来”的问题；原用例表中的场景法、错误推测法、Mock 交互验证解决“这些输入如何落到真实业务路径、异常经验和协作者副作用上”的问题。两部分合在一起，才构成本模块完整的用例设计过程。",
    )
    insert_caption(doc, ref, f"表4-{idx}e-1 {module['code']} 补充设计方法与原用例表对应关系")
    insert_table(
        doc,
        ref,
        ["补充设计方法", "适用原因", "本模块推导过程", "对应原用例/执行用例"],
        METHOD_BRIDGES[module["code"]],
        widths=[1.0, 1.9, 2.4, 1.8],
    )
    insert_caption(doc, ref, f"表4-{idx}e-2 {module['code']} 单元测试用例汇总表")
    insert_table(
        doc,
        ref,
        ["层次", "承载测试类/脚本", "用例编号范围", "覆盖重点"],
        module["summary"],
        widths=[0.8, 2.8, 1.4, 2.1],
    )
    insert_note(
        doc,
        ref,
        "本模块用例汇总表只列执行承载和覆盖重点，详细输入由前面的等价类表、边界值表、判定表、白盒表以及补充方法映射表共同推导。测试结果表在执行章节中对应记录通过、失败或阻塞情况，避免把设计过程和执行结果混在同一张表中。",
    )


def add_final_summary(doc, ref):
    insert_heading(doc, ref, "4.8 单元测试执行结果与缺陷归纳", 2)
    insert_note(
        doc,
        ref,
        "按上述分层设计重新梳理后，第 4 章的用例来源可以形成完整证据链：Controller 层用等价类和边界值解释接口输入如何选取；Service 层用判定表解释多条件业务结果如何推导；白盒表解释关键分支、副作用和异常路径如何覆盖；Dao 层解释 SQL 和空结果边界如何验证；场景法把正常业务路径串起来，错误推测法补充高风险异常路径，Mock 交互验证说明保存、缓存、远程调用和 MQ 确认等副作用是否真的发生。执行统计仍沿用原有 JUnit、Mockito、MockMvc、Mapper 和契约测试结果。",
    )
    insert_caption(doc, ref, "表4-18 单元测试套件与执行入口汇总表")
    insert_table(
        doc,
        ref,
        ["测试套件", "测试层级", "包含内容", "执行入口", "输出结果"],
        [
            ["system-unit-suite", "系统服务单元测试", "登录、用户、角色、菜单、日志、基础系统接口", "sss-system-server/src/test/java 与 common/sss-system/src/test/java", "Surefire 报告、控制器与 Service 断言"],
            ["enterprise-unit-suite", "企业服务单元测试", "企业、门店、岗位、节假日、区域、消息、用户岗位", "sss-enterprise/src/test/java", "MockMvc、Mockito、Mapper 断言"],
            ["scheduling-unit-suite", "排班服务单元测试", "规则、任务、日期、班次、员工班次、算法、统计", "shift-scheduling-calculate-service/src/test/java", "算法参数化、Mapper、MockMvc 报告"],
            ["third-party-unit-suite", "第三方服务单元测试", "邮件发送、MQ 监听、第三方 Controller 契约", "sss-third-party/src/test/java", "邮件成功/失败、ack/reject 断言"],
            ["support-unit-suite", "基础支撑单元测试", "密码、JWT、时间、过滤器、配置、树构造", "framework/**/src/test/java 与各模块契约测试", "参数化与配置加载断言"],
        ],
        widths=[1.4, 1.2, 2.0, 1.8, 1.3],
    )
    insert_caption(doc, ref, "表4-19 单元测试发现问题与后续处理表")
    insert_table(
        doc,
        ref,
        ["问题编号", "发现层次", "所属模块", "问题表现", "后续处理"],
        [
            ["PR-UT-001", "Service/统计接口", "排班规则、任务、班次、员工与算法统计", "月午餐人数统计返回字段与前端期望不一致。", "登记缺陷 ISS-14，修正字段映射后执行单元和系统回归。"],
            ["PR-UT-002", "Controller/权限边界", "角色权限与日志审计", "部分管理接口在单元测试中只能验证方法行为，真实鉴权边界需进入系统测试验证。", "在第 6 章 Selenium 权限边界中补充低权限直达页面用例。"],
            ["PR-UT-003", "外部依赖", "消息通知与远程协作", "邮件服务器、RabbitMQ、Feign 在单元测试中采用 Mock，无法证明真实链路可用。", "在第 5 章集成测试中补充服务调用链和 MQ/Feign 契约验证。"],
        ],
        widths=[1.0, 1.2, 1.8, 2.3, 1.6],
    )
    insert_note(
        doc,
        ref,
        "因此，本章的结论不是简单写“单元测试通过”，而是说明各模块已经按照分层职责完成了测试设计和执行：Controller 输入边界得到覆盖，Service 业务判定和白盒分支得到覆盖，Dao 数据访问边界得到验证，基础支撑规则通过参数化测试补充覆盖。对于真实跨服务、真实数据库、中间件和浏览器权限边界，本章只给出单元层证据，后续在集成测试、系统自动化测试和安全测试中继续验证。",
    )


def main():
    path = find_target_docx()
    doc = Document(path)
    ref = delete_old_chapter(doc)
    add_overview(doc, ref)
    for idx, module in zip(["4", "6", "8", "10", "12", "14"], MODULES):
        add_module(doc, ref, idx, module)
    add_final_summary(doc, ref)
    doc.save(path)
    print(f"Rewrote chapter 4 in {path}")


if __name__ == "__main__":
    main()
