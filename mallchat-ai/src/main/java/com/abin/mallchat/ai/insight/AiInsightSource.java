package com.abin.mallchat.ai.insight;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI 结果的来源范围。
 *
 * <p>前端可展示这个信息，后端后续也可以用它做审计、重放和问题排查。</p>
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AiInsightSource {

    /**
     * 本次分析的 roomId。
     */
    private Long roomId;

    /**
     * 实际参与分析的消息数量。
     */
    private Integer messageCount;

    /**
     * 参与分析的最小消息 id。mock 或空上下文时允许为空。
     */
    private Long startMsgId;

    /**
     * 参与分析的最大消息 id。mock 或空上下文时允许为空。
     */
    private Long endMsgId;
}
