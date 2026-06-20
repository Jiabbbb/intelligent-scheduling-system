package com.dam.integration;

import com.dam.IsolatedContainerTestConfig;
import com.dam.ShiftSchedulingCalculateServerApplication;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/**
 * 测试说明：集成测试，验证 Controller、Service、Mapper 或外部组件组合后是否仍能按预期工作。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = {ShiftSchedulingCalculateServerApplication.class, IsolatedContainerTestConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@ActiveProfiles("test")
@Sql(scripts = {"/db/shift-schema.sql", "/db/shift-data.sql"})
public class ShiftSchedulingWebLayerIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockBean
    private ServerEndpointExporter serverEndpointExporter;

    private MockMvc mockMvc;

    @Before
    public void setUp() {
        mockMvc = webAppContextSetup(webApplicationContext).build();
    }

    @Test
    public void schedulingTaskControllerCountsRealTaskRows() throws Exception {
        mockMvc.perform(get("/scheduling/schedulingTask/getAllTaskNum"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.count").value(2));
    }

    @Test
    public void schedulingShiftControllerReadsShiftInfoFromMapper() throws Exception {
        mockMvc.perform(get("/scheduling/schedulingshift/info/5001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.schedulingShift.id").value(5001))
                .andExpect(jsonPath("$.schedulingShift.totalMinute").value(240))
                .andExpect(jsonPath("$.schedulingShift.schedulingDateId").value(4001));
    }

    @Test
    public void schedulingShiftControllerBuildsGanttDataForUnassignedDate() throws Exception {
        mockMvc.perform(post("/scheduling/schedulingshift/listSchedulingShiftVoByDateId")
                        .contentType("application/json")
                        .content("{\"dateId\":4002,\"positionIdArr\":[],\"userIdList\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.schedulingShiftVoList.length()").value(1))
                .andExpect(jsonPath("$.schedulingShiftVoList[0].id").value("5003"))
                .andExpect(jsonPath("$.ganttStatisticsVo").exists());
    }
}
