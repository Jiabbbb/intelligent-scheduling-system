package com.dam.controller;

import com.dam.model.entity.shiftScheduling.SchedulingDateEntity;
import com.dam.service.SchedulingDateService;
import com.dam.service.SchedulingShiftService;
import com.dam.service.SchedulingTaskService;
import com.dam.service.ShiftUserService;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class SchedulingDateControllerMockMvcTest {

    private SchedulingDateService schedulingDateService;
    private SchedulingTaskService schedulingTaskService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        schedulingDateService = mock(SchedulingDateService.class);
        schedulingTaskService = mock(SchedulingTaskService.class);
        SchedulingDateController controller = new SchedulingDateController();
        ReflectionTestUtils.setField(controller, "schedulingDateService", schedulingDateService);
        ReflectionTestUtils.setField(controller, "schedulingShiftService", mock(SchedulingShiftService.class));
        ReflectionTestUtils.setField(controller, "shiftUserService", mock(ShiftUserService.class));
        ReflectionTestUtils.setField(controller, "schedulingTaskService", schedulingTaskService);
        ReflectionTestUtils.setField(controller, "enterpriseFeignService", null);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void saveDelegatesSchedulingDateToService() throws Exception {
        mockMvc.perform(post("/scheduling/schedulingdate/save")
                        .contentType("application/json")
                        .content("{\"id\":41,\"storeId\":88,\"taskId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<SchedulingDateEntity> captor = ArgumentCaptor.forClass(SchedulingDateEntity.class);
        verify(schedulingDateService).save(captor.capture());
        assertEquals(Long.valueOf(41L), captor.getValue().getId());
        assertEquals(Long.valueOf(88L), captor.getValue().getStoreId());
    }

    @Test
    public void listDateByConditionReturnsEmptyMapWhenNoPublishedTaskExists() throws Exception {
        when(schedulingTaskService.list(any())).thenReturn(Collections.emptyList());

        mockMvc.perform(post("/scheduling/schedulingdate/listDateByCondition")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2))
                        .contentType("application/json")
                        .content("{\"day\":\"2024-5-1\",\"positionIdList\":[],\"userIdList\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.dateEntityMap").isMap());
    }

    @Test
    public void judgeOneDateIsRestReturnsServiceResult() throws Exception {
        when(schedulingDateService.judgeOneDateIsRest(any(Long.class), any(Date.class))).thenReturn(true);

        mockMvc.perform(post("/scheduling/schedulingdate/judgeOneDateIsRest")
                        .contentType("application/json")
                        .content("{\"storeId\":88,\"date\":\"2024-05-01 00:00:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.isRest").value(true));
    }
}
