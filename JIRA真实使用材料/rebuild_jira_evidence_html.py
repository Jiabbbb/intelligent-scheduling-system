# -*- coding: utf-8 -*-
from pathlib import Path
import csv
import html


OUT_DIR = Path("jira_complete_workflow_20260608")


def read_csv(name):
    with (OUT_DIR / name).open(encoding="utf-8-sig", newline="") as f:
        return list(csv.DictReader(f))


created = read_csv("jira_created_complete_workflow.csv")
issues = read_csv("jira_issues_after_complete_workflow.csv")
transitions = read_csv("jira_status_transitions.csv")
links = read_csv("jira_issue_links.csv")
versions = read_csv("jira_versions.csv")
worklogs = read_csv("jira_worklogs.csv")

issue_map = {row["Key"]: row for row in issues}
released_versions = [v for v in versions if v.get("Released") == "True"]

def esc(value):
    return html.escape(value or "")

parts = [
    "<!doctype html>",
    "<html><head><meta charset='utf-8'><title>JIRA完整流程证据</title>",
    "<style>",
    "body{font-family:'Microsoft YaHei','Segoe UI',Arial,sans-serif;margin:0;background:#f5f7fb;color:#1f2937}",
    "header{background:#0747a6;color:white;padding:24px 36px}",
    "section{margin:24px 36px;background:white;border:1px solid #d8dee9;border-radius:8px;padding:20px}",
    "h1{margin:0;font-size:28px} h2{margin:0 0 12px 0;color:#0747a6}",
    "table{border-collapse:collapse;width:100%;font-size:13px} th,td{border:1px solid #d8dee9;padding:8px;text-align:left;vertical-align:top} th{background:#deebff}",
    ".kpi{display:grid;grid-template-columns:repeat(4,1fr);gap:16px}.card{background:#eef4ff;border:1px solid #c8d9f4;border-radius:8px;padding:16px}.num{font-size:28px;color:#0747a6;font-weight:600}",
    "</style></head><body>",
    "<header><h1>JIRA完整流程证据</h1><div>Project: ISS | Site: https://jiabbb.atlassian.net | Generated: 2026-06-08</div></header>",
    "<section><div class='kpi'>",
    f"<div class='card'>新增事务<div class='num'>{len(created)}</div></div>",
    f"<div class='card'>依赖关系<div class='num'>{len(links)}</div></div>",
    f"<div class='card'>工作记录<div class='num'>{len(worklogs)}</div></div>",
    f"<div class='card'>已发布版本<div class='num'>{len(released_versions)}</div></div>",
    "</div></section>",
    "<section><h2>新增事务</h2><table><tr><th>编号</th><th>类型</th><th>状态</th><th>责任人</th><th>摘要</th><th>URL</th></tr>",
]

for row in created:
    cur = issue_map.get(row["Key"], {})
    parts.append(
        "<tr>"
        f"<td>{esc(row['Key'])}</td><td>{esc(cur.get('Type'))}</td><td>{esc(cur.get('Status'))}</td>"
        f"<td>{esc(cur.get('Assignee'))}</td><td>{esc(cur.get('Summary'))}</td><td>{esc(row.get('Url'))}</td>"
        "</tr>"
    )

parts.append("</table></section><section><h2>状态流转</h2><table><tr><th>编号</th><th>第一次流转</th><th>第二次流转</th><th>最终状态</th><th>说明</th></tr>")
for row in transitions:
    summary = issue_map.get(row["Key"], {}).get("Summary", row.get("Summary", ""))
    parts.append(
        f"<tr><td>{esc(row['Key'])}</td><td>{esc(row.get('FirstTransition'))}</td><td>{esc(row.get('SecondTransition'))}</td>"
        f"<td>{esc(row.get('FinalStatus'))}</td><td>{esc(summary)}</td></tr>"
    )

parts.append("</table></section><section><h2>工作记录</h2><table><tr><th>事务</th><th>作者</th><th>耗时</th><th>开始时间</th></tr>")
for row in worklogs:
    parts.append(f"<tr><td>{esc(row['IssueKey'])}</td><td>{esc(row['Author'])}</td><td>{esc(row['TimeSpent'])}</td><td>{esc(row['Started'])}</td></tr>")

parts.append("</table></section><section><h2>版本发布</h2><table><tr><th>版本</th><th>是否发布</th><th>发布日期</th><th>说明</th></tr>")
for row in versions:
    if row["Name"].startswith("ISS-Test-"):
        parts.append(f"<tr><td>{esc(row['Name'])}</td><td>{esc(row['Released'])}</td><td>{esc(row['ReleaseDate'])}</td><td>{esc(row['Description'])}</td></tr>")

parts.append("</table></section><section><h2>依赖关系</h2><table><tr><th>From</th><th>To</th><th>类型</th><th>是否创建</th></tr>")
for row in links:
    parts.append(f"<tr><td>{esc(row['From'])}</td><td>{esc(row['To'])}</td><td>{esc(row['Type'])}</td><td>{esc(row['Created'])}</td></tr>")

parts.append("</table></section><section><h2>全部相关事务</h2><table><tr><th>编号</th><th>类型</th><th>状态</th><th>责任人</th><th>版本</th><th>父项</th><th>依赖</th><th>摘要</th></tr>")
for row in issues:
    parts.append(
        f"<tr><td>{esc(row['Key'])}</td><td>{esc(row['Type'])}</td><td>{esc(row['Status'])}</td>"
        f"<td>{esc(row['Assignee'])}</td><td>{esc(row['FixVersions'])}</td><td>{esc(row['Parent'])}</td>"
        f"<td>{esc(row['Links'])}</td><td>{esc(row['Summary'])}</td></tr>"
    )

parts.append("</table></section></body></html>")
(OUT_DIR / "jira_complete_workflow_evidence.html").write_text("\n".join(parts), encoding="utf-8")
print(OUT_DIR / "jira_complete_workflow_evidence.html")
