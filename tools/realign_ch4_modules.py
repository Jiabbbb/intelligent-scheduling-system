# -*- coding: utf-8 -*-

from docx import Document


DOC_PATH = "report_final_check.docx"


def find_paragraph_index(doc, text):
    for i, para in enumerate(doc.paragraphs):
        if para.text.strip() == text:
            return i
    raise ValueError(f"Paragraph not found: {text}")


def set_table(table, rows):
    for r, row in enumerate(rows):
        for c, value in enumerate(row):
            table.cell(r, c).text = value


def main():
    doc = Document(DOC_PATH)

    auth_idx = find_paragraph_index(doc, "4.2.1 TEST-UT-AUTH/USER 测试用例设计")
    doc.paragraphs[auth_idx + 1].text = (
        "AUTH/USER 模块的设计过程先从系统中的两条业务主线展开：一条是用户注册与账号建立链，"
        "另一条是后台用户维护链。前者对应 LoginServiceImpl.userRegister，重点关注用户名、密码、"
        "邮箱、验证码和 Redis 校验状态如何共同决定注册结果；后者对应 UserController.save、"
        "directSave、updateStatus、getUserInfoVoByToken 等接口，重点关注用户名查重、密码加密、"
        "默认头像补全、默认角色绑定以及 token 解析后的用户信息封装。这样拆解后，可以把“输入合法性”"
        "和“状态副作用”分别映射到不同方法上，而不是把所有用户相关接口混成一张松散的用例表。"
    )
    doc.paragraphs[auth_idx + 2].text = "（1）等价类设计过程：本节以 LoginServiceImpl.userRegister 为代表对象，按“显式输入字段 + 外部状态条件”两层展开。显式输入字段包括 username、password、mail、code；其中 password 还要继续细分为‘非空’与‘满足 CheckUtil.passwordCheck 规则’两个约束。外部状态条件包括 Redis 中邮件验证码是否存在且匹配、数据库中用户名是否已存在、数据库中邮箱是否已注册。按照这种拆分方式，可以把注册链中最常见的成功、空值、弱口令、验证码错误、用户名重复和邮箱重复等情况完整覆盖。"
    doc.paragraphs[auth_idx + 3].text = "表4-4a 用户注册功能等价类划分表"
    doc.paragraphs[auth_idx + 4].text = (
        "说明：userRegister 的真实代码先校验 username、password、mail、code 是否为空，再校验密码是否满足口令规则，"
        "随后读取 Redis 中的邮件验证码，最后检查用户名和邮箱是否已被占用。因此本表把“用户名/密码/邮箱/验证码为空”"
        "视为显式无效类，把“密码不符合规则”视为规则型无效类，把“验证码错误或失效、用户名重复、邮箱重复”视为外部状态无效类；"
        "这样得到的代表值可以直接映射到 LoginServiceMockTest 和参数化注册测试中的具体输入。"
    )
    doc.paragraphs[auth_idx + 5].text = (
        "（2）判定表设计：用户注册不是单一条件判断，而是多个条件按顺序共同决定是否允许保存用户。"
        "因此本节继续使用 userRegister 作为代表对象，将“基础输入是否完整、密码是否满足规则、Redis 验证码是否正确、"
        "用户名是否未占用、邮箱是否未注册、是否允许继续保存”整理成判定表，用于说明哪些组合会进入 userService.save 和"
        "布隆过滤器写入分支，哪些组合会在前置校验阶段直接抛出业务异常。"
    )
    doc.paragraphs[auth_idx + 6].text = "表4-4b 用户注册功能判定表"
    doc.paragraphs[auth_idx + 7].text = (
        "说明：由于 userRegister 采用串行短路校验，规则2至规则6中后续尚未到达的条件均记为“-”。"
        "也就是说，只要基础输入为空、密码不符合规则或验证码不匹配，方法就会立刻结束，不会继续检查用户名、邮箱或执行保存；"
        "只有规则1真正走到 userService.save 与 BloomFilter.add 这两个副作用步骤。规则7用于表示前置输入虽完整，"
        "但用户名或邮箱已被系统占用的失败场景。"
    )

    table_4_4a = doc.tables[16]
    set_table(
        table_4_4a,
        [
            ["输入项/状态", "字段", "有效等价类", "有效类说明", "无效等价类", "无效类说明", "代表值", "对应设计用例"],
            ["用户名 username", "用户名", "V1", "非空且数据库中不存在的用户名", "I1", "空用户名或仅空白字符", "member2 / \"\"", "TC-UT-AUTH-EQ-01, TC-UT-AUTH-EQ-02"],
            ["密码 password", "密码", "V2", "非空且能够继续进入口令规则校验", "I2", "空密码", "Abc12345 / \"\"", "TC-UT-AUTH-EQ-01, TC-UT-AUTH-EQ-03"],
            ["口令规则", "密码复杂度", "V3", "满足 CheckUtil.passwordCheck 的合法口令", "I3", "不满足口令规则的弱口令", "Abc12345 / 123456", "TC-UT-AUTH-EQ-01, TC-UT-AUTH-EQ-04"],
            ["邮箱 mail", "邮箱", "V4", "非空且未被系统注册的邮箱", "I4", "空邮箱或已被占用邮箱", "member2@example.com / \"\"", "TC-UT-AUTH-EQ-01, TC-UT-AUTH-EQ-05"],
            ["验证码 code", "验证码", "V5", "非空且与 Redis 中邮件验证码一致", "I5", "空验证码", "2468 / \"\"", "TC-UT-AUTH-EQ-01, TC-UT-AUTH-EQ-06"],
            ["外部状态", "Redis/唯一性状态", "V6", "Redis 验证码命中且用户名、邮箱均未占用", "I6", "验证码失效/错误，或用户名、邮箱已存在", "Redis=2468 / Redis=0000", "TC-UT-AUTH-EQ-01, TC-UT-AUTH-EQ-07"],
        ],
    )

    table_4_4b = doc.tables[17]
    set_table(
        table_4_4b,
        [
            ["条件/动作", "规则1", "规则2", "规则3", "规则4", "规则5", "规则6", "规则7"],
            ["C1 基础输入完整", "Y", "N", "Y", "Y", "Y", "Y", "Y"],
            ["C2 密码满足规则", "Y", "-", "N", "Y", "Y", "Y", "Y"],
            ["C3 Redis 验证码正确", "Y", "-", "-", "N", "Y", "Y", "Y"],
            ["C4 用户名未占用", "Y", "-", "-", "-", "N", "Y", "N"],
            ["C5 邮箱未注册", "Y", "-", "-", "-", "-", "N", "N"],
            ["C6 允许继续保存", "Y", "-", "-", "-", "-", "-", "N"],
            ["A1 调用 userService.save", "X", "", "", "", "", "", ""],
            ["A2 写入 BloomFilter", "X", "", "", "", "", "", ""],
            ["A3 抛出业务异常/返回失败", "", "X", "X", "X", "X", "X", "X"],
            ["对应设计用例", "TC-UT-AUTH-DT-01", "TC-UT-AUTH-DT-02", "TC-UT-AUTH-DT-03", "TC-UT-AUTH-DT-04", "TC-UT-AUTH-DT-05", "TC-UT-AUTH-DT-06", "TC-UT-AUTH-DT-07"],
        ],
    )

    ent_idx = find_paragraph_index(doc, "4.4.1 TEST-UT-ENT/STORE/POS/FESTIVAL/AREA 测试用例设计")
    doc.paragraphs[ent_idx + 1].text = (
        "本节的设计过程应从“组织基础资料如何为后续排班提供主数据”出发，而不是把企业、门店、岗位、节假日和区域接口逐个罗列。"
        "这里包含企业审核与企业资料、门店、岗位、节假日、用户岗位关系、区域字典和企业统计七类对象。需要特别说明的是："
        "企业注册申请虽然由登录模块入口提交，但真正的待审核申请读取、审核通过/拒绝、Redis 中注册信息处理以及企业实体落库"
        "都属于企业管理链，因此相关测试设计应放在本节，而不应放在 4.2 的登录认证模块中。"
    )
    label_para = doc.paragraphs[ent_idx + 2]
    label_para.insert_paragraph_before(
        "在具体拆解时，本节先按五类规则抽取测试点：一是实体字段合法性，例如企业名称、门店地址、岗位名称、节假日日期和区域编码是否为空或越界；"
        "二是上下文写入正确性，例如 StoreController.save 是否从 token 中写入 enterpriseId，岗位和节假日是否写入当前门店上下文；"
        "三是父子/树形关系合法性，例如岗位树、区域树和岗位递归查询是否保持层级正确；四是删除与批量处理边界，例如空 id 集合、空用户列表和批量删除是否误操作；"
        "五是统计结果封装，例如企业统计是否按年份返回完整月份序列。按照这个顺序展开后，4.4 模块中的企业审核、门店维护、岗位结构、节假日、用户岗位关系、区域字典和企业统计用例就能自然挂到各自的业务对象上。"
    )

    doc.save(DOC_PATH)


if __name__ == "__main__":
    main()
