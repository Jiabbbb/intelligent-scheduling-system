package com.dam.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.model.entity.enterprise.MessageEntity;
import com.dam.model.vo.enterprise.MessageItemVo;
import com.dam.service.MessageService;
import com.dam.utils.JwtUtil;
import com.dam.utils.PageUtils;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class MessageControllerMockMvcTest {

    private MessageService messageService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        messageService = mock(MessageService.class);
        MessageController controller = new MessageController();
        ReflectionTestUtils.setField(controller, "messageService", messageService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void sendMessageToUserListParsesUserIdsAndDelegatesToService() throws Exception {
        // 场景法：前端传入用户列表、标题、正文和类型后，控制器应正确解析并调用消息服务。
        mockMvc.perform(post("/enterprise/message/sendMesToUserList")
                        .contentType("application/json")
                        .content("{\"userIdList\":[1,2],\"subject\":\"排班通知\",\"message\":\"明日排班已发布\",\"type\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(messageService).sendMailMessage(Arrays.asList(1L, 2L), "排班通知", "明日排班已发布", 0);
    }

    @Test
    public void listReturnsPagedStoreMessages() throws Exception {
        // 等价类：门店消息列表根据 token 门店和查询条件返回分页数据。
        MessageEntity message = new MessageEntity();
        message.setId(10L);
        message.setSubject("门店公告");
        when(messageService.queryPage(anyMap(), any(QueryWrapper.class)))
                .thenReturn(new PageUtils(Collections.singletonList(message), 1, 10, 1));

        mockMvc.perform(get("/enterprise/message/list")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2))
                        .param("page", "1")
                        .param("limit", "10")
                        .param("key", "公告")
                        .param("isPublish", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.totalCount").value(1))
                .andExpect(jsonPath("$.page.list[0].subject").value("门店公告"));
    }

    @Test
    public void saveWritesEnterpriseStoreAndStoreMessageTypeFromToken() throws Exception {
        // Mock 交互验证：新增门店消息时，企业 id、门店 id 和消息类型应由后端统一补充。
        mockMvc.perform(post("/enterprise/message/save")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2))
                        .contentType("application/json")
                        .content("{\"subject\":\"公告\",\"content\":\"内容\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<MessageEntity> captor = ArgumentCaptor.forClass(MessageEntity.class);
        verify(messageService).save(captor.capture());
        assertEquals(Long.valueOf(7L), captor.getValue().getEnterpriseId());
        assertEquals(Long.valueOf(88L), captor.getValue().getStoreId());
        assertEquals(Integer.valueOf(1), captor.getValue().getType());
    }

    @Test
    public void updateMessagePublishStatusDelegatesParsedStatus() throws Exception {
        // 场景法：发布状态修改接口应解析 messageId 和 isPublish。
        mockMvc.perform(post("/enterprise/message/updateMessagePublishStatus")
                        .contentType("application/json")
                        .content("{\"messageId\":\"10\",\"isPublish\":\"1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(messageService).updateMessagePublishStatus(10L, 1);
    }

    @Test
    public void listMessageOfUserUsesUserEnterpriseAndStoreFromToken() throws Exception {
        // 场景法：员工端查询消息时，应从 token 同时解析用户、企业和门店上下文。
        MessageItemVo messageItemVo = new MessageItemVo();
        when(messageService.listMessageOfUser(eq(3L), eq(7L), eq(88L)))
                .thenReturn(Collections.singletonList(messageItemVo));

        mockMvc.perform(get("/enterprise/message/listMessageOfUser")
                        .header("token", JwtUtil.createToken(3L, "staff", 7L, 88L, 3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.messageList.length()").value(1));
    }

    @Test
    public void deleteBatchDelegatesIdsToService() throws Exception {
        // 边界值：消息批量删除覆盖多个 id 的数组传递。
        mockMvc.perform(post("/enterprise/message/deleteBatch")
                        .contentType("application/json")
                        .content("[10,11]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(messageService).removeByIds(Arrays.asList(10L, 11L));
    }
}
