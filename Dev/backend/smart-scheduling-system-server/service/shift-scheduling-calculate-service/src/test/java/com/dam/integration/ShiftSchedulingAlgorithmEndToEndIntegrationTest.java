package com.dam.integration;

import com.dam.IsolatedContainerTestConfig;
import com.dam.ShiftSchedulingCalculateServerApplication;
import com.dam.feign.EnterpriseFeignService;
import com.dam.feign.SystemFeignService;
import com.dam.model.dto.scheduling_calculate.Instance;
import com.dam.model.result.R;
import com.dam.model.vo.enterprise.SchedulingRuleVo;
import com.dam.model.vo.scheduling_calculate_service.DateVo;
import com.dam.model.vo.scheduling_calculate_service.PassengerFlowVo;
import com.dam.model.vo.scheduling_calculate_service.SchedulingCalculateVo;
import com.dam.model.vo.system.UserInfoVo;
import com.dam.service.ShiftSchedulingAlgorithmService;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;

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
public class ShiftSchedulingAlgorithmEndToEndIntegrationTest {

    @Autowired
    private ShiftSchedulingAlgorithmService algorithmService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private SystemFeignService systemFeignService;

    @MockBean
    private EnterpriseFeignService enterpriseFeignService;

    @MockBean
    private ServerEndpointExporter serverEndpointExporter;

    @Test
    public void algorithmServiceGeneratesScheduleAndPersistsResultTables() {
        SchedulingCalculateVo calculateVo = validCalculateVo();
        when(systemFeignService.listUserByStoreId(10L))
                .thenReturn(R.ok().addData("userInfoVoList", Arrays.asList(
                        userInfo(1001L),
                        userInfo(1002L),
                        userInfo(1005L)
                )));
        when(enterpriseFeignService.getSchedulingRuleVoById(9001L))
                .thenReturn(R.ok().addData("schedulingRuleVo", schedulingRule()));

        // 先复用单元测试已经覆盖的参数校验，再进入真实实例构建和算法落库链路。
        assertTrue(algorithmService.judgeWhetherSchedulingCalculateVoEffective(calculateVo));
        Instance instance = algorithmService.buildInstance(calculateVo, 10L);
        assertNotNull(instance);
        assertEquals(3, instance.getEmployees().length);

        algorithmService.caculate(calculateVo, instance, 10L, "integration-token", false);

        Integer status = jdbcTemplate.queryForObject(
                "select status from scheduling_task where id = ?",
                Integer.class,
                3002L);
        Integer generatedDateCount = jdbcTemplate.queryForObject(
                "select count(*) from scheduling_date where task_id = ? and cast(date as date) = date '2026-05-04'",
                Integer.class,
                3002L);
        Integer generatedShiftCount = jdbcTemplate.queryForObject(
                "select count(*) from scheduling_shift s join scheduling_date d on s.scheduling_date_id = d.id where d.task_id = ?",
                Integer.class,
                3002L);
        Integer generatedShiftUserCount = jdbcTemplate.queryForObject(
                "select count(*) from shift_user su join scheduling_shift s on su.shift_id = s.id " +
                        "join scheduling_date d on s.scheduling_date_id = d.id where d.task_id = ?",
                Integer.class,
                3002L);

        assertEquals(Integer.valueOf(2), status);
        assertEquals(Integer.valueOf(1), generatedDateCount);
        assertTrue(generatedShiftCount > 0);
        assertTrue(generatedShiftUserCount > 0);
    }

    private SchedulingCalculateVo validCalculateVo() {
        SchedulingCalculateVo vo = new SchedulingCalculateVo();
        vo.setTaskId(3002L);
        vo.setSchedulingRuleId(9001L);
        vo.setDuration(60);
        vo.setIntervalC(1);
        vo.setStepOneAlg("GOA");
        vo.setStepTwoAlg("[\"heuristic\",\"EASA\"]");
        vo.setStepTwoAlgParam("{}");
        vo.setDateVoList(Collections.singletonList(workDate()));
        return vo;
    }

    private DateVo workDate() {
        DateVo dateVo = new DateVo();
        dateVo.setDate("2026/5/4");
        dateVo.setIsNeedWork(true);

        PassengerFlowVo passengerFlowVo = new PassengerFlowVo();
        passengerFlowVo.setDate("2026/5/4");
        passengerFlowVo.setStartTime("09:00");
        passengerFlowVo.setEndTime("18:00");
        passengerFlowVo.setPassengerFlow(1.0D);

        dateVo.setPassengerFlowVoList(Collections.singletonList(passengerFlowVo));
        return dateVo;
    }

    private UserInfoVo userInfo(Long id) {
        UserInfoVo user = new UserInfoVo();
        user.setId(id);
        user.setName("algorithm-user-" + id);
        user.setPositionId(101L);
        user.setWorkDayPreferenceList(Arrays.asList(1, 2, 3, 4, 5, 6, 7));
        user.setWorkTimePreference("08:00~19:00");
        user.setShiftLengthPreferenceOneDay("08:00");
        user.setShiftLengthPreferenceOneWeek("40:00");
        return user;
    }

    private SchedulingRuleVo schedulingRule() {
        SchedulingRuleVo rule = new SchedulingRuleVo();
        rule.setId(9001L);
        rule.setStoreId(10L);
        rule.setStoreSize(new BigDecimal("10"));
        rule.setStoreWorkTimeFrame(workTimeFrameJson());
        rule.setMostWorkHourInOneDay(new BigDecimal("8"));
        rule.setMostWorkHourInOneWeek(new BigDecimal("40"));
        rule.setMinShiftMinute(60);
        rule.setMaxShiftMinute(480);
        rule.setRestMinute(0);
        rule.setMaximumContinuousWorkTime(new BigDecimal("8"));
        rule.setOpenStoreRule("{\"variableParam\":10.0,\"prepareMinute\":60,\"positionIdArr\":[101]}");
        rule.setCloseStoreRule("{\"variableParam1\":10.0,\"variableParam2\":0.0,\"closeMinute\":60,\"positionIdArr\":[101]}");
        rule.setNormalRule("{\"variableParam\":1.0,\"positionIdArr\":[101]}");
        rule.setNoPassengerRule("{\"staffNum\":1}");
        rule.setLunchTimeRule("{\"timeFrame\":[\"2024-01-01T03:00:00.000Z\",\"2024-01-01T06:00:00.000Z\"],\"needMinute\":60}");
        rule.setDinnerTimeRule("{\"timeFrame\":[\"2024-01-01T09:00:00.000Z\",\"2024-01-01T10:00:00.000Z\"],\"needMinute\":0}");
        return rule;
    }

    private String workTimeFrameJson() {
        String start = "\"2024-01-01T01:00:00.000Z\"";
        String end = "\"2024-01-01T10:00:00.000Z\"";
        String frame = "[" + start + "," + end + "]";
        return "{" +
                "\"Mon\":" + frame + "," +
                "\"Tue\":" + frame + "," +
                "\"Wed\":" + frame + "," +
                "\"Thur\":" + frame + "," +
                "\"Fri\":" + frame + "," +
                "\"Sat\":" + frame + "," +
                "\"Sun\":" + frame +
                "}";
    }
}
