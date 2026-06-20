package com.dam.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.model.entity.shiftScheduling.SchedulingShiftEntity;
import com.dam.model.entity.shiftScheduling.ShiftUserEntity;
import com.dam.service.SchedulingShiftService;
import com.dam.service.ShiftUserService;
import com.dam.utils.JwtUtil;
import com.dam.utils.PageUtils;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;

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
public class ShiftUserControllerMockMvcTest {

    private ShiftUserService shiftUserService;
    private SchedulingShiftService shiftService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        shiftUserService = mock(ShiftUserService.class);
        shiftService = mock(SchedulingShiftService.class);
        ShiftUserController controller = new ShiftUserController();
        ReflectionTestUtils.setField(controller, "shiftUserService", shiftUserService);
        ReflectionTestUtils.setField(controller, "shiftService", shiftService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listReturnsPagedShiftUserData() throws Exception {
        // 正常等价类：班次员工关系列表应返回分页数据。
        ShiftUserEntity relation = new ShiftUserEntity();
        relation.setId(1L);
        relation.setUserId(7L);
        relation.setShiftId(100L);
        when(shiftUserService.queryPage(anyMap()))
                .thenReturn(new PageUtils(Collections.singletonList(relation), 1, 10, 1));

        mockMvc.perform(get("/scheduling/shiftuser/list")
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.list[0].userId").value("7"));
    }

    @Test
    public void listUserIdIsBusyParsesDateSegmentAndStoreId() throws Exception {
        // 场景法：查询繁忙员工时，控制器应解析开始/结束时间和门店 id。
        when(shiftUserService.listUserIdIsBusy(any(), any(), eq(88L)))
                .thenReturn(Arrays.asList(7L, 8L));

        mockMvc.perform(post("/scheduling/shiftuser/listUserIdListIsBusy")
                        .contentType("application/json")
                        .content("{\"shiftStartDate\":\"2024-05-01 09:00:00\",\"shiftEndDate\":\"2024-05-01 12:00:00\",\"storeId\":\"88\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.userIdListIsBusy[0]").value(7))
                .andExpect(jsonPath("$.userIdListIsBusy[1]").value(8));
    }

    @Test
    public void replaceOrAddMembersStripsCompositeShiftIdAndDelegatesToService() throws Exception {
        // 白盒分支：前端传来的 shiftId 可能带有 “|” 后缀，后端应截取真实班次 id。
        mockMvc.perform(post("/scheduling/shiftuser/replaceOrAddMembersForShift")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2))
                        .contentType("application/json")
                        .content("{\"shiftStartDate\":\"2024-05-01 09:00:00\",\"shiftEndDate\":\"2024-05-01 12:00:00\",\"appointType\":\"0\",\"shiftId\":\"61|ui-node\",\"userIdList\":[7,8]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(shiftUserService).replaceOrAddMembersForShift(any(), any(), eq(0), eq(Arrays.asList(7L, 8L)), eq(88L), eq(61L));
    }

    @Test
    public void listUserIdByDateSegmentUsesTaskSpecificServiceWhenTaskIdExists() throws Exception {
        // 判定表：带 taskId 时走指定任务查询分支。
        when(shiftUserService.listUserIdByDateSegmentAndTaskId(any(), any(), eq(88L), eq(10L)))
                .thenReturn(Collections.singletonList(7L));

        mockMvc.perform(post("/scheduling/shiftuser/listUserIdByDateSegment")
                        .contentType("application/json")
                        .content("{\"startDate\":\"2024-05-01\",\"endDate\":\"2024-05-07\",\"storeId\":\"88\",\"taskId\":\"10\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.userIdList[0]").value(7));
    }

    @Test
    public void listUserIdByDateSegmentUsesStoreWideServiceWhenTaskIdMissing() throws Exception {
        // 判定表：不带 taskId 时走门店日期段查询分支。
        when(shiftUserService.listUserIdByDateSegment(any(), any(), eq(88L)))
                .thenReturn(Collections.singletonList(9L));

        mockMvc.perform(post("/scheduling/shiftuser/listUserIdByDateSegment")
                        .contentType("application/json")
                        .content("{\"startDate\":\"2024-05-01\",\"endDate\":\"2024-05-07\",\"storeId\":\"88\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.userIdList[0]").value(9));
    }

    @Test
    public void listStaffWorkDtoByWorkDateGroupsShiftIdsByUser() throws Exception {
        // 白盒分支：同一员工多个班次需要合并为一个 StaffWorkDto。
        ShiftUserEntity first = new ShiftUserEntity();
        first.setUserId(7L);
        first.setShiftId(100L);
        ShiftUserEntity second = new ShiftUserEntity();
        second.setUserId(7L);
        second.setShiftId(101L);
        SchedulingShiftEntity shift = new SchedulingShiftEntity();
        shift.setId(100L);
        when(shiftUserService.listStaffWorkDtoByWorkDate(any(), eq(88L)))
                .thenReturn(Arrays.asList(first, second));
        when(shiftService.list(any(QueryWrapper.class))).thenReturn(Collections.singletonList(shift));

        mockMvc.perform(post("/scheduling/shiftuser/listStaffWorkDtoByWorkDate")
                        .contentType("application/json")
                        .content("{\"date\":\"2024-05-01 00:00:00\",\"storeId\":\"88\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.staffWorkDtoList.length()").value(1))
                .andExpect(jsonPath("$.staffWorkDtoList[0].userId").value("7"))
                .andExpect(jsonPath("$.staffWorkDtoList[0].shiftEntityList.length()").value(1));
    }
}
