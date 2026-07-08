package com.abin.mallchat.ai.insight;

/**
 * AI 会话洞察服务入口。
 *
 * <p>接口只接收过滤后的上下文，不关心 HTTP、登录态、room 权限和消息查询。
 * 这些旧业务能力都留在 mallchat-chat-server。</p>
 */
public interface AiInsightService {

    /**
     * 根据已经过滤好的会话上下文生成结构化洞察结果。
     */
    AiInsightResult generateInsight(AiInsightRequest request);
}
