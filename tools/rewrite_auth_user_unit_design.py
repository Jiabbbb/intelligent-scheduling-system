# -*- coding: utf-8 -*-

from docx import Document


DOC_PATH = r"D:\MyProject\Soft_test\intelligent-scheduling-system\report_final_check.docx"


def set_paragraph_text(paragraph, text):
    paragraph.text = text


def fill_row(row, values):
    for cell, value in zip(row.cells, values):
        cell.text = value


def clear_remaining_rows(table, start_index):
    for row in table.rows[start_index:]:
        for cell in row.cells:
            cell.text = ""


doc = Document(DOC_PATH)

# Fix the previously garbled 4.1.2 explanatory text so Chapter 4 reads coherently.
set_paragraph_text(
    doc.paragraphs[157],
    "单元测试章节采用“先分层、再选法、后落例”的设计思路：先比较等价类划分、边界值分析、判定表驱动、白盒覆盖、错误推测和参数化等方法各自适合的代码层级，再把这些方法映射到本项目已经实现的控制层、服务层和工具层。这样设计的目的，是让后续各模块的用例来源都能追溯到真实代码职责，而不是只按页面功能罗列测试点。",
)
set_paragraph_text(
    doc.paragraphs[158],
    "其中，登录认证与用户员工模块重点覆盖 LoginController、UserController、LoginServiceImpl 以及密码校验、加密、Token 解析等支撑逻辑；排班规则、任务、算法与统计模块则重点覆盖 SchedulingTaskController.update 等规则更新和排班计算分支。不同模块会复用相同的测试理论，但每个理论在本项目中的落点、输入对象和风险重点并不相同。",
)

