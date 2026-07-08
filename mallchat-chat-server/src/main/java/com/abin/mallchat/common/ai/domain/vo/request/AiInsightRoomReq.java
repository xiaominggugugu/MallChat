package com.abin.mallchat.common.ai.domain.vo.request;

import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 生成 room 会话洞察的请求体。
 *
 * <p>当前登录用户由 RequestHolder 获取，不能放在请求体里，避免前端伪造 uid。</p>
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AiInsightRoomReq {

    /**
     * 要分析的会话 id。
     */
    @NotNull
    @ApiModelProperty("会话id")
    private Long roomId;

    /**
     * 本次最多分析多少条消息。不传时后续服务层按 50 处理，最大不能超过 100。
     */
    @Min(1)
    @Max(100)
    @ApiModelProperty("分析消息数量，默认50，最大100")
    private Integer messageLimit;
}
