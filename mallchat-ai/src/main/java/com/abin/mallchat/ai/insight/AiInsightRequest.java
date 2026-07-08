package com.abin.mallchat.ai.insight;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 生成会话洞察的入参。
 *
 * <p>mallchat-ai 不直接查询旧 IM 表，也不自行判断 room 权限。
 * 这里的 messages 必须由 chat-server 按当前用户权限过滤后传入。</p>
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AiInsightRequest {

    /**
     * 触发本次 AI 洞察的当前登录用户 uid。
     */
    private Long operatorUid;

    /**
     * 被分析的会话 roomId。
     */
    private Long roomId;

    /**
     * 已过滤、已脱敏、按时间顺序组织的消息上下文。
     */
    private List<AiInsightMessage> messages;
}
