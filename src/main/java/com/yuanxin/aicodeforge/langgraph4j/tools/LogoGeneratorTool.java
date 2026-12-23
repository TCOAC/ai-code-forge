package com.yuanxin.aicodeforge.langgraph4j.tools;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;
import java.time.Duration;
import cn.hutool.core.util.StrUtil;
import com.yuanxin.aicodeforge.langgraph4j.model.ImageResource;
import com.yuanxin.aicodeforge.langgraph4j.model.enums.ImageCategoryEnum;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.yuanxin.aicodeforge.constant.AppConstant;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Logo 图片生成工具
 */
@Slf4j
@Component
public class LogoGeneratorTool {

    private static final String BASE = "https://dashscope.aliyuncs.com/api/v1";
    private final RestTemplate http;
    private final Path logoDirectory;

    // Signed model URLs expire. Store a validated PNG and send only its local path to the code model.
    private String storeLogo(String signedUrl) throws IOException {
        URI uri = URI.create(signedUrl);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null
                || !uri.getHost().endsWith(".aliyuncs.com") || uri.getUserInfo() != null
                || uri.getPort() != -1 && uri.getPort() != 443) {
            throw new IOException("Invalid logo host");
        }
        final int limit = 8 * 1024 * 1024;
        byte[] data = http.execute(uri, HttpMethod.GET, null, response -> response.getBody().readNBytes(limit + 1));
        if (data == null || data.length > limit) throw new IOException("Invalid logo size");
        try (var stream = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException("Unknown logo format");
            var reader = readers.next();
            try {
                reader.setInput(stream);
                if (reader.getWidth(0) > 4096 || reader.getHeight(0) > 4096) {
                    throw new IOException("Invalid logo dimensions");
                }
                Files.createDirectories(logoDirectory);
                String name = UUID.randomUUID() + ".png";
                Path dest = logoDirectory.resolve(name);
                if (!ImageIO.write(reader.read(0), "png", dest.toFile())) throw new IOException("Cannot save logo");
                return "/api/static/logos/" + name;
            } finally {
                reader.dispose();
            }
        }
    }

    public LogoGeneratorTool() {
        this(Path.of(AppConstant.CODE_OUTPUT_ROOT_DIR, "logos"));
    }

    LogoGeneratorTool(Path logoDirectory) {
        this.logoDirectory = logoDirectory;
        // 与本地启动脚本共用系统代理，只提交一次生成任务。
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.http = new RestTemplate(factory);
    }

    @Value("${dashscope.api-key:}")
    private String dashScopeApiKey;

    @Value("${dashscope.image-model:wan2.2-t2i-flash}")
    private String imageModel;

    @Tool("根据描述生成 Logo 设计图片，用于网站品牌标识")
    public List<ImageResource> generateLogos(@P("Logo 设计描述，如名称、行业、风格等，尽量详细") String description) {
        List<ImageResource> logoList = new ArrayList<>();
        try {
            // 构建 Logo 设计提示词
            // Keep a leading brand label out of the visual prompt.
            String visual = description.trim().replaceFirst(
                    "^(?:品牌(?:名称|名)?|名称|公司名|[A-Z][A-Z0-9_-]{2,})[^，,；;]*[，,；;]\\s*", "");
            String logoPrompt = "正方形白底中央只有一幅扁平矢量插画，" + visual
                    + "。简洁几何构图，纯图形占画面八成，四周等宽留白。";
            if (StrUtil.isBlank(dashScopeApiKey)) return logoList;
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(dashScopeApiKey.trim());
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-DashScope-Async", "enable");
            Map<String, Object> body = Map.of(
                    "model", imageModel,
                    "input", Map.of("prompt", logoPrompt, "negative_prompt",
                            "文字，字母，汉字，数字，品牌名称，标语，签名，水印，排版，text, typography, letters"),
                    "parameters", Map.of("size", "512*512", "n", 1));
            JsonNode submitted = http.postForObject(BASE + "/services/aigc/text2image/image-synthesis",
                    new HttpEntity<>(body, headers), JsonNode.class);
            String id = submitted == null ? "" : submitted.path("output").path("task_id").asText("");
            if (id.isBlank()) {
                log.warn("Logo 生成服务未返回任务编号");
                return logoList;
            }
            long deadline = System.nanoTime() + Duration.ofMinutes(2).toNanos();
            while (System.nanoTime() < deadline) {
                Thread.sleep(2000);
                JsonNode result = http.exchange(BASE + "/tasks/{id}", HttpMethod.GET,
                        new HttpEntity<>(headers), JsonNode.class, id).getBody();
                if (result == null) break;
                JsonNode output = result.path("output");
                String state = output.path("task_status").asText();
                if ("PENDING".equals(state) || "RUNNING".equals(state)) continue;
                if ("SUCCEEDED".equals(state)) {
                    for (JsonNode image : output.path("results")) {
                        String url = image.path("url").asText("");
                        if (url.startsWith("https://")) {
                            logoList.add(ImageResource.builder().category(ImageCategoryEnum.LOGO)
                                    .description(description).url(storeLogo(url)).build());
                        }
                    }
                }
                break;
            }
            if (logoList.isEmpty()) log.warn("Logo 任务超时或未返回可用图片");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("Logo 生成失败 ({})", e.getClass().getSimpleName());
        }
        return logoList;
    }
}
