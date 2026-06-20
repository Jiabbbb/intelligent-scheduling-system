# Report Table Templates

Use these templates when the report needs concrete tables instead of summary prose.

## 1. Equivalence Class Table

| 功能/输入项 | 规则 | 有效等价类编号 | 有效等价类描述 | 无效等价类编号 | 无效等价类描述 | 代表值 | 对应用例 |
| --- | --- | --- | --- | --- | --- | --- | --- |

## 2. Decision Table

| 条件/动作 | 规则1 | 规则2 | 规则3 | 规则4 | 规则5 | 规则6 |
| --- | --- | --- | --- | --- | --- | --- |
| 条件1 | Y/N |  |  |  |  |  |
| 条件2 | Y/N |  |  |  |  |  |
| 条件3 | Y/N |  |  |  |  |  |
| 动作1 | X |  |  |  |  |  |
| 动作2 | X |  |  |  |  |  |
| 对应用例 | TC-xx |  |  |  |  |  |

Write one short paragraph below the table explaining:

- which combinations are impossible
- which combinations were merged
- how the rules map to the real business logic

## 3. White-Box Branch / Condition Table

| 编号 | 类/方法 | 分支或条件描述 | 覆盖目标 | 触发输入/前置条件 | 预期结果 | 对应用例 |
| --- | --- | --- | --- | --- | --- | --- |

## 4. Basis Path Table

| 路径编号 | 涉及节点/关键分支 | 路径说明 | 测试输入 | 预期结果 | 对应用例 |
| --- | --- | --- | --- | --- | --- |

## 5. Integration Call-Chain Table

| 集成场景 | 调用方 | 被调方 | 调用方式 | 接口/操作 | 真实/Mock边界 | 校验点 | 证据 |
| --- | --- | --- | --- | --- | --- | --- | --- |

## 6. Test Suite Table

| 测试套件 | 测试层级 | 包含内容 | 覆盖目标 | 依赖环境 | 执行命令/入口 | 输出结果 |
| --- | --- | --- | --- | --- | --- | --- |

## 6A. System Automation Checkpoint Table

| 业务流程 | 检查点编号 | 检查点类型 | 检查内容 | 触发步骤 | 预期结果 | 证据 |
| --- | --- | --- | --- | --- | --- | --- |

Recommended checkpoint type values:

- 页面入口
- URL跳转
- 登录态
- 元素存在
- 元素可见/可用
- 文本内容
- 表格/列表渲染
- 表单输入回显
- 下拉选择状态
- 按钮操作结果
- 弹窗/对话框
- 提示消息
- 权限/菜单显示
- 页面切换
- 截图留证
- 业务结果断言

## 7. Performance Threshold Table

| 测试点 | 并发/负载 | 时长 | 样本数 | 错误率 | 平均响应(ms) | P95(ms) | 吞吐量 | 资源现象 | 结论 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |

Below the table, add a threshold judgment paragraph:

- what load is still stable
- where saturation starts
- what metric crossed the warning line first
- why this is considered the critical point

## 8. Resource Monitoring Table

| 监测点 | 指标 | 采样窗口 | 关联压测场景 | 观测值/峰值 | 现象分析 | 可能瓶颈 | 优化方向 |
| --- | --- | --- | --- | --- | --- | --- | --- |

## 9. Optimization Comparison Table

| 优化项 | 优化前问题 | 采取措施 | 优化后结果 | 是否有效 | 说明 |
| --- | --- | --- | --- | --- | --- |

## 10. Integration Testing Flowchart Template

```mermaid
flowchart TD
    A[选择集成测试场景] --> B[识别调用方与被调方]
    B --> C[准备环境与依赖]
    C --> D[确定真实依赖与Mock边界]
    D --> E[执行接口/服务调用链]
    E --> F[校验返回结果]
    F --> G[校验数据库/缓存/日志副作用]
    G --> H[记录证据与缺陷]
    H --> I[回归相关测试套件]
```

Adjust the node wording so it matches the actual project and chapter tone.
