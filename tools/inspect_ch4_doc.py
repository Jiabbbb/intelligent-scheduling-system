from docx import Document
from pathlib import Path

ROOT = Path(r"D:\MyProject\Soft_test\intelligent-scheduling-system")
DOC = ROOT / "智能排班系统测试报告_最终修正版.docx"

TARGETS = [
    "4.1.2 测试用例设计方法比较",
    "4.2.1 TEST-UT-AUTH/USER 测试用例设计",
    "4.3.1 TEST-UT-ROLE/LOG 测试用例设计",
    "4.4.1 TEST-UT-ENT/STORE/POS/FESTIVAL/AREA 测试用例设计",
    "4.5.1 TEST-UT-RULE/SCHED/ALG/STAT 测试用例设计",
    "4.6.1 TEST-UT-MSG/USERMSG/FEIGN 测试用例设计",
    "4.7.1 TEST-UT-SUPPORT 基础支撑能力测试用例设计",
]


def main():
    doc = Document(DOC)
    print(f"DOC={DOC}")
    found = 0
    for i, p in enumerate(doc.paragraphs):
        text = p.text.strip()
        if text in TARGETS:
            found += 1
            print(f"=== {i} | {text}")
            for j in range(i, min(i + 8, len(doc.paragraphs))):
                pj = doc.paragraphs[j]
                style = pj.style.name if pj.style else ""
                print(f"{j}\t{style}\t{pj.text[:200]}")
    print(f"FOUND={found}")


if __name__ == "__main__":
    main()