# Rewrite 4.2.1 with a code-layer-first structure.
paragraph_updates = {
    170: "本节“登录认证与用户员工模块单元测试”不从用户操作流程倒推，而是从源码中已经实现并且可以独立验证的类与方法出发。单元测试发生在开发过程中的分层联调之前，此时很多外围模块还没有完全接通，因此设计重点不是“用户能否完成整条业务链”，而是“当前类本身的输入边界、业务判断、分支路径和局部副作用是否正确”。",
    171: "从代码结构看，本模块包含四类测试对象。Controller 层包括 LoginController 和 UserController，负责接收请求参数、解析 token、做基础空值拦截并封装统一返回；Service 层包括 LoginServiceImpl 与 UserServiceImpl，其中 LoginServiceImpl 承担注册校验、用户名存在性判断等核心业务规则，UserServiceImpl 为用户查询、状态修改和信息封装提供支撑；Dao 层主要是 UserDao、UserRoleDao，负责基础查询与保存；工具与规则支撑类包括 CheckUtil、EncryptionUtil、JwtUtil、VerificationCodeGenerateUtil，分别承担密码规则、密码加密、Token 解析和验证码生成能力。",
    172: "因此，本模块的用例设计按“Controller -> Service -> Dao/工具支撑”的顺序展开。Controller 层主要采用等价类划分法和边界值法，目的是验证接口入口对 token、用户名、状态值、id 集合、邮箱等参数的拦截和解析是否可靠；Service 层主要采用判定表驱动法和白盒覆盖法，目的是把注册逻辑中的多条件组合、布隆过滤器与数据库分流逻辑写清楚；Dao 层在本节只作为协作者说明其验证边界，不把它作为复杂黑盒理论的主要承载对象；工具类则通过参数化与白盒覆盖提供规则支撑。",
    173: "在 Controller 层，LoginController 涉及 userRegister、info、logout、usernameCheck、sendMailCode 等入口；UserController 涉及 listUserByStoreId、getUserMapByIdList、save、directSave、updateStatus、getUserInfoVoByToken、changePassword、listAllMailByUserIdList 等入口。由于这些方法的共同特点是先接收参数、再委派下层，因此测试设计首先要回答两个问题：其一，哪些输入属于合法等价类，允许接口继续向下执行；其二，哪些输入属于非法等价类或边界值，会在入口处被直接拦截，或导致方法走空分支、错误分支。",
    174: "（1）Controller 层等价类与边界值设计：本节把 Controller 用例按照“参数形态 + 参数状态”两条主线拆分。对于 LoginController.usernameCheck，用户名至少要落在‘合法且已存在’与‘合法但不存在’两个有效等价类；对于 LoginController.info，token 的核心边界是‘非空可解析’与‘空值/缺失’；对于 sendMailCode，则需要同时考虑 mail 字段和 type 字段的合法性。对 UserController 而言，updateStatus 的 id/status 组合、getUserMapByIdList 的空集合边界、changePassword 的旧密码错误分支都属于典型入口边界问题。由此形成表4-4a，用于说明 Controller 层每个代表性入口是如何从接口参数规则推出测试用例的。",
    175: "表4-4a Controller 层接口入参等价类与边界值分析表",
    176: "说明：Controller 层并不直接验证数据库规则是否正确，而是验证“入口守门”是否有效。也就是说，等价类表中的每一行都对应一个已经暴露出来的接口参数责任：usernameCheck 负责区分存在与不存在用户名，info 负责拦截空 token，sendMailCode 负责限定邮箱与验证码类型，updateStatus 负责限制状态修改参数，getUserMapByIdList 负责处理空集合边界。这里的用例不是从页面点击动作得来的，而是从方法签名、参数读取和第一层分支条件直接推导出来的。",
    177: "（2）Service 层判定表设计：本模块真正复杂的业务判断集中在 LoginServiceImpl.userRegister。该方法在代码中依次检查用户名是否为空、密码是否为空、密码是否满足 CheckUtil.passwordCheck 规则、邮箱是否为空、验证码是否为空、Redis 中验证码是否正确、用户名是否已存在、邮箱是否已注册，然后才进入 userService.save 与布隆过滤器写入。由于这些条件存在明显的前后依赖和短路关系，仅靠‘成功/失败’两个场景无法说明测试设计依据，因此本节采用判定表把输入完整性、密码规则、验证码状态、用户名唯一性和邮箱唯一性展开为规则列，再映射到保存动作或异常动作。",
    178: "表4-4b 用户注册功能判定表",
    179: "说明：userRegister 的判定表不是教材化示例，而是直接对应 LoginServiceImpl 第56行到第100行的串行校验链。这里特别强调短路特征：前置条件不满足时，后续条件不会继续求值。例如用户名已存在时，邮箱是否已注册这一条件在本次执行中实际上不会再决定结果。因此判定表既要覆盖成功路径，也要覆盖各类提前失败路径，从而说明每个异常分支为什么存在、在哪一层被触发。",
    180: "（3）白盒覆盖设计：在 Service 层与局部业务逻辑明显的 Controller 方法中，还需要补充分支覆盖。LoginServiceImpl.isUserNameExit 是典型的两级分流方法，先看布隆过滤器是否命中，再决定是否访问数据库；如果只做黑盒断言，很容易遗漏‘布隆命中但数据库未命中’这条独立路径。UserController.save 与 directSave 虽然位于 Controller 层，但方法内部包含重复用户名判断、密码加密、默认头像填充、默认角色绑定等局部业务逻辑，因此也必须按白盒方式验证 count>0 分支、正常保存分支以及保存后的角色副作用分支。",
    181: "表4-4c 关键方法白盒覆盖设计表",
    182: "Dao 层和工具支撑类在本节中承担的是“为单元设计提供边界依据”的角色，而不是主表的重点展开对象。具体来说，UserDao、UserRoleDao 主要在后续 Mapper/CRUD 验证中承担真实数据访问；CheckUtil、EncryptionUtil、JwtUtil 则为密码复杂度、加密结果和 token 解析提供可独立验证的规则基础。综合以上分层分析，表4-4将 Controller 入口、Service 判定链和白盒覆盖路径汇总为统一的设计用例清单，并通过“设计用例编号 -> 对应执行用例”把分析过程和实际执行结果连接起来；对于本轮尚未拆成独立执行项的设计分支，在第二列中明确标注为“未单独执行”，避免把设计推导与执行结果混写。",
    183: "表4-4 登录认证与用户员工模块分层设计用例汇总表",
}

