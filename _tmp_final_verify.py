# -*- coding: utf-8 -*-
from pathlib import Path
from docx import Document
p=Path(r'd:\MyProject\Soft_test\intelligent-scheduling-system') / '智能排班系统测试报告专一版_CI集成测试修正版_JMeter最终分析版.docx'
d=Document(str(p))
for i in list(range(123,132))+list(range(760,827)):
    print(f'{i}: {d.paragraphs[i].text}')
print('--- table cell scans ---')
for needle in ['0.99','0.495','49|0.49','99|0.33','表6-18c 排班计算','表6-18b JMeter持续']:
    found=[]
    for ti,t in enumerate(d.tables,1):
        for ri,row in enumerate(t.rows):
            line='|'.join(c.text for c in row.cells)
            if needle in line:
                found.append((ti,ri,line))
    print(needle, found[:3])
