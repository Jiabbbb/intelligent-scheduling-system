# -*- coding: utf-8 -*-
from pathlib import Path
from docx import Document
p=Path(r'd:\MyProject\Soft_test\intelligent-scheduling-system') / '智能排班系统测试报告专一版_CI集成测试修正版_JMeter最终分析版.docx'
d=Document(str(p))
for idx,t in enumerate(d.tables,1):
    text='\n'.join('|'.join(c.text for c in r.cells) for r in t.rows[:2])
    if '表6-18c' in '\n'.join(p.text for p in d.paragraphs) and any('线程数' in c.text and '错误率' in '|'.join(cell.text for cell in t.rows[0].cells) for c in t.rows[0].cells):
        if any('2000' in cell.text for row in t.rows for cell in row.cells):
            print('critical table index', idx)
            for row in t.rows:
                print('|'.join(cell.text for cell in row.cells))
            break
