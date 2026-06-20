# -*- coding: utf-8 -*-

from pathlib import Path

from docx import Document
from docx.oxml import OxmlElement
from docx.table import Table
from docx.text.paragraph import Paragraph


def find_paragraph(doc, text):
    for idx, para in enumerate(doc.paragraphs):
        if para.text.strip() == text:
            return idx, para
    raise ValueError(f"Paragraph not found: {text}")


def insert_paragraph_after(paragraph, text="", style=None):
    new_p = OxmlElement("w:p")
    paragraph._p.addnext(new_p)
    new_para = Paragraph(new_p, paragraph._parent)
    if text:
        new_para.text = text
    if style:
        new_para.style = style
    return new_para


def insert_table_after(doc, paragraph, rows, cols, data):
    table = doc.add_table(rows=rows, cols=cols)
    for r, row in enumerate(data):
        for c, value in enumerate(row):
            table.cell(r, c).text = value
    paragraph._p.addnext(table._tbl)
    return table


def insert_paragraph_after_table(table, text="", style=None):
    new_p = OxmlElement("w:p")
    table._tbl.addnext(new_p)
    new_para = Paragraph(new_p, table._parent)
    if text:
        new_para.text = text
    if style:
        new_para.style = style
    return new_para


def find_table_by_header(doc, header):
    header = list(header)
    for table in doc.tables:
        first_row = [cell.text.strip().replace("\n", " / ") for cell in table.rows[0].cells]
        if first_row == header:
            return table
    raise ValueError(f"Table not found by header: {header}")


