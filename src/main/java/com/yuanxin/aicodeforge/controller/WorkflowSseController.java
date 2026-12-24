package com.yuanxin.aicodeforge.controller;

import com.yuanxin.aicodeforge.langgraph4j.CodeGenWorkflow;
import com.yuanxin.aicodeforge.langgraph4j.state.WorkflowContext;
import com.yuanxin.aicodeforge.exception.ErrorCode;
import com.yuanxin.aicodeforge.exception.ThrowUtils;
import com.yuanxin.aicodeforge.ratelimit.annotation.RateLimit;
import com.yuanxin.aicodeforge.ratelimit.enums.RateLimitType;
import com.yuanxin.aicodeforge.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

/**
 * 工作流 SSE 控制器
 * 演示 LangGraph4j 工作流的流式输出功能
 */
@RestController
@RequestMapping("/workflow")
public class WorkflowSseController {

    @Resource
    private UserService users;

    private void validate(String prompt, HttpServletRequest request) {
        users.getLoginUser(request);
        ThrowUtils.throwIf(prompt == null || prompt.isBlank() || prompt.length() > 1000,
                ErrorCode.PARAMS_ERROR, "请输入 1 到 1000 字的应用描述");
    }

    /**
     * 同步执行工作流
     */
    @PostMapping("/execute")
    @RateLimit(limitType = RateLimitType.USER, rate = 3, rateInterval = 60, message = "工作流请求过于频繁，请稍后再试")
    public WorkflowContext executeWorkflow(@RequestParam String prompt, HttpServletRequest request) {
        validate(prompt, request);
        return new CodeGenWorkflow().executeWorkflow(prompt);
    }

    /**
     * Flux 流式执行工作流
     */
    @RequestMapping(value = "/execute-flux", method = {RequestMethod.GET, RequestMethod.POST},
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @RateLimit(limitType = RateLimitType.USER, rate = 3, rateInterval = 60, message = "工作流请求过于频繁，请稍后再试")
    public Flux<ServerSentEvent<String>> executeWorkflowWithFlux(@RequestParam String prompt, HttpServletRequest request) {
        validate(prompt, request);
        return new CodeGenWorkflow().executeWorkflowWithFlux(prompt);
    }

    /**
     * SSE 流式执行工作流
     */
    @GetMapping(value = "/execute-sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @RateLimit(limitType = RateLimitType.USER, rate = 3, rateInterval = 60, message = "工作流请求过于频繁，请稍后再试")
    public SseEmitter executeWorkflowWithSse(@RequestParam String prompt, HttpServletRequest request) {
        validate(prompt, request);
        return new CodeGenWorkflow().executeWorkflowWithSse(prompt);
    }
}