package com.abin.mallchat.ai.insight;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI 会话洞察使用的单条消息上下文。
 *
 * <p>这个对象只表示已经允许给 AI 看的消息。调用 mallchat-ai 之前，
 * chat-server 必须先完成 room 权限校验、可见消息过滤和必要脱敏。</p>
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AiInsightMessage {

    /**
     * 原 IM 消息 id，用于把 AI 结果追溯回消息上下文。
     */
    private Long msgId;

    /**
     * 发送人 uid。后续生成待办候选时可用于推断责任人。
     */
    private Long fromUid;

    /**
     * 发送人展示名。允许为空，AI 模块不能依赖它做权限判断。
     */
    private String senderName;

    /**
     * 已脱敏后的文本内容。第一版只分析文本消息。
     */
    private String content;

    /**
     * 消息创建时间展示值，先用字符串避免 AI 模块依赖旧业务时间类型。
     */
    private String createTime;
}
