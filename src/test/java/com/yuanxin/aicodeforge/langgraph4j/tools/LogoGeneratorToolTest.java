package com.yuanxin.aicodeforge.langgraph4j.tools;

import com.yuanxin.aicodeforge.langgraph4j.model.enums.ImageCategoryEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
    private final LogoGeneratorTool tool = new LogoGeneratorTool();
    private MockRestServiceServer server;

    @BeforeEach
    void setup() {
        ReflectionTestUtils.setField(tool, "dashScopeApiKey", "test");
        ReflectionTestUtils.setField(tool, "imageModel", "wan2.2-t2i-flash");
        RestTemplate http = (RestTemplate) ReflectionTestUtils.getField(tool, "http");
        server = MockRestServiceServer.bindTo(http).build();
    }

    @Test
    void submitsOnceAndPollsUntilReady() {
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
                        {"output":{"task_status":"SUCCEEDED","results":[{"url":"https://example.org/test.png"}]}}
                        """, MediaType.APPLICATION_JSON));
        var logos = tool.generateLogos("蓝色山峰");
        assertEquals(1, logos.size());
        assertEquals("https://example.org/test.png", logos.getFirst().getUrl());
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
