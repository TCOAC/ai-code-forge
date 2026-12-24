package com.yuanxin.aicodeforge.controller;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.yuanxin.aicodeforge.annotation.AuthCheck;
import com.yuanxin.aicodeforge.common.BaseResponse;
import com.yuanxin.aicodeforge.common.DeleteRequest;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.springframework.transaction.annotation.Transactional;
import com.yuanxin.aicodeforge.common.ResultUtils;
import com.yuanxin.aicodeforge.constant.UserConstant;
import com.yuanxin.aicodeforge.exception.ErrorCode;
import com.yuanxin.aicodeforge.exception.ThrowUtils;
import com.yuanxin.aicodeforge.model.dto.chathistory.ChatHistoryQueryRequest;
import com.yuanxin.aicodeforge.model.entity.ChatHistory;
import com.yuanxin.aicodeforge.model.entity.User;
import com.yuanxin.aicodeforge.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import com.yuanxin.aicodeforge.service.ChatHistoryService;

import java.time.LocalDateTime;

/**
 * 对话历史 控制层。
 *
 * @author YuanXin
 */
@RestController
@RequestMapping("/chatHistory")
public class ChatHistoryController {

    @Resource
    private ChatHistoryService chatHistoryService;

    @Resource
    private ChatMemoryStore redisChatMemoryStore;

    @PostMapping("/admin/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @Transactional(rollbackFor = Exception.class)
    public BaseResponse<Boolean> deleteHistory(@RequestBody DeleteRequest request) {
        ThrowUtils.throwIf(request == null || request.getId() == null || request.getId() <= 0,
                ErrorCode.PARAMS_ERROR);
        ChatHistory history = chatHistoryService.getById(request.getId());
        ThrowUtils.throwIf(history == null, ErrorCode.NOT_FOUND_ERROR);
        ThrowUtils.throwIf(!chatHistoryService.removeById(request.getId()), ErrorCode.OPERATION_ERROR);
        // The next turn rebuilds only this app's conversation from non-deleted records.
        redisChatMemoryStore.deleteMessages(history.getAppId());
        return ResultUtils.success(true);
    }

    @Resource
    private UserService userService;

    /**
     * 分页查询某个应用的对话历史（游标查询）
     *
     * @param appId          应用ID
     * @param pageSize       页面大小
     * @param lastCreateTime 最后一条记录的创建时间
     * @param request        请求
     * @return 对话历史分页
     */
    @GetMapping("/app/{appId}")
    public BaseResponse<Page<ChatHistory>> listAppChatHistory(@PathVariable Long appId,
                                                              @RequestParam(defaultValue = "10") int pageSize,
                                                              @RequestParam(required = false) LocalDateTime lastCreateTime,
                                                              HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        Page<ChatHistory> result = chatHistoryService.listAppChatHistoryByPage(appId, pageSize, lastCreateTime, loginUser);
        return ResultUtils.success(result);
    }

    /**
     * 管理员分页查询所有对话历史
     *
     * @param chatHistoryQueryRequest 查询请求
     * @return 对话历史分页
     */
    @PostMapping("/admin/list/page/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<ChatHistory>> listAllChatHistoryByPageForAdmin(@RequestBody ChatHistoryQueryRequest chatHistoryQueryRequest) {
        ThrowUtils.throwIf(chatHistoryQueryRequest == null, ErrorCode.PARAMS_ERROR);
        long pageNum = chatHistoryQueryRequest.getPageNum();
        long pageSize = chatHistoryQueryRequest.getPageSize();
        // 查询数据
        QueryWrapper queryWrapper = chatHistoryService.getQueryWrapper(chatHistoryQueryRequest);
        Page<ChatHistory> result = chatHistoryService.page(Page.of(pageNum, pageSize), queryWrapper);
        return ResultUtils.success(result);
    }
}
