package com.yuanxin.aicodeforge.controller;

import com.yuanxin.aicodeforge.annotation.AuthCheck;
import com.yuanxin.aicodeforge.constant.UserConstant;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class MonitorControllerTest {
    @Test
    void requiresAdminAndKeepsMissingMeasurementsEmpty() throws Exception {
        assertEquals(UserConstant.ADMIN_ROLE, MonitorController.class.getMethod("overview")
                .getAnnotation(AuthCheck.class).mustRole());
        var registry = new SimpleMeterRegistry();
        try {
            var view = new MonitorController(registry).overview().getData();
            assertNull(view.cpu());
            assertNull(view.httpMs());
            assertTrue(view.models().isEmpty());
        } finally { registry.close(); }
    }

    @Test
    void groupsByModelWithoutDisclosingUserLabelsOrDoubleCountingTokens() {
        var registry = new SimpleMeterRegistry();
        try {
            for (String user : new String[]{"u1", "u2"}) {
                registry.counter("ai_model_requests_total", "model_name", "alpha", "status", "started", "user_id", user).increment();
                registry.counter("ai_model_requests_total", "model_name", "alpha", "status",
                        user.equals("u1") ? "success" : "error", "user_id", user).increment();
                registry.timer("ai_model_response_duration_seconds", "model_name", "alpha", "user_id", user)
                        .record(Duration.ofMillis(user.equals("u1") ? 10 : 30));
            }
            registry.counter("ai_model_requests_total", "model_name", "beta", "status", "started").increment();
            registry.counter("ai_model_tokens_total", "model_name", "alpha", "token_type", "input").increment(5);
            registry.counter("ai_model_tokens_total", "model_name", "alpha", "token_type", "output").increment(7);
            registry.counter("ai_model_tokens_total", "model_name", "alpha", "token_type", "total").increment(12);
            registry.timer("http.server.requests", "uri", "/a").record(Duration.ofMillis(10));
            registry.timer("http.server.requests", "uri", "/a").record(Duration.ofMillis(20));
            registry.timer("http.server.requests", "uri", "/b").record(Duration.ofMillis(60));
            var view = new MonitorController(registry).overview().getData();
            assertEquals(30.0, view.httpMs(), 0.001);
            assertEquals(2, view.models().size());
            assertEquals(new MonitorController.ModelUsage("alpha", 2, 1, 1, 5, 7, 12, 20.0), view.models().getFirst());
            assertNull(view.models().getLast().latencyMs());
        } finally { registry.close(); }
    }
}
