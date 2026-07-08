package com.abin.mallchat.common.ai.service;

import com.abin.mallchat.ai.insight.AiInsightMessage;
import com.abin.mallchat.common.chat.domain.dto.RoomVisibleRange;

import java.util.List;

/**
 * AI 会话洞察的消息上下文加载器。
 *
 * <p>这个接口属于 chat-server，因为它需要读取旧 IM 表、处理可见范围和用户信息。
 * mallchat-ai 只接收这里组装好的 AiInsightMessage。</p>
 */
public interface MessageContextLoader {

    /**
     * 根据 room 可见范围读取最近可分析的消息上下文。
     */
    List<AiInsightMessage> loadRecentMessages(RoomVisibleRange visibleRange, Integer messageLimit);
}
