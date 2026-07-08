package com.abin.mallchat.ai.insight;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * AI 会话洞察的结构化结果。
 *
 * <p>返回结构需要稳定给前端消费。即使底层从 mock 切换到真实模型，
 * 也优先保持这个对象的字段语义不变。</p>
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AiInsightResult {

    /**
     * 本次会话内容的短摘要。
     */
    private String summary;

    /**
     * 本轮消息涉及的主要讨论主题。
     */
    private List<String> topics;

    /**
     * 已经形成的结论或决策。
     */
    private List<String> decisions;

    /**
     * 从聊天内容里识别出的待办候选，不代表已经创建正式待办。
     */
    private List<TaskCandidate> taskCandidates;

    /**
     * AI 识别出的风险点或需要留意的问题。
     */
    private List<String> risks;

    /**
     * 仍未明确或需要继续讨论的问题。
     */
    private List<String> openQuestions;

    /**
     * 本次洞察基于哪些消息生成，用于审计和结果解释。
     */
    private AiInsightSource source;
}
