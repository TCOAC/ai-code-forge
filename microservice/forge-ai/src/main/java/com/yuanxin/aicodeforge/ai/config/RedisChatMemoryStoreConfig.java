package com.yuanxin.aicodeforge.ai.config;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Configuration
public class RedisChatMemoryStoreConfig {

    // Reuse the managed connection factory so an idle socket cannot break the next chat.
    // A cold cache is repopulated from the application's persisted chat history.
    @Bean
    public ChatMemoryStore redisChatMemoryStore(StringRedisTemplate redis,
            @Value("${app.chat-memory.ttl-seconds:604800}") long ttlSeconds) {
        return new ChatMemoryStore() {
            private String key(Object id) {
                return "forge:chat:memory:" + Objects.requireNonNull(id);
            }

            @Override
            public List<ChatMessage> getMessages(Object id) {
                String json = redis.opsForValue().get(key(id));
                return json == null ? new ArrayList<>() : ChatMessageDeserializer.messagesFromJson(json);
            }

            @Override
            public void updateMessages(Object id, List<ChatMessage> messages) {
                String json = ChatMessageSerializer.messagesToJson(messages);
                if (ttlSeconds > 0) {
                    redis.opsForValue().set(key(id), json, Duration.ofSeconds(ttlSeconds));
                } else {
                    redis.opsForValue().set(key(id), json);
                }
            }

            @Override
            public void deleteMessages(Object id) {
                redis.delete(key(id));
            }
        };
    }
}
