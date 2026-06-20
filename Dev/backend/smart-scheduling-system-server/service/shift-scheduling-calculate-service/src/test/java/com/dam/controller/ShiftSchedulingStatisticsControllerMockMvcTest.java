package com.dam.controller;

import com.alibaba.fastjson2.TypeReference;
import com.dam.StringRedisTemplateProxy;
import com.dam.core.CacheLoader;
import com.dam.model.vo.statistics.enterpriseManager.StatisticsVo;
import com.dam.model.vo.statistics.storeManager.MonthLunchNumAndDinnerNumVo;
import com.dam.service.ShiftSchedulingStatisticsService;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class ShiftSchedulingStatisticsControllerMockMvcTest {

    private ShiftSchedulingStatisticsService statisticsService;
    private StringRedisTemplateProxy distributedCache;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        statisticsService = mock(ShiftSchedulingStatisticsService.class);
        distributedCache = mock(StringRedisTemplateProxy.class);
        ShiftSchedulingStatisticsController controller = new ShiftSchedulingStatisticsController();
        ReflectionTestUtils.setField(controller, "shiftSchedulingStatisticsService", statisticsService);
        ReflectionTestUtils.setField(controller, "distributedCache", distributedCache);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void getStatisticsVoByStoreIdReturnsCachedStatistics() throws Exception {
        // 场景法：门店统计接口经过分布式缓存包装后，仍应返回统计对象。
        StatisticsVo statisticsVo = new StatisticsVo();
        statisticsVo.setTotalTaskInMonth(3L);
        when(distributedCache.safeGet(anyString(), any(TypeReference.class), any(CacheLoader.class), anyLong(), any(TimeUnit.class)))
                .thenReturn(statisticsVo);

        mockMvc.perform(get("/scheduling/statistics/getStatisticsVoByStoreId")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.statisticsVo.totalTaskInMonth").value("3"));
    }

    @Test
    public void getMonthTotalLunchNumAndDinnerNumShouldReturnLunchAndDinnerLists() throws Exception {
        // 缺陷暴露用例：当前实现把午餐数量误放入 averageStaffWorkTimeList，导致 totalLunchNumList 返回 null。
        when(distributedCache.safeGet(anyString(), any(TypeReference.class), any(CacheLoader.class), anyLong(), any(TimeUnit.class)))
                .thenAnswer(invocation -> ((CacheLoader<?>) invocation.getArgument(2)).load());
        when(statisticsService.getMonthTotalLunchNumAndDinnerNum(2024, 88L))
                .thenReturn(Arrays.asList(
                        new MonthLunchNumAndDinnerNumVo("一月", 12L, 18L),
                        new MonthLunchNumAndDinnerNumVo("二月", 10L, 16L)
                ));

        mockMvc.perform(get("/scheduling/statistics/getMonthTotalLunchNumAndDinnerNum")
                        .header("token", JwtUtil.createToken(1L, "manager", 7L, 88L, 2))
                        .param("year", "2024"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.monthNameList[0]").value("一月"))
                .andExpect(jsonPath("$.totalLunchNumList[0]").value("12"))
                .andExpect(jsonPath("$.totalDinnerNumList[0]").value("18"));
    }
}
