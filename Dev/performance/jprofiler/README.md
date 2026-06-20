# JProfiler 资源分析最终材料

本目录只保留资源分析需要的最终脚本和轻量证据。历史手工触发脚本、JMeter 明细目录、巨大堆转储和 Heap Walker 分析目录已清理。

## 目录结构

| 路径 | 说明 |
| --- | --- |
| `run-jprofiler-complete-analysis.ps1` | JProfiler Agent 注入、CPU Recording、JMeter 负载触发和多进程快照保存脚本 |
| `reports/20260602-complete/jprofiler-complete-core-workload-*-cpu-20260602.jps` | gateway、system、enterprise、scheduling、aggregation 等后端 Java 进程的 CPU 采样快照，可在 JProfiler 中查看 Hot Spots、Call Tree 和 Telemetry |
| `reports/20260602-complete/jmeter-workload-complete.csv` | JProfiler 采样期间的 JMeter 业务负载汇总，默认覆盖 1、50、100、500、1000、1500、2000 线程 |
| `reports/20260602-complete/jpcontroller-start-cpu.txt` | CPU Recording 启动命令记录 |
| `reports/20260602-complete/jpcontroller-stop-save-cpu.txt` | CPU Recording 停止与快照保存命令记录 |

## 执行前提

| 项目 | 配置 |
| --- | --- |
| JProfiler | `.tools/JProfiler16` |
| 后端进程 | 智能排班系统后端 Java 进程 |
| 负载工具 | Apache JMeter 5.6.3 |
| 观察指标 | CPU、堆内存、线程状态、GC 活动、业务负载响应情况 |

## 执行命令

```powershell
.\Dev\performance\jprofiler\run-jprofiler-complete-analysis.ps1 `
  -ResultName 20260602-complete `
  -GatewayPort 6001 `
  -RedisPort 6379 `
  -ThreadLevels 1,20,50,100,600,1200,1600,2000
```

默认不传 `-TargetPid` 时，脚本会自动识别 `sss-gateway`、`sss-system-server`、`sss-enterprise`、`shift-scheduling-calculate-service` 和 `sss-aggregation` 进程，并在同一轮 JMeter 负载下分别保存 CPU 快照。只需要分析单个进程时，可以额外传入 `-TargetPid <PID>`。

## 最终结论口径

JProfiler 资源分析与 JMeter 压测结果配合使用。JMeter 用于确认接口在不同负载下的响应时间、吞吐量和错误率变化；JProfiler 用于解释这些变化背后的 CPU、对象创建、线程排队和 GC 现象。报告中保留 JProfiler 观察截图和 CPU 快照作为资源分析证据，不再保留体积较大的 `.hprof` 堆转储文件。
