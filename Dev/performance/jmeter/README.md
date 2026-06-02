# JMeter 性能测试复现说明

本目录保存智能排班系统的 JMeter 性能测试材料，包含测试计划、测试数据、运行脚本和本次真实执行结果。

## 目录内容

| 文件或目录 | 作用 |
| --- | --- |
| `scripts/*.jmx` | JMeter 测试计划文件，共 15 个，覆盖 5 类接口和 1/20/50 三档并发 |
| `test-data.csv` | 登录账号、排班任务 ID、日期 ID、日期范围和验证码等测试数据 |
| `redis-cli-wrapper.cmd` | 将验证码写入 Docker Redis，供登录接口压测使用 |
| `run-one-jmeter-script.ps1` | 运行单个 `.jmx`，并把指标追加到结果 CSV |
| `run-all-interface-scripts.ps1` | 批量运行 `scripts` 目录下的 `.jmx` |
| `results-20260602-real.csv` | 2026-06-02 在本机真实执行的 15 组性能测试汇总结果 |
| `results-20260602-real/` | 2026-06-02 每组测试生成的 `.jtl`、`.log` 和 HTML Dashboard |

## 测试环境

| 项目 | 配置 |
| --- | --- |
| JMeter | `.tools/apache-jmeter-5.6.3` |
| 后端服务 | `sss-aggregation`，本地端口 `6010` |
| Redis | Docker 容器 `sss-performance-redis`，本地端口 `6380`，密码 `12345678` |
| 数据库 | 本地 MySQL，数据库 `smart_scheduling_system` |
| 执行日期 | 2026-06-02 |

## 测试点

| 测试点 | 说明 |
| --- | --- |
| `login` | 登录接口性能测试 |
| `query-user` | 用户分页查询接口性能测试 |
| `scheduling-task` | 排班任务查询接口性能测试 |
| `scheduling-result` | 排班结果查询接口性能测试 |
| `scheduling-calculate` | 排班计算接口性能测试 |

每个测试点分别设置 1、20、50 线程三档并发。线程循环次数为 100 次，因此 1/20/50 线程分别形成约 100、2000、5000 个目标请求。部分排班查询脚本包含多个目标请求，因此样本数会高于线程数乘循环次数。

## 本次真实执行命令

```powershell
$csv = Join-Path (Get-Location) 'Dev\performance\jmeter\results-20260602-real.csv'
$root = Join-Path (Get-Location) 'Dev\performance\jmeter\results-20260602-real'

Get-ChildItem Dev\performance\jmeter\scripts -Filter '*.jmx' |
  Sort-Object Name |
  ForEach-Object {
    .\Dev\performance\jmeter\run-one-jmeter-script.ps1 `
      -Jmx $_.FullName `
      -GatewayPort 6010 `
      -RedisPort 6380 `
      -RedisPass 12345678 `
      -ResultRoot $root `
      -ResultsCsv $csv `
      -SkipHtml
  }
```

## 本次结果摘要

| 测试点 | 并发线程 | 目标样本数 | 错误数 | 错误率 | 平均响应时间(ms) | P95(ms) | 吞吐量(次/秒) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| login | 1 | 100 | 0 | 0 | 115.48 | 143 | 3.08 |
| login | 20 | 2000 | 0 | 0 | 51.94 | 222 | 16.66 |
| login | 50 | 5000 | 0 | 0 | 21.63 | 54 | 17.06 |
| query-user | 1 | 100 | 99 | 0.99 | 24.11 | 24 | 39.06 |
| query-user | 20 | 2000 | 80 | 0.04 | 27.58 | 54 | 607.16 |
| query-user | 50 | 5000 | 83 | 0.0166 | 47.68 | 117 | 657.38 |
| scheduling-task | 1 | 200 | 99 | 0.495 | 9.59 | 16 | 94.92 |
| scheduling-task | 20 | 4000 | 88 | 0.022 | 25.61 | 51 | 675.11 |
| scheduling-task | 50 | 10000 | 82 | 0.0082 | 52.87 | 115 | 759.42 |
| scheduling-result | 1 | 300 | 99 | 0.33 | 6.81 | 13 | 133.45 |
| scheduling-result | 20 | 6000 | 86 | 0.0143 | 21.61 | 43 | 813.78 |
| scheduling-result | 50 | 15000 | 83 | 0.0055 | 61.55 | 128 | 721.02 |
| scheduling-calculate | 1 | 100 | 49 | 0.49 | 7.70 | 15 | 58.24 |
| scheduling-calculate | 20 | 2000 | 33 | 0.0165 | 25.87 | 51 | 364.10 |
| scheduling-calculate | 50 | 5000 | 38 | 0.0076 | 53.42 | 112 | 388.56 |

## 截图建议

最终报告建议截图以下内容：

1. 打开 `scripts/01-login-50threads.jmx`，截取线程组、CSV Data Set、Redis 写验证码和登录 HTTP 请求配置。
2. 打开 `results-20260602-real.csv`，截取 15 组性能结果汇总。
3. 打开 `results-20260602-real/*01-login-50threads/01-login-50threads-html/index.html`，截取 JMeter HTML Dashboard 的总体统计和响应时间曲线。
4. 对错误率不为 0 的业务接口，可打开对应 `.jtl` 或 `.log`，截取失败响应作为性能测试发现依据。
