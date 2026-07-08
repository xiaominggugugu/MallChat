package com.abin.mallchat.common.ai.controller;

import com.abin.mallchat.ai.insight.AiInsightRequest;
import com.abin.mallchat.ai.insight.AiInsightResult;
import com.abin.mallchat.ai.insight.AiInsightService;
import com.abin.mallchat.ai.insight.MockAiInsightService;
import com.abin.mallchat.common.ai.domain.vo.request.AiInsightRoomReq;
import com.abin.mallchat.common.ai.service.MessageContextLoader;
import com.abin.mallchat.common.chat.domain.dto.RoomVisibleRange;
import com.abin.mallchat.common.chat.service.RoomAccessService;
import com.abin.mallchat.common.common.domain.vo.response.ApiResult;
import com.abin.mallchat.common.common.utils.RequestHolder;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * AI 会话洞察 HTTP 入口。
 *
 * <p>当前版本已经接入 room 读取权限校验和真实消息上下文加载，但仍返回 mock 结果。</p>
 */
@RestController
@RequestMapping("/capi/ai")
@Api(tags = "AI 会话洞察")
public class AiInsightController {

    @Autowired
    private RoomAccessService roomAccessService;
    @Autowired
    private MessageContextLoader messageContextLoader;

    /**
     * 临时使用 mock 实现，避免第一版引入真实模型和外部网络依赖。
     * 后续可以改成 Spring Bean 注入具体 AiInsightService 实现。
     */
    private final AiInsightService aiInsightService = new MockAiInsightService();

    @PostMapping("/insight/room")
    @ApiOperation("生成会话洞察")
    public ApiResult<AiInsightResult> generateRoomInsight(@Valid @RequestBody AiInsightRoomReq request) {
        Long uid = RequestHolder.get().getUid();
        RoomVisibleRange visibleRange = roomAccessService.getVisibleRange(uid, request.getRoomId());

        // 当前用户只能从服务端登录态读取，不能信任前端传入 uid。
        AiInsightRequest aiRequest = AiInsightRequest.builder()
                .operatorUid(uid)
                .roomId(visibleRange.getRoomId())
                .messages(messageContextLoader.loadRecentMessages(visibleRange, request.getMessageLimit()))
                .build();
        return ApiResult.success(aiInsightService.generateInsight(aiRequest));
    }
}
