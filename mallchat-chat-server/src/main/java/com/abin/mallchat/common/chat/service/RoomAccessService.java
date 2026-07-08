package com.abin.mallchat.common.chat.service;

import com.abin.mallchat.common.chat.domain.dto.RoomVisibleRange;

/**
 * room 消息读取权限服务。
 *
 * <p>这个服务只回答“当前用户能不能读这个 room，以及最多能读到哪里”。
 * AI、消息列表等读取历史消息的入口都应该先经过这里，再查询消息内容。</p>
 */
public interface RoomAccessService {

    /**
     * 校验用户是否可以读取指定 room。
     *
     * <p>无权限时直接抛业务异常，调用方不应该继续查消息或调用 AI。</p>
     */
    void checkCanReadRoom(Long uid, Long roomId);

    /**
     * 获取用户在指定 room 内的可见消息范围。
     *
     * <p>无权限时直接抛业务异常。返回对象里的 maxVisibleMsgId 可用于后续限制消息查询。</p>
     */
    RoomVisibleRange getVisibleRange(Long uid, Long roomId);
}