for idx, text in paragraph_updates.items():
    set_paragraph_text(doc.paragraphs[idx], text)

# Table 4-4a: controller-layer equivalence classes / boundary values.
table16 = doc.tables[16]
controller_rows = [
    ["功能入口/输入项", "字段", "有效等价类", "有效类说明", "无效等价类", "无效类说明", "代表值", "对应设计用例"],
    ["LoginController.usernameCheck", "username", "V1/V2", "合法用户名且系统已存在；合法用户名且系统不存在", "I1", "用户名为空、全空白或请求路径缺失", "member2、new_member / \"\"", "DC-AUTH-C01，DC-AUTH-C02"],
    ["LoginController.info", "token", "V3", "token 非空且允许继续进行 Jwt 解析", "I2", "token 为空或缺失", "mock-token / \"\"", "DC-AUTH-C03"],
    ["LoginController.sendMailCode", "mail", "V4", "邮箱非空且满足邮件发送的基本格式要求", "I3", "邮箱为空、格式异常或无法作为缓存键使用", "member2@example.com / \"\"", "DC-AUTH-C05"],
    ["LoginController.sendMailCode", "type", "V5", "验证码类型属于约定集合 {0,1}", "I4", "type 缺失或不属于约定类型", "0 / 9", "DC-AUTH-C05"],
    ["UserController.updateStatus", "id,status", "V6", "id 为正整数且 status 取值属于允许状态集合", "I5", "id 为空、status 越界或参数组合无业务意义", "88,1 / \"\",3", "DC-USER-C01"],
    ["UserController.getUserMapByIdList", "userIdList", "V7", "用户 id 集合非空，允许继续查询并封装 Map", "I6", "空集合或 null，方法应直接返回空 Map", "[1,2] / []", "DC-USER-C05"],
]
for row, values in zip(table16.rows, controller_rows):
    fill_row(row, values)

# Table 4-4b: decision table for LoginServiceImpl.userRegister.
table17 = doc.tables[17]
decision_rows = [
    ["条件/动作", "规则1", "规则2", "规则3", "规则4", "规则5", "规则6", "规则7"],
    ["C1 用户名非空", "Y", "N", "Y", "Y", "Y", "Y", "Y"],
    ["C2 密码非空且满足规则", "Y", "-", "N", "Y", "Y", "Y", "Y"],
    ["C3 邮箱与验证码非空", "Y", "-", "-", "N", "Y", "Y", "Y"],
    ["C4 Redis 验证码正确", "Y", "-", "-", "-", "N", "Y", "Y"],
    ["C5 用户名未占用", "Y", "-", "-", "-", "-", "N", "Y"],
    ["C6 邮箱未注册", "Y", "-", "-", "-", "-", "-", "N"],
    ["A1 调用 userService.save", "X", "", "", "", "", "", ""],
    ["A2 调用 BloomFilter.add", "X", "", "", "", "", "", ""],
    ["A3 抛出业务异常/返回失败", "", "X", "X", "X", "X", "X", "X"],
    ["对应设计用例", "DC-AUTH-S01", "DC-AUTH-S02", "DC-AUTH-S03", "DC-AUTH-S04", "DC-AUTH-S05", "DC-AUTH-S06", "DC-AUTH-S07"],
]
for row, values in zip(table17.rows, decision_rows):
    fill_row(row, values)

