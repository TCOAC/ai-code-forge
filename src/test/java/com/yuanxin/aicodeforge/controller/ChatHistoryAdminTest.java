package com.yuanxin.aicodeforge.controller;

import com.yuanxin.aicodeforge.annotation.AuthCheck;
import com.yuanxin.aicodeforge.common.DeleteRequest;
import com.yuanxin.aicodeforge.constant.UserConstant;
import com.yuanxin.aicodeforge.exception.BusinessException;
import com.yuanxin.aicodeforge.model.entity.ChatHistory;
import com.yuanxin.aicodeforge.service.ChatHistoryService;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatHistoryAdminTest {
    private final ChatHistoryService history = mock(ChatHistoryService.class);
    private final ChatMemoryStore memory = mock(ChatMemoryStore.class);
    private final ChatHistoryController controller = new ChatHistoryController();

    ChatHistoryAdminTest() {
        ReflectionTestUtils.setField(controller, "chatHistoryService", history);
        ReflectionTestUtils.setField(controller, "redisChatMemoryStore", memory);
    }

    @Test
    void deletesOnlyTheRequestedMessageAndClearsItsConversation() throws Exception {
        var method = ChatHistoryController.class.getMethod("deleteHistory", DeleteRequest.class);
        assertEquals(UserConstant.ADMIN_ROLE, method.getAnnotation(AuthCheck.class).mustRole());
        DeleteRequest request = new DeleteRequest();
        request.setId(31L);
        when(history.getById(31L)).thenReturn(ChatHistory.builder().id(31L).appId(84L).build());
        when(history.removeById(31L)).thenReturn(true);
        assertEquals(Boolean.TRUE, controller.deleteHistory(request).getData());
        verify(history).removeById(31L);
        verify(memory).deleteMessages(84L);
        verifyNoMoreInteractions(memory);
    }

    @Test
    void missingOrUnchangedMessageNeverReportsSuccess() {
        DeleteRequest request = new DeleteRequest();
        request.setId(31L);
        assertThrows(BusinessException.class, () -> controller.deleteHistory(request));
        when(history.getById(31L)).thenReturn(ChatHistory.builder().id(31L).appId(84L).build());
        when(history.removeById(31L)).thenReturn(false);
        assertThrows(BusinessException.class, () -> controller.deleteHistory(request));
        verifyNoInteractions(memory);
    }
}
