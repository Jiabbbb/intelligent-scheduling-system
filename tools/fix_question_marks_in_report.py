# -*- coding: utf-8 -*-
from docx import Document
from docx.oxml.ns import qn


DOC = r".\report_final_check.docx"
OUT = r".\report_final_check_no_questionmarks.docx"


def u(s):
    return s.encode("utf-8").decode("unicode_escape")


def set_text(paragraph, text):
    paragraph.clear()
    run = paragraph.add_run(text)
    apply_font_to_run(run)


def apply_font_to_run(run):
    run.font.name = "宋体"
    r_fonts = run._element.rPr.rFonts
    r_fonts.set(qn("w:ascii"), "宋体")
    r_fonts.set(qn("w:hAnsi"), "宋体")
    r_fonts.set(qn("w:eastAsia"), "宋体")


def set_cell(cell, text):
    cell.text = text
    for p in cell.paragraphs:
        for run in p.runs:
            apply_font_to_run(run)


doc = Document(DOC)

paragraphs = {
    229: u(
        "\\uff081\\uff09\\u767d\\u76d2\\u5206\\u652f\\u8bbe\\u8ba1\\uff1a\\u6392\\u73ed\\u4efb\\u52a1\\u66f4\\u65b0\\u903b\\u8f91\\u7684\\u5206\\u652f\\u96c6\\u4e2d\\u5728 SchedulingTaskController.update \\u65b9\\u6cd5\\u4e2d\\uff0c\\u5bf9\\u5e94\\u6e90\\u7801\\u4f4d\\u7f6e\\u4e3a service/shift-scheduling-calculate-service/src/main/java/com/dam/controller/SchedulingTaskController.java\\u3002\\u8be5\\u65b9\\u6cd5\\u9996\\u5148\\u6839\\u636e updateType \\u533a\\u5206\\u201c\\u4fee\\u6539\\u4efb\\u52a1\\u57fa\\u672c\\u4fe1\\u606f\\u201d\\u4e0e\\u201c\\u4fee\\u6539\\u5de5\\u4f5c\\u65e5\\u6570\\u636e\\u201d\\uff1b\\u5728 updateType=1 \\u65f6\\uff0c\\u518d\\u6839\\u636e\\u5f00\\u59cb\\u65e5\\u671f/\\u7ed3\\u675f\\u65e5\\u671f\\u662f\\u5426\\u53d8\\u5316\\u5f97\\u5230 flag1\\uff0c\\u6839\\u636e duration/intervalc \\u662f\\u5426\\u53d8\\u5316\\u5f97\\u5230 flag2\\uff1b\\u5728 updateType=2 \\u65f6\\uff0c\\u6839\\u636e datevolist \\u662f\\u5426\\u53d8\\u5316\\u5224\\u65ad\\u662f\\u5426\\u5220\\u9664\\u539f\\u6709\\u8ba1\\u7b97\\u7ed3\\u679c\\u3002\\u56e0\\u6b64\\u672c\\u5904\\u9009\\u7528\\u767d\\u76d2\\u5206\\u652f\\u8986\\u76d6\\u6cd5\\uff0c\\u800c\\u4e0d\\u662f\\u7b80\\u5355\\u6309\\u754c\\u9762\\u64cd\\u4f5c\\u6765\\u5217\\u7528\\u4f8b\\u3002"
    ),
    230: u("\\u88684-10a SchedulingTaskController.update \\u767d\\u76d2\\u5206\\u652f\\u8986\\u76d6\\u8bbe\\u8ba1\\u8868"),
    231: u(
        "\\u8bf4\\u660e\\uff1a\\u88684-10a \\u6309\\u72ec\\u7acb\\u5206\\u652f\\u8def\\u5f84\\u8bbe\\u8ba1\\u7528\\u4f8b\\u3002WB-01 \\u81f3 WB-05 \\u5206\\u522b\\u8986\\u76d6\\u65e5\\u671f\\u53d8\\u5316\\u3001\\u65f6\\u957f/\\u95f4\\u9694\\u53d8\\u5316\\u3001\\u4efb\\u52a1\\u57fa\\u672c\\u4fe1\\u606f\\u672a\\u5f71\\u54cd\\u8ba1\\u7b97\\u7ed3\\u679c\\u3001\\u5de5\\u4f5c\\u65e5\\u5217\\u8868\\u53d8\\u5316\\u548c\\u5de5\\u4f5c\\u65e5\\u5217\\u8868\\u672a\\u53d8\\u5316\\u4e94\\u7c7b\\u4e3b\\u8981\\u8def\\u5f84\\uff1bWB-06 \\u8986\\u76d6 updateType \\u975e 1 \\u4e14\\u975e 2 \\u7684\\u5176\\u4ed6\\u8f93\\u5165\\uff0c\\u7528\\u6765\\u9a8c\\u8bc1\\u8be5\\u65b9\\u6cd5\\u5728\\u975e\\u7ea6\\u5b9a\\u7c7b\\u578b\\u4e0b\\u4e0d\\u6267\\u884c\\u7ed3\\u679c\\u6e05\\u7406\\uff0c\\u4f46\\u4ecd\\u4f1a\\u8fdb\\u5165\\u6700\\u540e\\u7684 updateById \\u4fdd\\u5b58\\u8bed\\u53e5\\u3002"
    ),
}

