package com.dam.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.model.entity.enterprise.FestivalEntity;
import com.dam.service.FestivalService;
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
public class FestivalControllerMockMvcTest {

    private FestivalService festivalService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        festivalService = mock(FestivalService.class);
        FestivalController controller = new FestivalController();
        ReflectionTestUtils.setField(controller, "festivalService", festivalService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listUsesStoreIdFromTokenAndReturnsPagedFestivals() throws Exception {
        // 场景法：节日列表必须按当前门店 token 做隔离，并返回分页结果。
        FestivalEntity festival = new FestivalEntity();
        festival.setId(1L);
        festival.setName("劳动节");
        when(festivalService.queryPage(anyMap(), any(QueryWrapper.class)))
                .thenReturn(new PageUtils(Collections.singletonList(festival), 1, 10, 1));

        mockMvc.perform(get("/enterprise/festival/list")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2))
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.totalCount").value(1))
                .andExpect(jsonPath("$.page.list[0].name").value("劳动节"));
    }

    @Test
    public void listAllHolidaysExpandsFestivalDateRange() throws Exception {
        // 白盒分支：控制器会对每个节日调用 correctionDate，补齐节日前后日期。
        FestivalEntity origin = new FestivalEntity();
        origin.setId(1L);
        origin.setName("春节");
        FestivalEntity correctedA = new FestivalEntity();
        correctedA.setName("春节-前");
        FestivalEntity correctedB = new FestivalEntity();
        correctedB.setName("春节-后");
        when(festivalService.list(any(QueryWrapper.class))).thenReturn(Collections.singletonList(origin));
        when(festivalService.correctionDate(eq(origin), eq(5), eq(5))).thenReturn(Arrays.asList(correctedA, correctedB));

        mockMvc.perform(get("/enterprise/festival/listAllHolidaysOfOneStore")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.festivalList.length()").value(2))
                .andExpect(jsonPath("$.festivalList[0].name").value("春节-前"));
    }

    @Test
    public void saveWritesStoreIdFromTokenBeforePersisting() throws Exception {
        // Mock 交互验证：新增节日时不能信任前端门店 id，应以 token 中门店为准。
        mockMvc.perform(post("/enterprise/festival/save")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2))
                        .contentType("application/json")
                        .content("{\"name\":\"端午节\",\"startDate\":1717977600000,\"endDate\":1718063999000,\"type\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<FestivalEntity> captor = ArgumentCaptor.forClass(FestivalEntity.class);
        verify(festivalService).save(captor.capture());
        assertEquals(Long.valueOf(88L), captor.getValue().getStoreId());
    }

    @Test
    public void addStatutoryHolidaysUsesStoreIdFromToken() throws Exception {
        // 场景法：一键添加法定节假日时，Service 接收当前门店 id。
        mockMvc.perform(post("/enterprise/festival/addStatutoryHolidays")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(festivalService).addStatutoryHolidays(88L);
    }

    @Test
    public void deleteBatchDelegatesIdsToService() throws Exception {
        // 边界值：批量删除覆盖多个节日 id 的数组传递。
        mockMvc.perform(post("/enterprise/festival/deleteBatch")
                        .contentType("application/json")
                        .content("[1,2]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(festivalService).removeByIds(Arrays.asList(1L, 2L));
    }
}
