package com.yuanxin.aicodeforge.langgraph4j.tools;

import com.yuanxin.aicodeforge.langgraph4j.model.enums.ImageCategoryEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class LogoGeneratorToolTest {
    private static final String BASE = "https://dashscope.aliyuncs.com/api/v1";
    @TempDir Path directory;
    private LogoGeneratorTool tool;
    private MockRestServiceServer server;

    @BeforeEach
    void setup() {
        tool = new LogoGeneratorTool(directory);
        ReflectionTestUtils.setField(tool, "dashScopeApiKey", "test");
        ReflectionTestUtils.setField(tool, "imageModel", "wan2.2-t2i-flash");
        RestTemplate http = (RestTemplate) ReflectionTestUtils.getField(tool, "http");
        server = MockRestServiceServer.bindTo(http).build();
    }

    @Test
    void submitsOnceAndPollsUntilReady() throws Exception {
        server.expect(requestTo(BASE + "/services/aigc/text2image/image-synthesis"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-DashScope-Async", "enable"))
                .andExpect(jsonPath("$.parameters.n").value(1))
                .andRespond(withSuccess("""
                        {"output":{"task_id":"job1"}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/tasks/job1")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"output":{"task_status":"RUNNING"}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/tasks/job1")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"output":{"task_status":"SUCCEEDED","results":[{"url":"https://demo.aliyuncs.com/result.png?expires=123"}]}}
                        """, MediaType.APPLICATION_JSON));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB), "png", bytes);
        server.expect(requestTo("https://demo.aliyuncs.com/result.png?expires=123"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(headerDoesNotExist("Authorization"))
                .andRespond(withSuccess(bytes.toByteArray(), MediaType.IMAGE_PNG));
        var logos = tool.generateLogos("蓝色山峰");
        assertEquals(1, logos.size());
        String path = logos.getFirst().getUrl();
        assertTrue(path.matches("/api/static/logos/[a-f0-9-]{36}[.]png"));
        Path file = directory.resolve(path.substring(path.lastIndexOf('/') + 1));
        assertEquals(16, ImageIO.read(file.toFile()).getWidth());
        assertEquals(ImageCategoryEnum.LOGO, logos.getFirst().getCategory());
        server.verify();
    }

    @Test
    void missingTaskIdDoesNotTriggerAnotherSubmission() {
        server.expect(requestTo(BASE + "/services/aigc/text2image/image-synthesis"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertTrue(tool.generateLogos("蓝色山峰").isEmpty());
        server.verify();
    }
}
