# JProfiler 资源使用分析测试说明

本目录保存智能排班系统的 JProfiler 资源分析测试材料。2026-06-02 已在本机完成一次完整测试：将 JProfiler Agent 注入 `sss-aggregation` 后端进程，在 JMeter 50 并发核心业务负载运行期间记录 CPU，并导出 JProfiler `.jps` 快照与 `.hprof` 堆转储。

## 目录内容

| 文件或目录 | 作用 |
| --- | --- |
| `run-jprofiler-complete-analysis.ps1` | 执行完整 JProfiler 资源分析：Agent 注入、CPU 记录、5 组 JMeter 核心负载、快照保存、堆转储 |
| `run-jprofiler-real-analysis.ps1` | 登录接口单点资源分析脚本，作为轻量验证脚本保留 |
| `run-jprofiler-workload.ps1` | 手工 attach JProfiler 后触发业务接口访问的辅助脚本 |
| `reports/20260602-complete/` | 2026-06-02 完整 JProfiler 资源分析测试结果 |
| `reports/20260602-real/` | 登录接口单点资源分析结果 |
| `archive-unverified/` | 旧历史材料归档，不作为本次正式测试证据 |

## 本次测试环境

| 项目 | 配置 |
| --- | --- |
| JProfiler | `.tools/JProfiler16` |
| 被分析进程 | `sss-aggregation-0.0.1-SNAPSHOT.jar` |
| Java 进程 PID | `35956` |
| 后端端口 | `6010` |
| Redis | Docker 容器 `sss-performance-redis`，本地端口 `6380`，密码 `12345678` |
| 负载工具 | Apache JMeter 5.6.3 |
| 执行日期 | 2026-06-02 |

## 本次测试结果文件

| 证据文件 | 说明 |
| --- | --- |
| `reports/20260602-complete/jprofiler-complete-core-workload-cpu-20260602.jps` | JProfiler CPU 采样快照，采样期间执行 5 组核心业务 JMeter 50 并发负载 |
| `reports/20260602-complete/jprofiler-complete-core-workload-heap-20260602.hprof` | JProfiler `jpdump` 导出的后端堆转储 |
| `reports/20260602-complete/jmeter-workload-complete.csv` | JProfiler 采样期间的 JMeter 业务负载汇总结果 |
| `reports/20260602-complete/jmeter-workload-complete/` | JProfiler 采样期间 JMeter 生成的 `.jtl` 与 `.log` 明细 |
| `reports/20260602-complete/jpcontroller-start-cpu.txt` | 启动 CPU Recording 的 JProfiler 控制命令 |
| `reports/20260602-complete/jpcontroller-stop-save-cpu.txt` | 停止 CPU Recording 并保存快照的 JProfiler 控制命令 |

JProfiler 输出文件大小如下：

| 文件 | 大小 |
| --- | ---: |
| `jprofiler-complete-core-workload-cpu-20260602.jps` | 1,460,944 bytes |
| `jprofiler-complete-core-workload-heap-20260602.hprof` | 619,829,334 bytes |

采样期间的 JMeter 负载结果如下：

| 脚本 | 并发线程 | 样本数 | 错误数 | 错误率 | 平均响应时间(ms) | P95(ms) | 吞吐量(/s) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `01-login-50threads.jmx` | 50 | 5000 | 0 | 0 | 124.07 | 62 | 18.68 |
| `02-query-user-50threads.jmx` | 50 | 5000 | 73 | 0.0146 | 56.93 | 124 | 528.65 |
| `03-scheduling-task-50threads.jmx` | 50 | 10000 | 78 | 0.0078 | 76.03 | 172 | 520.45 |
| `04-scheduling-result-50threads.jmx` | 50 | 15000 | 74 | 0.0049 | 41.24 | 93 | 1046.17 |
| `05-scheduling-calculate-50threads.jmx` | 50 | 5000 | 24 | 0.0048 | 42.87 | 99 | 483.93 |

## 本次测试命令

本次后端启动时固定了 JProfiler 控制连接地址，避免控制命令连接到错误网卡地址：

```powershell
java -Djava.rmi.server.hostname=127.0.0.1 `
  -jar Dev\backend\smart-scheduling-system-server\service\sss-aggregation\target\sss-aggregation-0.0.1-SNAPSHOT.jar `
  --spring.profiles.active=dev `
  --spring.redis.port=6380 `
  --spring.redis.password=12345678
```

完整 JProfiler 资源分析脚本：

```powershell
.\Dev\performance\jprofiler\run-jprofiler-complete-analysis.ps1 `
  -TargetPid 35956 `
  -ResultName 20260602-complete `
  -GatewayPort 6010 `
  -RedisPort 6380 `
  -RedisPass 12345678
```

本次实际执行过程中，CPU 记录和快照保存使用的控制命令如下：

```text
startCPURecording true
stopCPURecording
saveSnapshot "...\jprofiler-complete-core-workload-cpu-20260602.jps"
```

堆转储命令如下：

```powershell
.\.tools\JProfiler16\bin\jpdump.exe `
  -p 35956 `
  -a `
  -f .\Dev\performance\jprofiler\reports\20260602-complete\jprofiler-complete-core-workload-heap-20260602.hprof
```

## 截图建议

最终报告建议截取以下内容：

1. 打开 `reports/20260602-complete/jprofiler-complete-core-workload-cpu-20260602.jps`，截取 CPU Hot Spots 或 Call Tree。
2. 打开同一个 `.jps`，截取 Telemetry 中的 CPU、Heap、Threads、GC 曲线。
3. 打开 `reports/20260602-complete/jprofiler-complete-core-workload-heap-20260602.hprof`，截取 Heap Walker 或最大对象/类统计。
4. 打开 `reports/20260602-complete/jmeter-workload-complete.csv`，截取 5 组 JMeter 负载结果，证明资源分析期间存在并发业务压力。
