package com.yuanxin.aicodeforge.langgraph4j;

import cn.hutool.json.JSONUtil;
import com.yuanxin.aicodeforge.exception.BusinessException;
import com.yuanxin.aicodeforge.exception.ErrorCode;
import com.yuanxin.aicodeforge.langgraph4j.model.QualityResult;
import com.yuanxin.aicodeforge.langgraph4j.node.*;
import com.yuanxin.aicodeforge.langgraph4j.state.WorkflowContext;
import com.yuanxin.aicodeforge.model.enums.CodeGenTypeEnum;
import lombok.extern.slf4j.Slf4j;
import org.bsc.langgraph4j.CompiledGraph;
import org.bsc.langgraph4j.GraphRepresentation;
import org.bsc.langgraph4j.GraphStateException;
import org.bsc.langgraph4j.NodeOutput;
import org.bsc.langgraph4j.prebuilt.MessagesState;
import org.bsc.langgraph4j.prebuilt.MessagesStateGraph;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.io.IOException;
import org.springframework.http.codec.ServerSentEvent;
import java.util.function.BiConsumer;
import java.util.Map;

import static org.bsc.langgraph4j.StateGraph.END;
import static org.bsc.langgraph4j.StateGraph.START;
import static org.bsc.langgraph4j.action.AsyncEdgeAction.edge_async;

/**
 * 代码生成工作流（实际可用）
 */
@Slf4j
public class CodeGenWorkflow {

    /**
     * 创建完整的工作流
     */
    public CompiledGraph<MessagesState<String>> createWorkflow() {
        try {
            return new MessagesStateGraph<String>()
                    // 添加节点 - 使用完整实现的节点
                    .addNode("image_collector", ImageCollectorNode.create())
                    .addNode("prompt_enhancer", PromptEnhancerNode.create())
                    .addNode("router", RouterNode.create())
                    .addNode("code_generator", CodeGeneratorNode.create())
                    .addNode("code_quality_check", CodeQualityCheckNode.create())
                    .addNode("project_builder", ProjectBuilderNode.create())

                    // 添加边
                    .addEdge(START, "image_collector")
                    .addEdge("image_collector", "prompt_enhancer")
                    .addEdge("prompt_enhancer", "router")
                    .addEdge("router", "code_generator")
                    .addEdge("code_generator", "code_quality_check")
                    // 新增质检条件边：根据质检结果决定下一步
                    .addConditionalEdges("code_quality_check",
                            edge_async(this::routeAfterQualityCheck),
                            Map.of(
                                    "build", "project_builder",   // 质检通过且需要构建
                                    "skip_build", END,            // 质检通过但跳过构建
                                    "fail", "code_generator"      // 质检失败，重新生成
                            ))
                    .addEdge("project_builder", END)

                    // 编译工作流
                    .compile();
        } catch (GraphStateException e) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "工作流创建失败");
        }
    }

    /**
     * 执行工作流
     */
    public WorkflowContext executeWorkflow(String originalPrompt) {
        return runWorkflow(originalPrompt, (number, step) -> { });
    }

    private WorkflowContext runWorkflow(String originalPrompt, BiConsumer<Integer, String> progress) {
        CompiledGraph<MessagesState<String>> workflow = createWorkflow();

        // 初始化 WorkflowContext
        WorkflowContext initialContext = WorkflowContext.builder()
                .originalPrompt(originalPrompt)
                .currentStep("初始化")
                .build();

        GraphRepresentation graph = workflow.getGraph(GraphRepresentation.Type.MERMAID);
        log.info("工作流图:\n{}", graph.content());
        log.info("开始执行代码生成工作流");

        WorkflowContext finalContext = null;
        int stepCounter = 1;
        for (NodeOutput<MessagesState<String>> step : workflow.stream(
                Map.of(WorkflowContext.WORKFLOW_CONTEXT_KEY, initialContext))) {
            log.info("--- 第 {} 步完成 ---", stepCounter);
            // 显示当前状态
            WorkflowContext currentContext = WorkflowContext.getContext(step.state());
            if (currentContext != null) {
                finalContext = currentContext;
                progress.accept(stepCounter, currentContext.getCurrentStep());
                log.info("完成步骤: {}", currentContext.getCurrentStep());
            }
            stepCounter++;
        }
        log.info("代码生成工作流执行完成！");
        if (finalContext == null || finalContext.getGenerationId() == null ||
                finalContext.getQualityResult() == null || !Boolean.TRUE.equals(finalContext.getQualityResult().getIsValid())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "工作流未通过质检");
        }
        return finalContext;
    }

    /** Stream typed events. Spring writes the SSE framing once, including the event name. */
    public Flux<ServerSentEvent<String>> executeWorkflowWithFlux(String prompt) {
        return Flux.create(sink -> Thread.startVirtualThread(() -> {
            try {
                sink.next(event("workflow_start", Map.of("message", "开始执行代码生成工作流")));
                WorkflowContext result = runWorkflow(prompt, (number, step) -> {
                    if (!sink.isCancelled()) {
                        sink.next(event("step_completed", Map.of("stepNumber", number, "currentStep", step)));
                    }
                });
                sink.next(event("workflow_completed", Map.of(
                        "message", "生成完成",
                        "generationId", result.getGenerationId().toString(),
                        "generationType", result.getGenerationType().getValue(),
                        "generationAttempts", result.getGenerationAttempts())));
            } catch (Exception ex) {
                log.error("工作流执行失败", ex);
                sink.next(event("workflow_error", Map.of("message", "生成或质检失败，请检查配置后重试")));
            } finally {
                sink.complete();
            }
        }));
    }

    private ServerSentEvent<String> event(String name, Object body) {
        return ServerSentEvent.<String>builder().event(name).data(JSONUtil.toJsonStr(body)).build();
    }

    public SseEmitter executeWorkflowWithSse(String prompt) {
        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
        var subscription = executeWorkflowWithFlux(prompt).subscribe(event -> {
            try {
                emitter.send(SseEmitter.event().name(event.event()).data(event.data()));
            } catch (IOException ex) {
                emitter.completeWithError(ex);
            }
        }, emitter::completeWithError, emitter::complete);
        emitter.onCompletion(subscription::dispose);
        return emitter;
    }

    /**
     * 根据质检结果决定下一步
     *
     * @param state
     * @return
     */
    private String routeAfterQualityCheck(MessagesState<String> state) {
        WorkflowContext context = WorkflowContext.getContext(state);
        QualityResult qualityResult = context.getQualityResult();
        return decideNextStep(context, qualityResult);
    }

    static String decideNextStep(WorkflowContext context, QualityResult qualityResult) {
        if (qualityResult == null || qualityResult.getIsValid() == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "未取得有效质检结果");
        }
        if (!qualityResult.getIsValid()) {
            if (context.getGenerationAttempts() >= 2) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "修复后仍未通过质检，已停止自动生成");
            }
            log.error("代码质检失败，需要重新生成代码");
            return "fail";
        }
        // 质检通过，使用原有的构建路由逻辑
        log.info("代码质检通过，继续后续流程");
        CodeGenTypeEnum generationType = context.getGenerationType();
        // HTML 和 MULTI_FILE 类型不需要构建，直接结束
        if (generationType == CodeGenTypeEnum.HTML || generationType == CodeGenTypeEnum.MULTI_FILE) {
            return "skip_build";
        }
        // VUE_PROJECT 需要构建
        return "build";
    }
}