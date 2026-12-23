package com.yuanxin.aicodeforge.core.builder;

import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;

class VueBuildEnvironmentTest {
    @Test
    void exposesOnlyBuildSettingsToGeneratedScripts() {
        Map<String, String> env = new HashMap<>(Map.of(
                "Path", "bin", "HOME", "work", "npm_config_prefer_offline", "true",
                "DASHSCOPE_API_KEY", "test", "SPRING_DATASOURCE_PASSWORD", "test",
                "SPRING_APPLICATION_JSON", "test", "OTHER_PRIVATE_SETTING", "test"));
        VueProjectBuilder.restrictEnvironment(env);
        assertEquals(Map.of("Path", "bin", "HOME", "work", "npm_config_prefer_offline", "true"), env);
    }
}
