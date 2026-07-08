package com.abin.mallchat.ai.insight;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * AI 从聊天内容中识别出的待办候选。
 *
 * <p>候选结果只表示“可能需要跟进”，不是正式任务。
 * 是否创建任务、分派责任人和通知用户，应该由 chat-server 或后续协作模块决定。</p>
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TaskCandidate {

    /**
     * AI 推断的责任人 uid。无法确定时为空。
     */
    private Long assigneeUid;

    /**
     * AI 推断的责任人展示名。无法确定时为空。
     */
    private String assigneeName;

    /**
     * 待办候选内容。
     */
    private String task;

    /**
     * 截止时间描述。第一版先使用自然语言，例如“未明确”。
     */
    private String deadline;

    /**
     * AI 对这个待办候选的置信度，取值建议为 0 到 1。
     */
    private BigDecimal confidence;

    /**
     * 支撑这个待办候选的来源消息 id 列表。
     */
    private List<Long> sourceMsgIds;
}
