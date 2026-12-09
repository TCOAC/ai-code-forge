package com.yuanxin.aicodeforge.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.yuanxin.aicodeforge.model.entity.ChatHistory;
import com.yuanxin.aicodeforge.model.enums.ChatHistoryMessageTypeEnum;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

class ChatHistoryServiceImplTest {

    private ChatHistory history(String type, String message, int minute) {
        return ChatHistory.builder()
                .appId(1L)
                .messageType(type)
                .message(message)
                .createTime(LocalDateTime.of(2026, 1, 1, 10, minute))
                .build();
    }

    @Test
    void loadRestoresChronologicalOrderAndSkipsErrorRecords() {
        ChatHistoryServiceImpl service = Mockito.spy(new ChatHistoryServiceImpl());
        // 数据库按时间倒序返回
        List<ChatHistory> desc = List.of(
                history(ChatHistoryMessageTypeEnum.AI.getValue(), "第二轮回复", 3),
                history(ChatHistoryMessageTypeEnum.USER.getValue(), "第二轮提问", 2),
                history(ChatHistoryMessageTypeEnum.AI.getValue(), "AI回复失败: timeout", 1),
                history(ChatHistoryMessageTypeEnum.USER.getValue(), "第一轮提问", 0));
        doReturn(desc).when(service).list(any(QueryWrapper.class));
        MessageWindowChatMemory memory = MessageWindowChatMemory.builder().maxMessages(20).build();

        int loaded = service.loadChatHistoryToMemory(1L, memory, 20);

        assertEquals(3, loaded);
        List<ChatMessage> messages = memory.messages();
        assertEquals(3, messages.size());
        assertInstanceOf(UserMessage.class, messages.get(0));
        assertEquals("第一轮提问", ((UserMessage) messages.get(0)).singleText());
        assertInstanceOf(UserMessage.class, messages.get(1));
        assertEquals("第二轮提问", ((UserMessage) messages.get(1)).singleText());
        assertInstanceOf(AiMessage.class, messages.get(2));
        assertEquals("第二轮回复", ((AiMessage) messages.get(2)).text());
    }

    @Test
    void emptyHistoryKeepsExistingMemory() {
        ChatHistoryServiceImpl service = Mockito.spy(new ChatHistoryServiceImpl());
        doReturn(List.of()).when(service).list(any(QueryWrapper.class));
        MessageWindowChatMemory memory = MessageWindowChatMemory.builder().maxMessages(20).build();
        memory.add(UserMessage.from("已有上下文"));

        int loaded = service.loadChatHistoryToMemory(1L, memory, 20);

        assertEquals(0, loaded);
        assertEquals(1, memory.messages().size());
    }
}