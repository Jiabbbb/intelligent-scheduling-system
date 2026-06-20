package com.dam.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.feign.EnterpriseFeignService;
import com.dam.model.entity.shiftScheduling.SchedulingTaskEntity;
import com.dam.model.result.R;
import com.dam.service.SchedulingTaskService;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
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
public class SchedulingTaskControllerMockMvcTest {

    private SchedulingTaskService schedulingTaskService;
    private EnterpriseFeignService enterpriseFeignService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        schedulingTaskService = mock(SchedulingTaskService.class);
        enterpriseFeignService = mock(EnterpriseFeignService.class);
        SchedulingTaskController controller = new SchedulingTaskController();
        ReflectionTestUtils.setField(controller, "schedulingTaskService", schedulingTaskService);
        ReflectionTestUtils.setField(controller, "enterpriseFeignService", enterpriseFeignService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void getAllTaskNumReturnsRealTaskCount() throws Exception {
        when(schedulingTaskService.count(any(QueryWrapper.class))).thenReturn(5L);

        mockMvc.perform(get("/scheduling/schedulingTask/getAllTaskNum"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.count").value(5));
    }

    @Test
    public void saveCopiesSchedulingRuleAndSetsStoreId() throws Exception {
        when(enterpriseFeignService.copySchedulingRule(100L)).thenReturn(R.ok().addData("ruleId", 200L));

        mockMvc.perform(post("/scheduling/schedulingTask/save")
                        .header("token", JwtUtil.createToken(1L, "manager", 88L, 100L, 2))
                        .contentType("application/json")
                        .content("{\"name\":\"五月排班\",\"duration\":30,\"intervalc\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<SchedulingTaskEntity> captor = ArgumentCaptor.forClass(SchedulingTaskEntity.class);
        verify(schedulingTaskService).save(captor.capture());
        assertEquals("五月排班", captor.getValue().getName());
        assertEquals(Long.valueOf(100L), captor.getValue().getStoreId());
        assertEquals(Long.valueOf(200L), captor.getValue().getSchedulingRuleId());
    }

    @Test
    public void updateTaskPublishStatusDelegatesToService() throws Exception {
        mockMvc.perform(post("/scheduling/schedulingTask/updateTaskPublishStatus")
                        .contentType("application/json")
                        .content("{\"taskId\":10,\"isPublish\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(schedulingTaskService).updateTaskPublishStatus(10L, 1);
    }
}
