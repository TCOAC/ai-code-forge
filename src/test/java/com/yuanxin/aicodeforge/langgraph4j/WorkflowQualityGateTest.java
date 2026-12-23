package com.yuanxin.aicodeforge.langgraph4j;

import com.yuanxin.aicodeforge.exception.BusinessException;
import com.yuanxin.aicodeforge.langgraph4j.model.QualityResult;
import com.yuanxin.aicodeforge.langgraph4j.state.WorkflowContext;
import com.yuanxin.aicodeforge.model.enums.CodeGenTypeEnum;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkflowQualityGateTest {
    @Test
    void allowsOnlyOneAutomaticRepair() {
        WorkflowContext ctx = WorkflowContext.builder().generationAttempts(1).build();
        QualityResult failure = QualityResult.builder().isValid(false).build();
        assertEquals("fail", CodeGenWorkflow.decideNextStep(ctx, failure));
        ctx.setGenerationAttempts(2);
        assertThrows(BusinessException.class, () -> CodeGenWorkflow.decideNextStep(ctx, failure));
        assertThrows(BusinessException.class, () -> CodeGenWorkflow.decideNextStep(ctx, null));
        assertThrows(BusinessException.class, () -> CodeGenWorkflow.decideNextStep(ctx, new QualityResult()));
    }

    @Test
    void onlyBuildsVueAfterSuccessfulReview() {
        WorkflowContext ctx = WorkflowContext.builder().generationType(CodeGenTypeEnum.HTML).build();
        QualityResult passed = QualityResult.builder().isValid(true).build();
        assertEquals("skip_build", CodeGenWorkflow.decideNextStep(ctx, passed));
        ctx.setGenerationType(CodeGenTypeEnum.VUE_PROJECT);
        assertEquals("build", CodeGenWorkflow.decideNextStep(ctx, passed));
    }
}