# Table 4-4c: white-box coverage mapping.
table18 = doc.tables[18]
whitebox_rows = [
    ["覆盖编号", "被测方法", "覆盖目标", "分支/路径条件", "测试输入", "预期结果", "对应设计用例"],
    ["WB-AUTH-01", "LoginServiceImpl.isUserNameExit", "分支覆盖", "布隆过滤器未命中，直接返回", "username=new_user", "返回 false，且不查询数据库", "DC-AUTH-S08"],
    ["WB-AUTH-02", "LoginServiceImpl.isUserNameExit", "分支+条件覆盖", "布隆过滤器命中，数据库命中", "username=old_user", "返回 true，并调用 userService.getUserInfoByUsername", "DC-AUTH-S09"],
    ["WB-AUTH-03", "LoginServiceImpl.isUserNameExit", "分支+条件覆盖", "布隆过滤器命中，数据库未命中", "username=member2", "返回 false，并调用 userService.getUserInfoByUsername", "DC-AUTH-S10"],
    ["WB-USER-01", "UserController.save", "分支覆盖", "count>0，进入重复用户名分支", "已存在用户名", "返回失败，不调用 userService.save", "DC-USER-W01"],
    ["WB-USER-02", "UserController.save", "基本路径+副作用覆盖", "count==0，进入正常保存分支", "合法新用户", "密码被加密、默认头像被写入、调用 save 并返回成功", "DC-USER-W02"],
    ["WB-USER-03", "UserController.directSave", "语句+副作用覆盖", "保存用户后继续写入默认角色", "user.id=5 的合法请求体", "调用 userService.save 和 userRoleService.save(roleId=3)", "DC-USER-W03"],
]
for row, values in zip(table18.rows, whitebox_rows):
    fill_row(row, values)