def update_auth_user_section(doc):
    heading_index, heading = find_paragraph(doc, "4.2.1 TEST-UT-AUTH/USER 测试用例设计")

    p1 = doc.paragraphs[heading_index + 1]
    p2 = doc.paragraphs[heading_index + 2]
    p3 = doc.paragraphs[heading_index + 3]
    p4 = doc.paragraphs[heading_index + 4]
    p5 = doc.paragraphs[heading_index + 5]
    p6 = doc.paragraphs[heading_index + 6]
    p7 = doc.paragraphs[heading_index + 7]
    p8 = doc.paragraphs[heading_index + 8]

    p1.text = (
        "本模块不是把所有与登录相关的接口简单堆叠在一起，而是围绕“账号建立、账号识别、账号维护、员工信息读取”四条业务链组织单元测试。"
        "其中，账号建立链对应 LoginServiceImpl.userRegister 和 LoginController 中的注册入口；账号识别链对应 isUserNameExit、"
        "usernameCheck、getUserByToken、退出登录和验证码发送；账号维护链对应 UserController.save、directSave、updateStatus、"
        "changePassword、getUserInfoVoByToken；员工信息读取链对应按门店查询用户、按用户 id 查询邮箱与 Map、查询未分配岗位员工等接口。"
    )
    p2.text = (
        "据此，本节功能范围明确为四类："
        "①注册认证功能，包括用户注册、用户名存在性判断、用户名检查、邮件验证码发送、token 用户信息读取、退出登录；"
        "②用户新增与维护功能，包括新增用户、直接保存用户、默认角色绑定、状态修改、密码修改；"
        "③用户/员工查询功能，包括根据 token 组装 UserInfoVo、按门店查询用户、按 id 查询用户邮箱或用户映射；"
        "④员工岗位前置查询功能，包括查询未分配岗位员工。"
        "这样先列清功能边界，后续等价类、判定表和白盒覆盖表就都有统一主线，不会出现这里测注册、那里又突然跳到无关接口的情况。"
    )
    p3.text = (
        "在这四类功能中，本节选“用户注册链”作为黑盒设计主线，因为它同时包含显式输入约束、Redis 验证码状态、"
        "用户名与邮箱唯一性、成功后保存用户与写入布隆过滤器等多个判定环节；再选“用户名存在性判断”和“新增用户保存”"
        "作为白盒主线，用来说明代码分支究竟如何被覆盖。需要单独说明的是，LoginController 中虽然还包含 enterpriseRegister 入口，"
        "但那条链的业务审核、通过/拒绝、企业实体落库属于企业管理模块，因此在本节只保留其控制器附带入口覆盖说明，不作为 AUTH/USER 模块的代表性设计对象。"
    )
    p4.text = (
        "（1）等价类设计过程：本节以 LoginServiceImpl.userRegister 为代表对象，按“显式输入字段 + 外部状态条件”两层展开。"
        "显式输入字段包括 username、password、mail、code；其中 password 还要进一步拆成“非空”和“满足 CheckUtil.passwordCheck 规则”两类约束。"
        "外部状态条件包括 Redis 中邮件验证码是否存在且匹配、数据库中用户名是否已存在、数据库中邮箱是否已注册。"
        "按照这种拆分方式，可以把注册链中最关键的成功、空值、弱口令、验证码错误、用户名重复和邮箱重复场景完整覆盖。"
    )
    p5.text = "表4-4a 用户注册功能等价类划分表"
    p6.text = (
        "说明：userRegister 的真实代码先校验 username、password、mail、code 是否为空，再校验密码是否满足口令规则，"
        "随后读取 Redis 中的邮件验证码，最后检查用户名和邮箱是否已被占用。因此本表把“用户名/密码/邮箱/验证码为空”视为显式无效类，"
        "把“密码不符合规则”视为规则型无效类，把“验证码错误或失效、用户名重复、邮箱重复”视为外部状态无效类；"
        "这样得到的代表值可以直接映射到 LoginServiceMockTest 和参数化注册测试中的具体输入。"
    )
    p7.text = (
        "（2）判定表设计：用户注册不是单一条件判断，而是多个条件按顺序共同决定是否允许保存用户。"
        "因此本节继续使用 userRegister 作为代表对象，将“基础输入是否完整、密码是否满足规则、Redis 验证码是否正确、"
        "用户名是否未占用、邮箱是否未注册、是否允许继续保存”整理成判定表，用于说明哪些组合会进入 userService.save 和布隆过滤器写入分支，"
        "哪些组合会在前置校验阶段直接抛出业务异常。"
    )
    p8.text = "表4-4b 用户注册功能判定表"

    if not any(p.text.strip() == "表4-4c 登录认证与用户员工模块白盒覆盖设计表" for p in doc.paragraphs):
        p9 = insert_paragraph_after(
            p8,
            "说明：由于 userRegister 采用串行短路校验，规则2至规则6中后续尚未到达的条件均记为“-”。也就是说，只要基础输入为空、密码不符合规则或验证码不匹配，方法就会立刻结束，不会继续检查用户名、邮箱或执行保存；只有规则1真正走到 userService.save 与 BloomFilter.add 这两个副作用步骤。规则7用于表示前置输入虽完整，但用户名或邮箱已被系统占用的失败场景。",
        )
        p10 = insert_paragraph_after(
            p9,
            "（3）白盒测试设计：为了让黑盒输入设计与代码执行路径形成闭环，本节再选取两个具有代表性的分支方法。其一是 LoginServiceImpl.isUserNameExit，用于验证“布隆过滤器未命中”“布隆过滤器命中且数据库命中”“布隆过滤器命中但数据库未命中”三类路径；其二是 UserController.save，用于验证用户名重复分支与正常保存分支，以及密码加密、默认头像补全、调用 userService.save 的副作用。这样可以把第 4.2 节从“输入正确/错误”进一步推进到“代码究竟走了哪条路径”。",
        )
        p11 = insert_paragraph_after(p10, "表4-4c 登录认证与用户员工模块白盒覆盖设计表")
        wb_data = [
            ["覆盖编号", "被测方法", "覆盖目标", "分支/路径条件", "测试输入", "预期结果", "对应设计用例"],
            ["WB-AUTH-01", "LoginServiceImpl.isUserNameExit", "分支覆盖", "布隆过滤器未命中", "username=new_user", "返回false，且不查询数据库", "UT-AUTH-003、UT-AUTH-005-01"],
            ["WB-AUTH-02", "LoginServiceImpl.isUserNameExit", "分支+条件覆盖", "布隆过滤器命中，数据库命中", "username=old_user", "返回true，并查询数据库", "UT-AUTH-004、UT-AUTH-005-02"],
            ["WB-AUTH-03", "LoginServiceImpl.isUserNameExit", "分支+条件覆盖", "布隆过滤器命中，数据库未命中", "username=member2", "返回false，并查询数据库", "UT-AUTH-005-03"],
            ["WB-USER-01", "UserController.save", "分支覆盖", "count>0 进入重复用户名分支", "已存在用户名", "返回失败，不调用userService.save", "UT-USER-001"],
            ["WB-USER-02", "UserController.save", "基本路径覆盖", "count==0 进入正常保存分支", "合法新用户", "密码被加密、默认头像被写入、调用save并返回成功", "UT-USER-002"],
            ["WB-USER-03", "UserController.directSave", "语句+副作用覆盖", "保存用户后继续写入默认角色", "user.id=5 的合法请求体", "调用userService.save和userRoleService.save(roleId=3)", "UT-USER-003、UT-USER-010"],
        ]
        wb_table = insert_table_after(doc, p11, len(wb_data), len(wb_data[0]), wb_data)
        p12 = insert_paragraph_after_table(
            wb_table,
            "说明：表4-4c 同时给出分支覆盖与基本路径覆盖的对应关系。其中 WB-AUTH-01 至 WB-AUTH-03 覆盖了 isUserNameExit 的全部关键判断结果，WB-USER-01 至 WB-USER-03 覆盖了新增用户和直接保存用户时最核心的 if/else 分支与副作用语句。由于这些方法的路径规模较小，本节采用代表性独立路径全覆盖，不再额外展开更细的条件组合表。",
        )
        insert_paragraph_after(
            p12,
            "在完成上述功能拆解之后，4.2 模块的总设计表再按“注册认证链—用户识别链—用户维护链—员工查询链”四组组织具体用例。这样阅读时可以先看到模块有哪些功能，再看到每类功能为何采用等价类、判定表或白盒覆盖，而不是只看到零散用例编号。",
        )

    design_table = find_table_by_header(
        doc,
        ["设计用例编号", "对应执行用例", "测试对象", "具体输入/条件", "采用方法", "预期判定依据"],
    )
    design_table.cell(11, 2).text = "附带入口覆盖：企业注册接口"
    design_table.cell(11, 3).text = "企业名称为空"
    design_table.cell(11, 4).text = "边界值、错误推测法"
    design_table.cell(11, 5).text = "仅用于补充 LoginController 入口空值分支；该业务主链归入 4.4 企业模块"

    design_table.cell(12, 2).text = "附带入口覆盖：企业注册验证码缓存写入"
    design_table.cell(12, 3).text = "Redis 中验证码与请求验证码一致"
    design_table.cell(12, 4).text = "场景法"
    design_table.cell(12, 5).text = "仅用于补充 LoginController 缓存写入分支；企业审核与落库归入 4.4"


def process_file(path):
    doc = Document(str(path))
    update_auth_user_section(doc)
    doc.save(str(path))


def main():
    targets = []
    report_check = Path("report_final_check.docx")
    if report_check.exists():
        targets.append(report_check)
    targets.extend(sorted(Path(".").glob("*最终修正版.docx")))
    seen = set()
    for target in targets:
        if target.resolve() in seen:
            continue
        seen.add(target.resolve())
        process_file(target)


if __name__ == "__main__":
    main()
