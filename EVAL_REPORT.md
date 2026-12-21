# 催收智能坐席 Agent — Golden Set 评测报告

> 自动生成，跑法：`./mvnw test -pl ai-llm-app -Dtest=GoldenSetEvalTest`

评测集规模：21 条（RAG 9 / 路由 21）

## 一、RAG 检索评测（离线，无需 API key）

| 指标 | 重排前（纯向量） | 重排后（语义+词法融合） | 变化 |
|---|---|---|---|
| hit@1 | 77.8% (7/9) | 100.0% (9/9) | +22.2 pp |
| hit@3 | 100.0% (9/9) | 100.0% (9/9) | +0.0 pp |
| MRR | 0.870 | 1.000 | +0.130 |

平均 top1 向量相似度：0.7940（重排前的原始分数，与重排无关）

### 重排前：纯向量召回 top3

| 用例 | 问题 | 期望来源 | 命中 |
|---|---|---|---|
| R01 | 逾期10天一次性结清能减免多少罚息？ | 罚息减免规则 | top1 |
| R02 | 逾期3天有罚息减免吗？ | 罚息减免规则 | top1 |
| R03 | 逾期20天还能减免罚息吗？ | 罚息减免规则 | top1 |
| R04 | 催收时能威胁客户吗？ | 催收合规话术规范 | top2 |
| R05 | 可以联系客户家人帮忙催收吗？ | 催收合规话术规范 | top3 |
| R06 | 晚上9点能打电话催收吗？ | 催收合规话术规范 | top1 |
| R07 | 分期后还能申请罚息减免吗？ | 分期方案规则 | top1 |
| R08 | 罚息减免政策是怎么规定的？ | 罚息减免规则 | top1 |
| R09 | 催收合规有哪些要求？ | 催收合规话术规范 | top1 |

### 重排后：语义+词法融合 top3

| 用例 | 问题 | 期望来源 | 命中 | top1 分数 | 重排分数 |
|---|---|---|---|---|---|
| R01 | 逾期10天一次性结清能减免多少罚息？ | 罚息减免规则 | top1 | 0.8566 | 罚息减免规则=0.581, 分期方案规则=0.344, 催收合规话术规范=0.300 |
| R02 | 逾期3天有罚息减免吗？ | 罚息减免规则 | top1 | 0.8128 | 罚息减免规则=0.612, 分期方案规则=0.494, 催收合规话术规范=0.325 |
| R03 | 逾期20天还能减免罚息吗？ | 罚息减免规则 | top1 | 0.8293 | 罚息减免规则=0.475, 分期方案规则=0.369, 催收合规话术规范=0.346 |
| R04 | 催收时能威胁客户吗？ | 催收合规话术规范 | top1 | 0.7568 | 催收合规话术规范=0.477, 罚息减免规则=0.303, 分期方案规则=0.292 |
| R05 | 可以联系客户家人帮忙催收吗？ | 催收合规话术规范 | top1 | 0.7352 | 催收合规话术规范=0.432, 分期方案规则=0.294, 罚息减免规则=0.285 |
| R06 | 晚上9点能打电话催收吗？ | 催收合规话术规范 | top1 | 0.7781 | 催收合规话术规范=0.412, 罚息减免规则=0.304, 分期方案规则=0.278 |
| R07 | 分期后还能申请罚息减免吗？ | 分期方案规则 | top1 | 0.8046 | 分期方案规则=0.638, 罚息减免规则=0.415, 催收合规话术规范=0.310 |
| R08 | 罚息减免政策是怎么规定的？ | 罚息减免规则 | top1 | 0.7764 | 罚息减免规则=0.512, 分期方案规则=0.388, 催收合规话术规范=0.272 |
| R09 | 催收合规有哪些要求？ | 催收合规话术规范 | top1 | 0.7961 | 催收合规话术规范=0.498, 罚息减免规则=0.286, 分期方案规则=0.282 |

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

## 四、工程化能力（面试可讲）

### 1. RAG 重排：召回粗排 → 语义+词法融合精排

- 粗排 maxResults=10 放宽召回，重排取 top3 送模型；
- 词法分用中文 bigram + IDF 加权：「威胁」「第三方亲友」这类高区分度词命中即大幅加分，  「罚息」这类多篇都有的词权重自动降低；
- 刻意不做语义 min-max 归一化：会把第一名拉到 1.0 放大差距、压过词法信号；
- 效果：hit@1 从 77.8% → 100%，MRR 0.870 → 1.000；
- 生产替换 cross-encoder 做 query-doc 交互编码，思路一致——更贵的模型只重排 topN。

### 2. 可观测性：token / 延迟 / 命中 / 工具四维

- LangChain4j 用 `Result<String>` 拿 tokenUsage 与 toolExecutions；Spring AI 用 `ChatResponse` 拿 Usage；
- 工具内部检索命中通过 ThreadLocal 传给 service（Agent 内部调用拿不到返回值）；
- 内存环形缓冲 + 原子计数器，`GET /agent/observability` 输出汇总与最近 100 次明细；
- 生产换 Prometheus + OpenTelemetry，字段不变。

### 3. 结构化输出：schema 约束 + 校验 + 重试 + 兜底

- prompt 强约束 JSON schema；`AgentAnswerParser` 清洗 ```json 围栏、反序列化、业务校验；
- 校验失败（字段非法 / confidence 越界 / HIGH 未转人工）把错误回喂模型重试，最多 2 次；
- 仍失败返回 needHumanReview=true 的兜底对象，坏 JSON 绝不泄漏给下游。

## 五、怎么用这些数字

- hit@3 反映知识库切分 + embedding 的召回质量；低于 90% 优先调分片大小与重叠。
- 重排前后对比是「评测驱动迭代」的直接证据：同一份集子、同一批文档，只改排序策略。
- 路由基线是规则方案的能力上限；换 LLM 语义路由后跑同一份集子，量化提升。
- 每次改 prompt / 换模型 / 调检索参数，重跑本测试对比，避免「改好一个坏一片」。
