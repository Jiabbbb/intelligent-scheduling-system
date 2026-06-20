# JMeter 性能测试最终材料

本目录只保留智能排班系统性能测试的最终脚本、最终结果和报告图表。历史试跑目录、smoke 结果、旧 JTL/HTML Dashboard 已清理；`runtime-logs` 只保存当前后端进程仍在占用的运行日志，不作为最终报告证据。

## 目录结构

| 路径 | 说明 |
| --- | --- |
| `scripts/*.jmx` | 5 类接口在 1、20、50 线程下的完整压测脚本，共 15 个 |
| `scripts-duration/*.jmx` | 5 类接口 50 线程持续压力测试脚本 |
| `charts/*.png` | 报告第 6 章使用的 JMeter 趋势图 |
| `test-data.csv` | 登录、用户查询、排班任务、日期和算法参数测试数据 |
| `redis-cli-wrapper.cmd` | 登录压测前写入验证码到 Redis 的辅助脚本 |
| `run-jmeter-performance.ps1` | JMeter 唯一执行脚本，覆盖五接口线程阶梯、单个 JMX 执行和持续压力测试 |
| `validate-jmeter-results.ps1` | 结果有效性检查脚本 |

## 最终结果文件

| 文件 | 用途 |
| --- | --- |
| `results-full-20260617.csv` | 1、20、50 线程完整性能测试结果 |
| `results-threshold-final-20260617.csv` | 1 至 100 线程阶梯压测结果 |
| `results-threshold-final-20260617-resource.csv` | 阶梯压测同步资源采样结果 |
| `results-overload-all5-extended-20260618.csv` | 五类接口旧过载上探结果，作为历史对比数据保留 |
| `jvm-memory-comparison-20260608-real-after.csv` | 50 线程持续压力测试结果 |

## 常用执行命令

五接口线程阶梯测试。基础并发、阶梯上探和过载测试使用同一执行过程，只通过线程数逐级增加负载。

```powershell
.\Dev\performance\jmeter\run-jmeter-performance.ps1 `
  -ResultName results-performance-new `
  -ThreadLevels 1,5,10,20,35,50,80,100,600,1200,1600,2000,3000 `
  -CollectResources `
  -SkipHtml
```

持续压力测试：

```powershell
.\Dev\performance\jmeter\run-jmeter-performance.ps1 `
  -Duration `
  -ResultName duration-new `
  -DurationSeconds 300 `
  -RampUpSeconds 30 `
  -SkipHtml
```

单个 JMX 调试示例：

```powershell
.\Dev\performance\jmeter\run-jmeter-performance.ps1 `
  -Jmx Dev\performance\jmeter\scripts\05-scheduling-calculate-1threads.jmx `
  -ResultName results-manual `
  -ThreadsOverride 2000 `
  -Loops 1 `
  -SkipHtml
```

## 最终结论口径

五类接口默认按 1、5、10、20、35、50、80、100、600、1200、1600、2000、3000 线程逐级上探。1 至 50 线程用于观察基础性能，80 至 100 线程用于观察吞吐变化，600 线程以上用于寻找响应时间、错误率和资源占用的临界区间。
