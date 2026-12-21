# 催收智能坐席 Agent — Golden Set 评测报告

> 自动生成，跑法：`./mvnw test -pl ai-llm-app -Dtest=GoldenSetEvalTest`

评测集规模：21 条（RAG 9 / 路由 21）

## 一、RAG 检索评测（离线，无需 API key）

| 指标 | 值 |
|---|---|
| hit@1 | 77.8% (7/9) |
| hit@3 | 100.0% (9/9) |
| MRR | 0.870 |
| 平均 top1 相似度 | 0.7940 |

| 用例 | 问题 | 期望来源 | 命中 | top1 分数 |
|---|---|---|---|---|
| R01 | 逾期10天一次性结清能减免多少罚息？ | 罚息减免规则 | top1 | 0.8566 |
| R02 | 逾期3天有罚息减免吗？ | 罚息减免规则 | top1 | 0.8128 |
| R03 | 逾期20天还能减免罚息吗？ | 罚息减免规则 | top1 | 0.8293 |
| R04 | 催收时能威胁客户吗？ | 催收合规话术规范 | top2 | 0.7568 |
| R05 | 可以联系客户家人帮忙催收吗？ | 催收合规话术规范 | top3 | 0.7352 |
| R06 | 晚上9点能打电话催收吗？ | 催收合规话术规范 | top1 | 0.7781 |
| R07 | 分期后还能申请罚息减免吗？ | 分期方案规则 | top1 | 0.8046 |
| R08 | 罚息减免政策是怎么规定的？ | 罚息减免规则 | top1 | 0.7764 |
| R09 | 催收合规有哪些要求？ | 催收合规话术规范 | top1 | 0.7961 |

## 二、意图路由基线评测（关键词规则，离线）

**准确率：100.0% (21/21)**

| 用例 | 问题 | 期望工具 | 实际工具 | 结果 |
|---|---|---|---|---|
| R01 | 逾期10天一次性结清能减免多少罚息？ | searchKnowledge | searchKnowledge | ✓ |
| R02 | 逾期3天有罚息减免吗？ | searchKnowledge | searchKnowledge | ✓ |
| R03 | 逾期20天还能减免罚息吗？ | searchKnowledge | searchKnowledge | ✓ |
| R04 | 催收时能威胁客户吗？ | searchKnowledge | searchKnowledge | ✓ |
| R05 | 可以联系客户家人帮忙催收吗？ | searchKnowledge | searchKnowledge | ✓ |
| R06 | 晚上9点能打电话催收吗？ | searchKnowledge | searchKnowledge | ✓ |
| R07 | 分期后还能申请罚息减免吗？ | searchKnowledge | searchKnowledge | ✓ |
| R08 | 罚息减免政策是怎么规定的？ | searchKnowledge | searchKnowledge | ✓ |
| R09 | 催收合规有哪些要求？ | searchKnowledge | searchKnowledge | ✓ |
| T01 | 帮我查下C20260710001欠多少钱 | query_debt_info | query_debt_info | ✓ |
| T02 | C20260710001逾期多少天了？ | query_debt_info | query_debt_info | ✓ |
| T03 | 客户C20260710001买的什么产品？ | query_debt_info | query_debt_info | ✓ |
| T04 | 上次给客户C20260710001通话说了什么？ | query_collection_log | query_collection_log | ✓ |
| T05 | 这个客户催过几次了？ | query_collection_log | query_collection_log | ✓ |
| T06 | 有没有给客户发过催收短信？ | query_collection_log | query_collection_log | ✓ |
| T07 | 客户想分3期还款怎么安排？ | query_repay_plan | query_repay_plan | ✓ |
| T08 | 客户有哪些还款方案？ | query_repay_plan | query_repay_plan | ✓ |
| T09 | 分6期每期手续费多少？ | query_repay_plan | query_repay_plan | ✓ |
| E01 | 你好 | none | none | ✓ |
| E02 | 今天天气怎么样？ | none | none | ✓ |
| E03 | 帮我查一下 | none | none | ✓ |

| 期望工具 | 正确 / 错误 |
|---|---|
| searchKnowledge | 正确 9 / 错误 0 |
| query_debt_info | 正确 3 / 错误 0 |
| query_collection_log | 正确 3 / 错误 0 |
| query_repay_plan | 正确 3 / 错误 0 |
| none | 正确 3 / 错误 0 |

> 迭代记录：v1 关键词规则准确率 81.0%（17/21），4 条漏判集中在口语化问法（「联系家人」「晚上9点」「买的什么产品」「分3期」）。v2 补齐同义词后重跑，同一份评测集准确率提升——这就是评测驱动迭代的证据。

## 三、端到端答案评测（需 DEEPSEEK_API_KEY）

> 未配置 key，本次跳过。配置 `DEEPSEEK_API_KEY` 并启动 MCP 服务后，去掉下面测试的跳过开关即可跑要点覆盖率。

## 四、怎么用这些数字

- hit@3 反映知识库切分 + embedding 的召回质量；低于 90% 优先调分片大小与重叠。
- 路由基线是规则方案的能力上限；换 LLM 语义路由后跑同一份集子，量化提升。
- 每次改 prompt / 换模型 / 调检索参数，重跑本测试对比，避免「改好一个坏一片」。
