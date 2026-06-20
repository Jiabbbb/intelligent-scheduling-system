package com.dam.controller;

import com.dam.service.SchedulingTaskService;
import com.dam.service.ShiftSchedulingAlgorithmService;
import com.dam.utils.PageUtils;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;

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
public class ShiftSchedulingAlgorithmControllerMockMvcTest {

    private ShiftSchedulingAlgorithmService algorithmService;
    private SchedulingTaskService schedulingTaskService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        algorithmService = mock(ShiftSchedulingAlgorithmService.class);
        schedulingTaskService = mock(SchedulingTaskService.class);
        ShiftSchedulingAlgorithmController controller = new ShiftSchedulingAlgorithmController();
        ReflectionTestUtils.setField(controller, "algorithmService", algorithmService);
        ReflectionTestUtils.setField(controller, "schedulingTaskService", schedulingTaskService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void deleteRelevantDataOfTaskDelegatesToAlgorithmService() throws Exception {
        mockMvc.perform(get("/scheduling/calculate/deleteRelevantDataOfTask").param("taskId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(algorithmService).deleteRelevantDataOfTask(10L);
    }

    @Test
    public void getAllAlgorithmGroupReturnsConfiguredAndCalculatedGroups() throws Exception {
        when(schedulingTaskService.listHaveCalculateAlgoGroup(10L)).thenReturn(Collections.singletonList("GOA-EASA"));

        mockMvc.perform(get("/scheduling/calculate/getAllAlgorithmGroup").param("taskId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.algorithmGroupStrList").isArray())
                .andExpect(jsonPath("$.haveCalculateAlgoGroups[0]").value("GOA-EASA"));
    }

    @Test
    public void listMultiAlgorithmResultReturnsVirtualTaskPage() throws Exception {
        when(schedulingTaskService.listVirtualTask(anyMap(), eq(10L)))
                .thenReturn(new PageUtils(Arrays.asList("result-a"), 1, 10, 1));

        mockMvc.perform(post("/scheduling/calculate/listMultiAlgorithmResult")
                        .contentType("application/json")
                        .content("{\"taskId\":10,\"page\":\"1\",\"limit\":\"10\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.totalCount").value(1))
                .andExpect(jsonPath("$.page.list[0]").value("result-a"));
    }
}
