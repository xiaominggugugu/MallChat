package com.abin.mallchat.ai.insight;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 会话洞察 mock 实现。
 *
 * <p>第一阶段用于打通 chat-server 到 mallchat-ai 的调用链和前端返回结构。
 * 这里不调用真实模型，也不读取真实消息；后续接 LLM 时替换实现即可。</p>
 */
public class MockAiInsightService implements AiInsightService {

    @Override
    public AiInsightResult generateInsight(AiInsightRequest request) {
        Long roomId = request == null ? null : request.getRoomId();
        List<AiInsightMessage> messages = request == null ? Collections.<AiInsightMessage>emptyList() : request.getMessages();
        if (Objects.isNull(messages)) {
            messages = Collections.emptyList();
        }
        return AiInsightResult.builder()
                .summary("这是一个 mock 会话摘要。")
                .topics(Arrays.asList("AI 会话洞察", "消息权限"))
                .decisions(Collections.singletonList("AI 不直接读取旧业务表"))
                .taskCandidates(Collections.<TaskCandidate>emptyList())
                .risks(Collections.singletonList("当前结果由 mock 生成"))
                .openQuestions(Collections.<String>emptyList())
                .source(AiInsightSource.builder()
                        .roomId(roomId)
                        .messageCount(messages.size())
                        .startMsgId(getStartMsgId(messages))
                        .endMsgId(getEndMsgId(messages))
                        .build())
                .build();
    }

    private Long getStartMsgId(List<AiInsightMessage> messages) {
        return messages.isEmpty() ? null : messages.get(0).getMsgId();
    }

    private Long getEndMsgId(List<AiInsightMessage> messages) {
        return messages.isEmpty() ? null : messages.get(messages.size() - 1).getMsgId();
    }
}
