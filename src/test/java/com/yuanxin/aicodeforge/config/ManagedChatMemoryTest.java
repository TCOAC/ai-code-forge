package com.yuanxin.aicodeforge.config;

import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ManagedChatMemoryTest {
    @Test
    @SuppressWarnings("unchecked")
    void keepsMessageIdsSeparateAndHonoursExpiry() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var store = new RedisChatMemoryStoreConfig().redisChatMemoryStore(redis, 3600);
        var original = UserMessage.from("第一轮");
        String key = "forge:chat:memory:123";
        assertTrue(store.getMessages(123L).isEmpty());
        store.updateMessages(123L, List.of(original));
        var json = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(values).set(eq(key), json.capture(), eq(Duration.ofHours(1)));
        when(values.get(key)).thenReturn(json.getValue());
        assertEquals(List.of(original), store.getMessages(123L));
        assertTrue(store.getMessages(124L).isEmpty());
        store.deleteMessages(123L);
        verify(redis).delete(key);
    }
}
