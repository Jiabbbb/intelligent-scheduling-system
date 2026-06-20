# -*- coding: utf-8 -*-
from __future__ import annotations

import base64
import csv
import json
import os
import re
from pathlib import Path
from typing import Any

import requests


ROOT = Path(__file__).resolve().parent
SECRET_FILE = Path(r"D:\MyProject\Soft_test\jira-local-secret.ps1")
OUT_DIR = ROOT / "jira_complete_workflow_20260608"

CHINESE_ISSUES = {
    "ISS-15": {
        "summary": "JIRA完整测试管理闭环：智能排班系统质量保障",
        "description": "用于补齐课程要求中的JIRA完整项目管理流程，覆盖账号注册记录、看板项目、团队责任、事务创建、工作记录、状态流转、报告分析、依赖关系和发布版本。",
    },
    "ISS-16": {
        "summary": "作为测试负责人，需要在JIRA中跟踪完整软件测试流程",
        "description": "创建故事用于承载测试任务、缺陷、依赖关系、工作记录和版本发布证据，并关联本轮软件质量保证与测试技术报告。",
    },
    "ISS-17": {
        "summary": "记录JIRA账号注册与看板项目创建过程",
        "description": "记录JIRA Cloud账号注册、登录、ISS项目访问、看板模式使用和报告证据归档过程。",
    },
    "ISS-18": {
        "summary": "补充JIRA团队责任分配与经办人设置",
        "description": "将当前测试负责人加入项目责任范围，并把核心测试任务、缺陷和版本发布任务指派给责任人；后续如有团队成员账号，可继续邀请并分配到对应角色。",
    },
    "ISS-19": {
        "summary": "查看JIRA看板与报告分析结果",
        "description": "查看ISS项目看板、事项列表、状态统计、缺陷分布和版本发布记录，用于报告中的JIRA看板与报告分析证据。",
    },
    "ISS-20": {
        "summary": "Bug：门店管理员可直接访问菜单管理页面",
        "description": "Selenium用例AUTO-RBAC-17发现，使用门店管理员账号two/123456可直接访问菜单管理页面。预期应被前端路由守卫或后端权限校验拦截，实际页面可见菜单管理内容。",
    },
    "ISS-21": {
        "summary": "Bug：月午餐人数统计接口未返回totalLunchNumList",
        "description": "JUnit单元测试发现月午餐人数统计接口返回结构缺少totalLunchNumList，影响统计页面或接口调用方读取午餐人数趋势数据。",
    },
    "ISS-22": {
        "summary": "导出JIRA证据并写入测试报告",
        "description": "导出JIRA事务、工作日志、版本、依赖关系和状态流转数据，并更新测试报告第7章。",
    },
}


def load_secret(path: Path) -> dict[str, str]:
    if not path.exists():
        raise FileNotFoundError(path)
    text = path.read_text(encoding="utf-8-sig")
    values: dict[str, str] = {}
    for key in ("JIRA_SITE_URL", "JIRA_EMAIL", "JIRA_API_TOKEN", "JIRA_PROJECT_KEY"):
        match = re.search(rf"\$env:{key}\s*=\s*['\"](.+?)['\"]", text)
        if match:
            values[key] = match.group(1)
    missing = [k for k in ("JIRA_SITE_URL", "JIRA_EMAIL", "JIRA_API_TOKEN", "JIRA_PROJECT_KEY") if not values.get(k)]
    if missing:
        raise RuntimeError(f"Missing secret values: {', '.join(missing)}")
    return values


def adf(text: str) -> dict[str, Any]:
    paragraphs = []
    for line in text.splitlines():
        line = line.strip()
        if line:
            paragraphs.append({"type": "paragraph", "content": [{"type": "text", "text": line}]})
    if not paragraphs:
        paragraphs.append({"type": "paragraph", "content": [{"type": "text", "text": "N/A"}]})
    return {"type": "doc", "version": 1, "content": paragraphs}


def session(secret: dict[str, str]) -> tuple[requests.Session, str, str]:
    site = secret["JIRA_SITE_URL"].rstrip("/")
    token = base64.b64encode(f"{secret['JIRA_EMAIL']}:{secret['JIRA_API_TOKEN']}".encode("ascii")).decode("ascii")
    s = requests.Session()
    s.headers.update({"Authorization": f"Basic {token}", "Accept": "application/json", "Content-Type": "application/json; charset=utf-8"})
    return s, site, secret["JIRA_PROJECT_KEY"]


def jira_request(s: requests.Session, method: str, url: str, **kwargs: Any) -> Any:
    resp = s.request(method, url, **kwargs)
    if resp.status_code >= 400:
        raise RuntimeError(f"{method} {url} failed: {resp.status_code} {resp.text[:1000]}")
    if resp.text:
        return resp.json()
    return None


def export_latest(s: requests.Session, site: str, project: str) -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    jql = f"project = {project} ORDER BY key ASC"
    fields = "summary,status,issuetype,priority,labels,assignee,created,updated,duedate,fixVersions,issuelinks,parent"
    data = jira_request(
        s,
        "GET",
        f"{site}/rest/api/3/search/jql",
        params={"jql": jql, "fields": fields, "maxResults": 200},
    )
    rows = []
    for issue in data.get("issues", []):
        f = issue["fields"]
        links = []
        for link in f.get("issuelinks") or []:
            if link.get("outwardIssue"):
                links.append(f"{link['type']['name']}->{link['outwardIssue']['key']}")
            elif link.get("inwardIssue"):
                links.append(f"{link['type']['name']}<-{link['inwardIssue']['key']}")
        rows.append({
            "Key": issue["key"],
            "Type": f["issuetype"]["name"],
            "Status": f["status"]["name"],
            "Priority": (f.get("priority") or {}).get("name", ""),
            "Summary": f.get("summary", ""),
            "Labels": ",".join(f.get("labels") or []),
            "Assignee": (f.get("assignee") or {}).get("displayName", ""),
            "Parent": (f.get("parent") or {}).get("key", ""),
            "FixVersions": ",".join(v["name"] for v in (f.get("fixVersions") or [])),
            "Links": ";".join(links),
            "Created": f.get("created", ""),
            "Updated": f.get("updated", ""),
        })
    with (OUT_DIR / "jira_issues_after_complete_workflow.csv").open("w", encoding="utf-8-sig", newline="") as fp:
        writer = csv.DictWriter(fp, fieldnames=list(rows[0].keys()))
        writer.writeheader()
        writer.writerows(rows)

    created_rows = []
    for key in CHINESE_ISSUES:
        row = next((r for r in rows if r["Key"] == key), None)
        if row:
            created_rows.append({
                "Key": key,
                "Url": f"{site}/browse/{key}",
                "Summary": row["Summary"],
                "Type": row["Type"],
            })
    with (OUT_DIR / "jira_created_complete_workflow.csv").open("w", encoding="utf-8-sig", newline="") as fp:
        writer = csv.DictWriter(fp, fieldnames=["Key", "Url", "Summary", "Type"])
        writer.writeheader()
        writer.writerows(created_rows)


def main() -> None:
    secret = load_secret(SECRET_FILE)
    s, site, project = session(secret)
    for key, payload in CHINESE_ISSUES.items():
        jira_request(
            s,
            "PUT",
            f"{site}/rest/api/3/issue/{key}",
            data=json.dumps({
                "fields": {
                    "summary": payload["summary"],
                    "description": adf(payload["description"]),
                }
            }, ensure_ascii=False).encode("utf-8"),
        )
    export_latest(s, site, project)
    print("updated_chinese_issues", ",".join(CHINESE_ISSUES))


if __name__ == "__main__":
    main()