for idx, text in paragraphs.items():
    set_text(doc.paragraphs[idx], text)

table = doc.tables[25]
rows = [
    [
        u("\\u8986\\u76d6\\u7f16\\u53f7"),
        u("\\u7c7b/\\u65b9\\u6cd5"),
        u("\\u5206\\u652f\\u6761\\u4ef6"),
        u("\\u8986\\u76d6\\u76ee\\u6807"),
        u("\\u6d4b\\u8bd5\\u8f93\\u5165/\\u524d\\u7f6e\\u6761\\u4ef6"),
        u("\\u9884\\u671f\\u7ed3\\u679c"),
        u("\\u5bf9\\u5e94\\u8bbe\\u8ba1\\u7528\\u4f8b"),
    ],
    [
        "WB-01",
        "SchedulingTaskController.update",
        "updateType=1; flag1=True; flag2=False",
        u("\\u5206\\u652f\\u8986\\u76d6 + \\u526f\\u4f5c\\u7528\\u8986\\u76d6"),
        u("\\u4fee\\u6539\\u5f00\\u59cb\\u65e5\\u671f\\u6216\\u7ed3\\u675f\\u65e5\\u671f"),
        u("datevolist \\u88ab\\u6e05\\u7a7a\\uff0c\\u8c03\\u7528 deleteAllResultOfTask \\u540e\\u8c03\\u7528 updateById"),
        "TC-UT-RULE-WB-01",
    ],
    [
        "WB-02",
        "SchedulingTaskController.update",
        "updateType=1; flag1=False; flag2=True",
        u("\\u5206\\u652f\\u8986\\u76d6 + \\u526f\\u4f5c\\u7528\\u8986\\u76d6"),
        u("\\u65e5\\u671f\\u672a\\u53d8\\uff0c\\u4f46 duration \\u6216 intervalc \\u53d8\\u5316"),
        u("\\u4e0d\\u6e05\\u7a7a datevolist\\uff0c\\u8c03\\u7528 deleteAllResultOfTask \\u540e\\u8c03\\u7528 updateById"),
        "TC-UT-RULE-WB-02",
    ],
    [
        "WB-03",
        "SchedulingTaskController.update",
        "updateType=1; flag1=False; flag2=False",
        u("\\u8bed\\u53e5\\u8986\\u76d6"),
        u("\\u65e5\\u671f\\u3001duration\\u3001intervalc \\u5747\\u672a\\u53d8\\u5316"),
        u("\\u4e0d\\u6e05\\u7a7a datevolist\\uff0c\\u4e0d\\u5220\\u9664\\u8ba1\\u7b97\\u7ed3\\u679c\\uff0c\\u4ec5\\u8c03\\u7528 updateById"),
        "TC-UT-RULE-WB-03",
    ],
    [
        "WB-04",
        "SchedulingTaskController.update",
        "updateType=2; datevolist changed",
        u("\\u5206\\u652f\\u8986\\u76d6 + \\u526f\\u4f5c\\u7528\\u8986\\u76d6"),
        u("\\u5de5\\u4f5c\\u65e5\\u5217\\u8868\\u53d1\\u751f\\u53d8\\u5316"),
        u("\\u8c03\\u7528 deleteAllResultOfTask \\u540e\\u8c03\\u7528 updateById"),
        "TC-UT-RULE-WB-04",
    ],
    [
        "WB-05",
        "SchedulingTaskController.update",
        "updateType=2; datevolist unchanged",
        u("\\u8bed\\u53e5\\u8986\\u76d6"),
        u("\\u5de5\\u4f5c\\u65e5\\u5217\\u8868\\u672a\\u53d8\\u5316"),
        u("\\u4e0d\\u5220\\u9664\\u8ba1\\u7b97\\u7ed3\\u679c\\uff0c\\u4ec5\\u8c03\\u7528 updateById"),
        "TC-UT-RULE-WB-05",
    ],
    [
        "WB-06",
        "SchedulingTaskController.update",
        "updateType not in {1,2}",
        u("\\u5f02\\u5e38\\u8f93\\u5165\\u8def\\u5f84\\u8986\\u76d6"),
        u("\\u4f20\\u5165 updateType=3 \\u7684\\u8bf7\\u6c42"),
        u("\\u4e0d\\u8fdb\\u5165\\u4efb\\u52a1\\u4fe1\\u606f\\u6216\\u5de5\\u4f5c\\u65e5\\u5206\\u652f\\uff0c\\u4ec5\\u6267\\u884c updateById\\uff1b\\u8be5\\u8def\\u5f84\\u63d0\\u793a\\u540e\\u7eed\\u5e94\\u8865\\u5145 updateType \\u5408\\u6cd5\\u6027\\u6821\\u9a8c"),
        "TC-UT-RULE-WB-06",
    ],
]

for r_idx, row in enumerate(rows):
    for c_idx, value in enumerate(row):
        set_cell(table.rows[r_idx].cells[c_idx], value)

doc.save(OUT)
print(OUT)
