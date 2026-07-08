package com.abin.mallchat.common.chat.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前用户在某个 room 内可读取的消息范围。
 *
 * <p>AI 会话洞察读取消息前，必须先拿到这个对象。
 * maxVisibleMsgId 为空表示不限制最大消息 id，只按最近 N 条消息查询。</p>
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RoomVisibleRange {

    /**
     * 被访问的会话 id。
     */
    private Long roomId;

    /**
     * 当前登录用户 uid。
     */
    private Long uid;

    /**
     * 当前用户最多能看到的消息 id。
     *
     * <p>单聊第一版使用 contact.lastMsgId，避免用户没有会话关系时直接按 roomId 读消息。
     * 热门群和当前仍在群内的普通群第一版不限制最大消息 id。</p>
     */
    private Long maxVisibleMsgId;
}
