# 安全测试说明

本目录用于保存智能排班系统的安全测试脚本。安全测试分为两部分：

| 层次 | 工具/脚本 | 作用 |
| --- | --- | --- |
| 通用动态扫描 | OWASP ZAP Baseline | 检查响应头、Cookie、跨域配置和信息暴露风险 |
| 依赖与代码扫描 | Trivy | 检查依赖漏洞、疑似密钥和配置风险 |
| 业务安全补充 | `run-security-tests.ps1` | 验证认证绕过、RBAC 越权和敏感业务接口 |

完整执行：

```powershell
powershell -ExecutionPolicy Bypass `
  -File ".\Dev\security\run-improved-security-suite.ps1"
```

只执行标准安全工具扫描：

```powershell
powershell -ExecutionPolicy Bypass `
  -File ".\Dev\security\run-standard-security-tools.ps1"
```

只执行业务安全用例：

```powershell
powershell -ExecutionPolicy Bypass `
  -File ".\Dev\security\run-security-tests.ps1"
```

脚本默认会自动把项目根目录识别为本仓库根目录；如需在其他目录运行，可显式传入 `-ProjectRoot`。默认不启用 ZAP 主动攻击扫描，避免修改课程项目业务数据。
