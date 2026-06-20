from pathlib import Path
import shutil

from docx import Document
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Pt


TARGET = Path("智能排班系统测试报告专一版.docx")
BACKUP = Path("智能排班系统测试报告专一版_backup_before_parameterized_scope.docx")
OUTPUT = Path("智能排班系统测试报告专一版_参数化补充版.docx")


def set_run_font(run, size=10.5, bold=False):
    run.font.name = "宋体"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")
    run.font.size = Pt(size)
    run.bold = bold


def set_cell_text(cell, text, header=False):
    cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
    cell.text = ""
    p = cell.paragraphs[0]
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER if header else WD_ALIGN_PARAGRAPH.LEFT
    run = p.add_run(text)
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


def insert_paragraph_after(paragraph, text):
    new_p = OxmlElement("w:p")
    paragraph._p.addnext(new_p)
    p = paragraph._parent.add_paragraph()
    p._p = new_p
    p._element = new_p
    run = p.add_run(text)
    set_run_font(run)
    p.paragraph_format.first_line_indent = Pt(21)
    p.paragraph_format.space_after = Pt(4)
    p.paragraph_format.line_spacing = 1.15
    return p


def find_paragraph(doc, text):
    for paragraph in doc.paragraphs:
        if paragraph.text.strip() == text:
            return paragraph
    raise ValueError(f"paragraph not found: {text}")


def main():
    if not TARGET.exists():
        raise FileNotFoundError(TARGET)
    if not BACKUP.exists():
        shutil.copy2(TARGET, BACKUP)

    doc = Document(TARGET)

    explanation = (
        "需要说明的是，参数化测试并不是覆盖所有六个功能模块的统一形式。"
        "当前项目实际形成参数化测试类的模块主要有三类：登录认证与用户员工模块、"
        "排班规则、任务、班次、员工与算法统计模块、基础支撑模块。"
        "角色权限与日志审计模块、企业门店与组织基础资料模块、消息通知与远程协作模块虽然也存在角色类型、分页条件、发布状态等可参数化输入，"
        "但现有单元测试主要采用 MockMvc、Mockito、场景法、错误推测法和白盒分支覆盖完成验证，未单独形成参数化测试类。"
    )
    anchor = None
    for paragraph in doc.paragraphs:
        if paragraph.text.strip().startswith("参数化测试不是测试结果，而是测试用例组织方式。"):
            anchor = paragraph
            break
    if anchor is None:
        raise RuntimeError("parameterized explanation anchor not found")
    if explanation not in "\n".join(p.text for p in doc.paragraphs):
        insert_paragraph_after(anchor, explanation)

    target_table = None
    for table in doc.tables:
        headers = [cell.text.strip() for cell in table.rows[0].cells]
        if headers == ["参数化编号", "测试类", "参数设计依据", "参数组数", "实际结果"]:
            target_table = table
            break
    if target_table is None:
        raise RuntimeError("parameterized table not found")

    if len(target_table.columns) == 5:
        target_table.add_column(Pt(90))

    headers = ["参数化编号", "所属功能模块", "测试类", "参数来源/设计依据", "参数组数", "在本章中的定位与实际结果"]
    rows = [
        [
            "UT-PARAM-001",
            "基础支撑模块",
            "CheckUtilParameterizedTest",
            "密码校验的等价类划分与边界值分析；覆盖合法类、非法类、最小/最大长度和空值。",
            "12",
            "作为基础规则层参数化测试证据；6 位、30 位、普通字符串、纯特殊字符、纯空格、纯字母、纯数字返回 true，5 位、31 位、空字符串返回 false，null 抛出 NullPointerException。",
        ],
        [
            "UT-PARAM-002",
            "登录认证与用户员工模块",
            "LoginServiceMockParameterizedTest",
            "布隆过滤器命中情况与数据库查询结果的判定表规则；覆盖 Bloom 未命中、Bloom 命中且 DB 命中、Bloom 命中但 DB 未命中。",
            "3",
            "作为 Service 层判定表的执行承载；三组输入分别返回 false、true、false，并验证未命中时不查询数据库。",
        ],
        [
            "UT-PARAM-003",
            "排班规则、任务、班次、员工与算法统计模块",
            "ShiftSchedulingAlgorithmServiceParameterizedTest",
            "排班算法参数完整性判定表和错误推测法；覆盖任务 id、规则 id、工作日期、客流、第一阶段算法、第二阶段算法、第二阶段参数缺失。",
            "7",
            "作为算法 Service 参数校验的参数化证据；各组缺失参数均抛出 SSSException，说明算法入口异常路径已被覆盖。",
        ],
    ]
    for i, header in enumerate(headers):
        set_cell_text(target_table.rows[0].cells[i], header, header=True)
    while len(target_table.rows) < len(rows) + 1:
        target_table.add_row()
    for r_idx, row in enumerate(rows, 1):
        for c_idx, value in enumerate(row):
            set_cell_text(target_table.rows[r_idx].cells[c_idx], value)

    try:
        doc.save(TARGET)
        updated = TARGET
    except PermissionError:
        doc.save(OUTPUT)
        updated = OUTPUT
    print(f"updated={updated}")
    print(f"backup={BACKUP}")


if __name__ == "__main__":
    main()
