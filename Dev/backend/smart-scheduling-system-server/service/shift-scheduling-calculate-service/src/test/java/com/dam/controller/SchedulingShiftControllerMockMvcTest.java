package com.dam.controller;

import com.dam.model.entity.shiftScheduling.SchedulingShiftEntity;
import com.dam.model.vo.shiftScheduling.GanttShiftVo;
import com.dam.model.vo.shiftScheduling.GanttStatisticsVo;
import com.dam.model.vo.shiftScheduling.WeekViewVo;
import com.dam.service.SchedulingShiftService;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.text.SimpleDateFormat;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class SchedulingShiftControllerMockMvcTest {

    private SchedulingShiftService schedulingShiftService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        schedulingShiftService = mock(SchedulingShiftService.class);
        SchedulingShiftController controller = new SchedulingShiftController();
        ReflectionTestUtils.setField(controller, "schedulingShiftService", schedulingShiftService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listSchedulingShiftVoByDateIdReturnsShiftListAndStatistics() throws Exception {
        GanttShiftVo shiftVo = new GanttShiftVo();
        GanttStatisticsVo statisticsVo = new GanttStatisticsVo();
        statisticsVo.setTotalShiftNum(1);
        when(schedulingShiftService.listSchedulingShiftVoByDateId(eq(50L), anyList(), anyList(), eq(true)))
                .thenReturn(Collections.singletonList(shiftVo));
        when(schedulingShiftService.getGanttStatisticsVo(anyList())).thenReturn(statisticsVo);

        mockMvc.perform(post("/scheduling/schedulingshift/listSchedulingShiftVoByDateId")
                        .contentType("application/json")
                        .content("{\"dateId\":50,\"positionIdArr\":[3],\"userIdList\":[9],\"isSearchUnAssignedShifts\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.schedulingShiftVoList").isArray())
                .andExpect(jsonPath("$.ganttStatisticsVo.totalShiftNum").value(1));
    }

    @Test
    public void saveDelegatesSchedulingShiftToService() throws Exception {
        mockMvc.perform(post("/scheduling/schedulingshift/save")
                        .contentType("application/json")
                        .content("{\"id\":61,\"dateId\":50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<SchedulingShiftEntity> captor = ArgumentCaptor.forClass(SchedulingShiftEntity.class);
        verify(schedulingShiftService).save(captor.capture());
        assertEquals(Long.valueOf(61L), captor.getValue().getId());
    }

    @Test
    public void getWeekViewDataUsesStoreIdFromTokenAndReturnsWeekView() throws Exception {
        WeekViewVo weekViewVo = new WeekViewVo(true, null, null);
        when(schedulingShiftService.listWeekViewShiftVoBetweenStartDateAndEndDate(
                any(), any(), eq(1), eq(7), eq(88L), eq(10L), any())).thenReturn(weekViewVo);

        mockMvc.perform(post("/scheduling/schedulingshift/getWeekViewData")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2))
                        .contentType("application/json")
                        .content("{\"startDate\":\"2024-05-01\",\"endDate\":\"2024-05-07\",\"realStartIndex\":\"1\",\"realEndIndex\":\"7\",\"taskId\":\"10\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.isExist").value(true));
    }

    @Test
    public void getWeekShiftListOfUserBuildsClassTimeFromServiceShifts() throws Exception {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        SchedulingShiftEntity shift = new SchedulingShiftEntity();
        shift.setStartDate(sdf.parse("2024-05-01 09:30:00"));
        shift.setEndDate(sdf.parse("2024-05-01 11:00:00"));
        when(schedulingShiftService.getWeekShiftListOfUser(any(), any(), eq(1L)))
                .thenReturn(Collections.singletonList(Collections.singletonList(shift)));

        mockMvc.perform(get("/scheduling/schedulingshift/getWeekShiftListOfUser")
                        .header("token", JwtUtil.createToken(1L, "staff", 7L, 88L, 3))
                        .param("startDateStr", "2024-05-01")
                        .param("endDateStr", "2024-05-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.classTime[0].task[0].timeStart").value("09:30"))
                .andExpect(jsonPath("$.earliestStartTime").value("09:00"))
                .andExpect(jsonPath("$.latestEndTime").value("11:00"));
    }
}
