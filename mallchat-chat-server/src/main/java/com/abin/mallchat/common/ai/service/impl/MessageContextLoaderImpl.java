package com.abin.mallchat.common.ai.service.impl;

import com.abin.mallchat.ai.insight.AiInsightMessage;
import com.abin.mallchat.common.ai.service.MessageContextLoader;
import com.abin.mallchat.common.chat.dao.MessageDao;
import com.abin.mallchat.common.chat.domain.dto.RoomVisibleRange;
import com.abin.mallchat.common.chat.domain.entity.Message;
import com.abin.mallchat.common.user.domain.dto.SummeryInfoDTO;
import com.abin.mallchat.common.user.service.cache.UserSummaryCache;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 从旧 IM 消息表加载 AI 可用上下文。
 *
 * <p>第一版只读取文本消息，并预留脱敏入口。后续如果要支持图片、文件摘要或更复杂脱敏，
 * 应该先在这里转换成 AI 可消费的安全文本，再传给 mallchat-ai。</p>
 */
@Service
public class MessageContextLoaderImpl implements MessageContextLoader {

    private static final int DEFAULT_MESSAGE_LIMIT = 50;
    private static final int MAX_MESSAGE_LIMIT = 100;
    private static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";

    @Autowired
    private MessageDao messageDao;
    @Autowired
    private UserSummaryCache userSummaryCache;

    @Override
    public List<AiInsightMessage> loadRecentMessages(RoomVisibleRange visibleRange, Integer messageLimit) {
        Integer limit = normalizeLimit(messageLimit);
        List<Message> messages = messageDao.listRecentVisibleTextMsg(
                visibleRange.getRoomId(),
                visibleRange.getMaxVisibleMsgId(),
                limit);
        Collections.reverse(messages);
        return buildAiMessages(messages);
    }

    private Integer normalizeLimit(Integer messageLimit) {
        if (Objects.isNull(messageLimit)) {
            return DEFAULT_MESSAGE_LIMIT;
        }
        return Math.min(Math.max(messageLimit, 1), MAX_MESSAGE_LIMIT);
    }

    private List<AiInsightMessage> buildAiMessages(List<Message> messages) {
        if (messages.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, SummeryInfoDTO> userMap = userSummaryCache.getBatch(messages.stream()
                .map(Message::getFromUid)
                .distinct()
                .collect(Collectors.toList()));
        SimpleDateFormat dateFormat = new SimpleDateFormat(DATE_TIME_PATTERN);
        return messages.stream()
                .map(message -> buildAiMessage(message, userMap, dateFormat))
                .collect(Collectors.toList());
    }

    private AiInsightMessage buildAiMessage(Message message, Map<Long, SummeryInfoDTO> userMap, SimpleDateFormat dateFormat) {
        SummeryInfoDTO sender = userMap.get(message.getFromUid());
        return AiInsightMessage.builder()
                .msgId(message.getId())
                .fromUid(message.getFromUid())
                .senderName(Objects.isNull(sender) ? null : sender.getName())
                .content(redact(message.getContent()))
                .createTime(Objects.isNull(message.getCreateTime()) ? null : dateFormat.format(message.getCreateTime()))
                .build();
    }

    /**
     * 最小脱敏占位。
     *
     * <p>当前先原样返回，保证上下文链路打通。下一阶段可以在这里替换手机号、邮箱、
     * token 等敏感信息，再把内容交给 AI。</p>
     */
    private String redact(String content) {
        return content;
    }
}
