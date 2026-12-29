package com.yuanxin.aicodeforge.controller;

import com.yuanxin.aicodeforge.annotation.AuthCheck;
import com.yuanxin.aicodeforge.common.BaseResponse;
import com.yuanxin.aicodeforge.common.ResultUtils;
import com.yuanxin.aicodeforge.constant.UserConstant;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Meter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Read-only aggregate view. Do not return prompts, error messages or user tags. */
@RestController
@RequestMapping("/admin/monitor")
public class MonitorController {
    private final MeterRegistry registry;
    public MonitorController(MeterRegistry registry) {
        this.registry = registry;
    }

    public record ModelUsage(String model, long started, long success, long failed,
                             long input, long output, long tokens, Double latencyMs) {}
    public record Overview(long timestamp, Double cpu, long heapUsed, long heapMax,
                           Double httpMs, List<ModelUsage> models) {}

    private static class Stats {
        long started, success, failed, input, output, tokens, measured;
        double ms;
        ModelUsage view(String model) {
            return new ModelUsage(model, started, success, failed, input, output,
                    tokens, measured == 0 ? null : ms / measured);
        }
    }

    private static Stats stats(Map<String, Stats> stats, Meter meter) {
        String name = meter.getId().getTag("model_name");
        return stats.computeIfAbsent(name == null ? "未知模型" : name, k -> new Stats());
    }

    @GetMapping("/overview")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Overview> overview() {
        Map<String, Stats> models = new TreeMap<>();
        registry.find("ai_model_requests_total").counters().forEach(counter -> {
            Stats s = stats(models, counter);
            long n = (long) counter.count();
            switch (String.valueOf(counter.getId().getTag("status"))) {
                case "started" -> s.started += n;
                case "success" -> s.success += n;
                case "error" -> s.failed += n;
            }
        });
        registry.find("ai_model_tokens_total").counters().forEach(counter -> {
            Stats s = stats(models, counter);
            long n = (long) counter.count();
            switch (String.valueOf(counter.getId().getTag("token_type"))) {
                case "input" -> s.input += n;
                case "output" -> s.output += n;
                case "total" -> s.tokens += n;
            }
        });
        registry.find("ai_model_response_duration_seconds").timers().forEach(timer -> {
            Stats s = stats(models, timer);
            s.ms += timer.totalTime(TimeUnit.MILLISECONDS);
            s.measured += timer.count();
        });
        var http = registry.find("http.server.requests").timers();
        long requests = http.stream().mapToLong(t -> t.count()).sum();
        double ms = http.stream().mapToDouble(t -> t.totalTime(TimeUnit.MILLISECONDS)).sum();
        var cpu = registry.find("process.cpu.usage").gauge();
        double load = cpu == null ? Double.NaN : cpu.value();
        Runtime runtime = Runtime.getRuntime();
        List<ModelUsage> rows = models.entrySet().stream().map(e -> e.getValue().view(e.getKey()))
                .sorted(Comparator.comparingLong(ModelUsage::started).reversed()).toList();
        return ResultUtils.success(new Overview(System.currentTimeMillis(),
                Double.isFinite(load) && load >= 0 ? load : null,
                runtime.totalMemory() - runtime.freeMemory(), runtime.maxMemory(),
                requests == 0 ? null : ms / requests, rows));
    }
}
