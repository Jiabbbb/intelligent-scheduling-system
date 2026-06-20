package com.dam.controller;

import com.dam.service.EnterpriseService;
import com.dam.service.EnterpriseStatisticsService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class EnterpriseStatisticsControllerMockMvcTest {

    private EnterpriseService enterpriseService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        enterpriseService = mock(EnterpriseService.class);
        EnterpriseStatisticsController controller = new EnterpriseStatisticsController();
        ReflectionTestUtils.setField(controller, "enterpriseService", enterpriseService);
        ReflectionTestUtils.setField(controller, "enterpriseStatisticsService", mock(EnterpriseStatisticsService.class));
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void getRegisterEnterpriseNumOfYearReturnsTwelveMonthSeries() throws Exception {
        // 场景法：年度企业注册统计应返回 12 个月名称和对应注册数量。
        when(enterpriseService.getRegisterEnterpriseNumOfYear(2024))
                .thenReturn(Arrays.asList(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L));

        mockMvc.perform(get("/enterprise/statistics/getRegisterEnterpriseNumOfYear")
                        .param("year", "2024"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.monthNameList.length()").value(12))
                .andExpect(jsonPath("$.registerEnterpriseNumList[11]").value(12));

        verify(enterpriseService).getRegisterEnterpriseNumOfYear(2024);
    }
}
