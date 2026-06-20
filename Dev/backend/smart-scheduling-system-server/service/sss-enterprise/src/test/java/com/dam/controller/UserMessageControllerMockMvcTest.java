package com.dam.controller;

import com.dam.model.entity.enterprise.UserMessageEntity;
import com.dam.service.UserMessageService;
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
import static org.mockito.ArgumentMatchers.anyMap;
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
public class UserMessageControllerMockMvcTest {

    private UserMessageService userMessageService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        userMessageService = mock(UserMessageService.class);
        UserMessageController controller = new UserMessageController();
        ReflectionTestUtils.setField(controller, "userMessageService", userMessageService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listReturnsPagedUserMessageData() throws Exception {
        // 正常等价类：用户消息关系列表应返回分页数据。
        UserMessageEntity entity = new UserMessageEntity();
        entity.setId(1L);
        entity.setUserId(7L);
        entity.setMessageId(10L);
        when(userMessageService.queryPage(anyMap()))
                .thenReturn(new PageUtils(Collections.singletonList(entity), 1, 10, 1));

        mockMvc.perform(get("/enterprise/userMessage/list")
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.list[0].userId").value("7"));
    }

    @Test
    public void infoReturnsUserMessageEntity() throws Exception {
        // 等价类：根据存在的用户消息关系 id 查询详情。
        UserMessageEntity entity = new UserMessageEntity();
        entity.setId(1L);
        entity.setMessageId(10L);
        when(userMessageService.getById(1L)).thenReturn(entity);

        mockMvc.perform(get("/enterprise/userMessage/info/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.userMessage.messageId").value("10"));
    }

    @Test
    public void saveDelegatesUserMessageEntityToService() throws Exception {
        // Mock 交互验证：保存用户消息关系时请求体应正确绑定为实体。
        mockMvc.perform(post("/enterprise/userMessage/save")
                        .contentType("application/json")
                        .content("{\"userId\":7,\"messageId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<UserMessageEntity> captor = ArgumentCaptor.forClass(UserMessageEntity.class);
        verify(userMessageService).save(captor.capture());
        assertEquals(Long.valueOf(7L), captor.getValue().getUserId());
        assertEquals(Long.valueOf(10L), captor.getValue().getMessageId());
    }

    @Test
    public void deleteBatchDelegatesIdsToService() throws Exception {
        // 边界值：批量删除覆盖多个用户消息关系 id。
        mockMvc.perform(post("/enterprise/userMessage/deleteBatch")
                        .contentType("application/json")
                        .content("[1,2]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(userMessageService).removeByIds(Arrays.asList(1L, 2L));
    }
}
