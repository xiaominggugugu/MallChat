package com.abin.mallchat.common.chat.service.impl;

import com.abin.mallchat.common.chat.dao.ContactDao;
import com.abin.mallchat.common.chat.dao.GroupMemberDao;
import com.abin.mallchat.common.chat.dao.RoomFriendDao;
import com.abin.mallchat.common.chat.domain.dto.RoomVisibleRange;
import com.abin.mallchat.common.chat.domain.entity.Contact;
import com.abin.mallchat.common.chat.domain.entity.GroupMember;
import com.abin.mallchat.common.chat.domain.entity.Room;
import com.abin.mallchat.common.chat.domain.entity.RoomFriend;
import com.abin.mallchat.common.chat.domain.entity.RoomGroup;
import com.abin.mallchat.common.chat.service.RoomAccessService;
import com.abin.mallchat.common.chat.service.cache.RoomCache;
import com.abin.mallchat.common.chat.service.cache.RoomGroupCache;
import com.abin.mallchat.common.common.domain.enums.NormalOrNoEnum;
import com.abin.mallchat.common.common.utils.AssertUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * room 读取权限的第一版实现。
 *
 * <p>规则保持和旧 IM 发消息校验一致：热门群允许登录用户读取，单聊只允许双方读取，
 * 普通群只允许当前群成员读取。这里不查询消息正文，只返回后续查询需要的可见范围。</p>
 */
@Service
public class RoomAccessServiceImpl implements RoomAccessService {

    @Autowired
    private RoomCache roomCache;
    @Autowired
    private RoomFriendDao roomFriendDao;
    @Autowired
    private RoomGroupCache roomGroupCache;
    @Autowired
    private GroupMemberDao groupMemberDao;
    @Autowired
    private ContactDao contactDao;

    @Override
    public void checkCanReadRoom(Long uid, Long roomId) {
        getVisibleRange(uid, roomId);
    }

    @Override
    public RoomVisibleRange getVisibleRange(Long uid, Long roomId) {
        AssertUtil.isNotEmpty(uid, "用户未登录");
        AssertUtil.isNotEmpty(roomId, "房间号有误");

        Room room = roomCache.get(roomId);
        AssertUtil.isNotEmpty(room, "房间号有误");

        if (room.isHotRoom()) {
            return buildRange(uid, roomId, null);
        }
        if (room.isRoomFriend()) {
            return getFriendVisibleRange(uid, roomId);
        }
        if (room.isRoomGroup()) {
            return getGroupVisibleRange(uid, roomId);
        }

        AssertUtil.isTrue(false, "房间类型有误");
        return null;
    }

    /**
     * 单聊必须满足三个条件：
     * room_friend 存在、房间状态正常、当前用户是单聊双方之一。
     *
     * <p>第一版还要求 contact 存在，并用 contact.lastMsgId 作为最大可见消息 id。</p>
     */
    private RoomVisibleRange getFriendVisibleRange(Long uid, Long roomId) {
        RoomFriend roomFriend = roomFriendDao.getByRoomId(roomId);
        AssertUtil.isNotEmpty(roomFriend, "房间号有误");
        AssertUtil.equal(NormalOrNoEnum.NORMAL.getStatus(), roomFriend.getStatus(), "您无权访问该会话");
        AssertUtil.isTrue(isFriendMember(uid, roomFriend), "您无权访问该会话");

        Contact contact = contactDao.get(uid, roomId);
        AssertUtil.isNotEmpty(contact, "您无权访问该会话");
        return buildRange(uid, roomId, contact.getLastMsgId());
    }

    /**
     * 普通群第一版只允许当前群成员读取。
     *
     * <p>被移出群后的历史可见范围先不做；后续如果要支持，可以改为使用 contact.lastMsgId
     * 限制 maxVisibleMsgId。</p>
     */
    private RoomVisibleRange getGroupVisibleRange(Long uid, Long roomId) {
        RoomGroup roomGroup = roomGroupCache.get(roomId);
        AssertUtil.isNotEmpty(roomGroup, "房间号有误");

        GroupMember member = groupMemberDao.getMember(roomGroup.getId(), uid);
        AssertUtil.isNotEmpty(member, "您无权访问该会话");
        return buildRange(uid, roomId, null);
    }

    private boolean isFriendMember(Long uid, RoomFriend roomFriend) {
        return Objects.equals(uid, roomFriend.getUid1()) || Objects.equals(uid, roomFriend.getUid2());
    }

    private RoomVisibleRange buildRange(Long uid, Long roomId, Long maxVisibleMsgId) {
        return RoomVisibleRange.builder()
                .uid(uid)
                .roomId(roomId)
                .maxVisibleMsgId(maxVisibleMsgId)
                .build();
    }
}