# Table 4-4 summary: design IDs mapped to executed cases, grouped by layer.
table19 = doc.tables[19]
summary_rows = [
    ["设计用例编号", "对应执行用例", "测试对象", "具体输入/条件", "采用方法", "预期判定依据"],
    ["DC-AUTH-C01", "UT-AUTH-006", "LoginController.usernameCheck", "用户名为已存在账号 member2", "等价类划分", "返回 code=200，isExist=true"],
    ["DC-AUTH-C02", "UT-AUTH-007", "LoginController.usernameCheck", "用户名为新账号 new_member", "等价类划分", "返回 code=200，isExist=false"],
    ["DC-AUTH-C03", "UT-AUTH-008", "LoginController.info", "token 为空字符串", "边界值分析", "返回参数错误，不继续调用 userService.getUserInfo"],
    ["DC-AUTH-C04", "UT-AUTH-008", "LoginController.logout", "请求头携带合法 token", "场景法、Mock 交互验证", "删除 AUTHORITY_PERMISSION 对应缓存并返回成功"],
    ["DC-AUTH-C05", "UT-AUTH-008", "LoginController.sendMailCode", "mail 合法，type=0，Redis 中当前邮箱无旧验证码", "等价类划分、场景法", "发送邮件验证码并写入 Redis 缓存"],
    ["DC-USER-C01", "UT-USER-004", "UserController.updateStatus", "用户 id=88，状态值 status=1", "等价类划分", "调用 userService.updateStatus 并返回成功"],
    ["DC-USER-C02", "UT-USER-005", "UserController.getUserInfoVoByToken", "token 中可解析出有效 userId", "场景法", "返回指定用户的 UserInfoVo"],
    ["DC-USER-C03", "UT-USER-006", "UserController.listUserByStoreId", "storeId=100", "等价类划分", "返回门店用户列表 userInfoVoList"],
    ["DC-USER-C04", "UT-USER-007", "UserController.listAllMailByUserIdList", "用户 id 列表为 [1,2]", "等价类划分", "返回两个邮箱地址"],
    ["DC-USER-C05", "UT-USER-008", "UserController.getUserMapByIdList", "userIdList=[]", "边界值分析", "返回空 Map，且不继续调用用户查询逻辑"],
    ["DC-USER-C06", "UT-USER-009", "UserController.changePassword", "旧密码被 Service 判定非法", "错误推测法", "返回旧密码错误信息"],
    ["DC-AUTH-S01", "UT-AUTH-001", "LoginServiceImpl.userRegister", "基础字段完整、密码合法、验证码正确、用户名邮箱均未占用", "判定表、Mock 交互验证", "保存用户并写入用户名布隆过滤器"],
    ["DC-AUTH-S02", "未单独执行", "LoginServiceImpl.userRegister", "用户名为空或基础输入不完整的代表路径", "判定表、错误推测法", "在前置校验阶段失败，不进入保存流程"],
    ["DC-AUTH-S03", "未单独执行", "LoginServiceImpl.userRegister", "密码为空或密码不满足 CheckUtil.passwordCheck", "判定表、错误推测法", "抛出密码相关异常，不继续校验后续条件"],
    ["DC-AUTH-S04", "未单独执行", "LoginServiceImpl.userRegister", "邮箱/验证码为空", "判定表、错误推测法", "抛出对应参数异常，不进入 Redis 验证"],
    ["DC-AUTH-S05", "UT-AUTH-002", "LoginServiceImpl.userRegister", "Redis 中验证码不存在或与请求值不一致", "判定表、错误推测法", "抛出验证码错误/失效异常"],
    ["DC-AUTH-S06", "未单独执行", "LoginServiceImpl.userRegister", "用户名已被占用", "判定表", "抛出用户名已存在异常，不进入保存逻辑"],
    ["DC-AUTH-S07", "未单独执行", "LoginServiceImpl.userRegister", "邮箱已被注册", "判定表", "抛出邮箱已注册异常，不进入保存逻辑"],
    ["DC-AUTH-S08", "UT-AUTH-003", "LoginServiceImpl.isUserNameExit", "布隆过滤器未命中 new_user", "白盒分支覆盖、Mock 交互验证", "返回 false，且不查询数据库"],
    ["DC-AUTH-S09", "UT-AUTH-004", "LoginServiceImpl.isUserNameExit", "布隆过滤器命中且数据库存在 old_user", "白盒分支覆盖、Mock 交互验证", "返回 true，并查询数据库"],
    ["DC-AUTH-S10", "UT-AUTH-005", "LoginServiceImpl.isUserNameExit", "参数组三态组合：布隆未命中 / 布隆命中且数据库命中 / 布隆命中但数据库未命中", "参数化、白盒分支覆盖", "分别返回 false、true、false"],
    ["DC-USER-W01", "UT-USER-001", "UserController.save", "count>0，用户名已存在", "等价类划分、白盒分支覆盖", "返回失败，不调用保存逻辑"],
    ["DC-USER-W02", "UT-USER-002", "UserController.save", "count==0，合法新用户", "基本路径覆盖、副作用验证", "密码加密、默认头像补全、用户保存成功"],
    ["DC-USER-W03", "UT-USER-003、UT-USER-010", "UserController.directSave", "合法请求体，user.id=5", "语句覆盖、Mock 交互验证", "保存用户，并写入默认角色关系 roleId=3"],
]

for row, values in zip(table19.rows, summary_rows):
    fill_row(row, values)
clear_remaining_rows(table19, len(summary_rows))

# Keep the result table description aligned with the 4.2 module boundary.
table20 = doc.tables[20]
table20.rows[8].cells[2].text = "注册委派、获取用户信息、退出登录、用户名检查、邮件验证码发送"
table20.rows[8].cells[4].text = "用户注册委派、token 为空、退出登录、用户名检查、邮件验证码发送"
table20.rows[8].cells[5].text = "分别返回成功、参数错误、成功、isExist=true、验证码缓存成功"

doc.save(DOC_PATH)
print(DOC_PATH)
