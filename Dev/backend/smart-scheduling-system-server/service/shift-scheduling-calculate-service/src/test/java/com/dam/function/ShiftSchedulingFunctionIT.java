package com.dam.function;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.dam.ShiftSchedulingCalculateServerApplication;
import com.dam.constant.RedisConstant;
import com.dam.feign.EnterpriseFeignService;
import com.dam.feign.SystemFeignService;
import com.dam.model.entity.enterprise.PositionEntity;
import com.dam.utils.JwtUtil;
import com.dam.model.vo.system.UserInfoVo;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.when;

/**
 * 测试说明：系统功能级后端测试，按真实业务流程验证接口、数据和权限链路。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = ShiftSchedulingCalculateServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("real-it")
@Sql(scripts = {"/db/shift-mysql-schema.sql", "/db/shift-data.sql"})
public class ShiftSchedulingFunctionIT {

    private String token;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @MockBean
    private EnterpriseFeignService enterpriseFeignService;

    @MockBean
    private SystemFeignService systemFeignService;

    @Before
    public void setUpToken() {
        token = JwtUtil.createToken(1002L, "real-it-scheduler", 1L, 10L, 2);
        stringRedisTemplate.opsForValue().set(
                RedisConstant.AUTHORITY_PERMISSION + "real-it-scheduler",
                "[{\"authority\":\"bnt.task.list\"},{\"authority\":\"bnt.task.add\"},{\"authority\":\"bnt.task.delete\"},{\"authority\":\"bnt.shift.list\"}]"
        );

        PositionEntity cashier = new PositionEntity();
        cashier.setId(101L);
        cashier.setName("Cashier");
        UserInfoVo member = new UserInfoVo();
        member.setId(1001L);
        member.setName("Member Two");

        when(enterpriseFeignService.copySchedulingRule(anyLong()))
                .thenReturn(com.dam.model.result.R.ok().addData("ruleId", 9001L));
        when(enterpriseFeignService.listPositionListByPositionIdList(anyList()))
                .thenReturn(com.dam.model.result.R.ok().addData("positionEntityList", Collections.singletonList(cashier)));
        when(systemFeignService.listUserInfoVoByUserIds(anyList()))
                .thenReturn(com.dam.model.result.R.ok().addData("userInfoVoList", Collections.singletonList(member)));
        when(enterpriseFeignService.sendMesToUserList(anyMap()))
                .thenReturn(com.dam.model.result.R.ok());
    }

    @Test
    public void taskCountReturnsAllActiveSchedulingTasks() {
        Integer taskCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM scheduling_task WHERE is_deleted = 0 AND type = 0",
                Integer.class
        );
        assertEquals(Integer.valueOf(2), taskCount);

        ResponseEntity<String> response = restTemplate.exchange(
                "/scheduling/schedulingTask/getAllTaskNum",
                HttpMethod.GET,
                authEntity(),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        assertEquals(Integer.valueOf(2), body.getInteger("count"));
    }

    @Test
    public void taskInfoReturnsTaskDetailForExistingTask() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/scheduling/schedulingTask/info/3001",
                HttpMethod.GET,
                authEntity(),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONObject task = body.getJSONObject("schedulingTask");
        assertEquals(Long.valueOf(3001L), task.getLong("id"));
        assertEquals("April Task", task.getString("name"));
        assertEquals(Long.valueOf(10L), task.getLong("storeId"));
        assertEquals(Integer.valueOf(1), task.getInteger("isPublish"));
    }

    @Test
    public void taskListSaveUpdatePublishAndDeleteWorkThroughControllerServiceAndMapper() {
        ResponseEntity<String> listResponse = restTemplate.exchange(
                "/scheduling/schedulingTask/list?page=1&limit=10&taskName=Task",
                HttpMethod.GET,
                authEntity(),
                String.class
        );
        JSONObject listBody = assertSuccessResponse(listResponse);
        JSONArray taskList = listBody.getJSONObject("page").getJSONArray("list");
        assertEquals(2, taskList.size());
        assertTrue(taskList.toJSONString().contains("April Task"));

        Map<String, Object> newTask = new HashMap<>();
        newTask.put("id", 3100L);
        newTask.put("name", "Created Task");
        newTask.put("totalMinute", 0);
        newTask.put("totalAssignedMinute", 0);
        newTask.put("allocationRatio", 0);
        newTask.put("status", 0);
        newTask.put("duration", 30);
        newTask.put("intervalc", 1);
        newTask.put("datevolist", "[]");
        newTask.put("calculateTime", 0);
        newTask.put("startDate", "2026-06-01T00:00:00Z");
        newTask.put("endDate", "2026-06-07T00:00:00Z");
        newTask.put("stepOneAlg", "GOA");
        newTask.put("stepTwoAlg", "EASA");
        newTask.put("stepTwoAlgParam", "{}");
        newTask.put("type", 0);
        newTask.put("isPublish", 0);
        assertSuccessResponse(restTemplate.exchange(
                "/scheduling/schedulingTask/save",
                HttpMethod.POST,
                new HttpEntity<>(newTask, jsonHeaders()),
                String.class
        ));
        assertEquals(Long.valueOf(9001L), jdbcTemplate.queryForObject(
                "SELECT scheduling_rule_id FROM scheduling_task WHERE id = 3100",
                Long.class
        ));

        newTask.put("name", "Updated Task");
        assertSuccessResponse(restTemplate.exchange(
                "/scheduling/schedulingTask/update/1",
                HttpMethod.POST,
                new HttpEntity<>(newTask, jsonHeaders()),
                String.class
        ));
        assertEquals("Updated Task", jdbcTemplate.queryForObject(
                "SELECT name FROM scheduling_task WHERE id = 3100",
                String.class
        ));

        Map<String, Object> publish = new HashMap<>();
        publish.put("taskId", 3100L);
        publish.put("isPublish", 1);
        assertSuccessResponse(restTemplate.exchange(
                "/scheduling/schedulingTask/updateTaskPublishStatus",
                HttpMethod.POST,
                new HttpEntity<>(publish, jsonHeaders()),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT is_publish FROM scheduling_task WHERE id = 3100",
                Integer.class
        ));

        JSONObject otherTaskBody = assertSuccessResponse(restTemplate.exchange(
                "/scheduling/schedulingTask/listOtherTaskList?taskId=3100",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertTrue(otherTaskBody.getJSONArray("taskList").toJSONString().contains("April Task"));

        assertSuccessResponse(restTemplate.exchange(
                "/scheduling/schedulingTask/deleteBatch",
                HttpMethod.POST,
                new HttpEntity<>(new Long[]{3100L}, jsonHeaders()),
                String.class
        ));
        assertEquals(Integer.valueOf(0), jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM scheduling_task WHERE id = 3100",
                Integer.class
        ));
    }

    @Test
    public void ganttShiftQueryReturnsSingleUnassignedShiftForDate() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/scheduling/schedulingshift/listSchedulingShiftVoByDateId",
                HttpMethod.POST,
                new HttpEntity<>(shiftQuery(4002L, false), jsonHeaders()),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONArray shifts = body.getJSONArray("schedulingShiftVoList");
        assertEquals(1, shifts.size());
        assertEquals("5003", shifts.getJSONObject(0).getString("id"));
        assertEquals(Integer.valueOf(240), shifts.getJSONObject(0).getInteger("totalMinute"));

        JSONObject statistics = body.getJSONObject("ganttStatisticsVo");
        assertNotNull(statistics);
        assertEquals(Integer.valueOf(1), statistics.getInteger("totalShiftNum"));
        assertEquals(Long.valueOf(240L), statistics.getLong("totalShiftMinute"));
    }

    @Test
    public void ganttShiftQueryReturnsAssignedShiftWithStaffAndPositionNames() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/scheduling/schedulingshift/listSchedulingShiftVoByDateId",
                HttpMethod.POST,
                new HttpEntity<>(shiftQuery(4001L, false), jsonHeaders()),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONArray shifts = body.getJSONArray("schedulingShiftVoList");
        assertEquals(2, shifts.size());
        JSONObject assignedShift = shifts.getJSONObject(0);
        assertEquals("5001", assignedShift.getString("id"));
        assertTrue(assignedShift.getJSONArray("staffNameList").contains("Member Two"));
        assertTrue(assignedShift.getJSONArray("positionNameList").contains("Cashier"));
    }

    @Test
    public void ganttShiftQueryCanFilterUnassignedShifts() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/scheduling/schedulingshift/listSchedulingShiftVoByDateId",
                HttpMethod.POST,
                new HttpEntity<>(shiftQuery(4001L, true), jsonHeaders()),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONArray shifts = body.getJSONArray("schedulingShiftVoList");
        assertEquals(1, shifts.size());
        assertEquals("5002", shifts.getJSONObject(0).getString("id"));
        assertEquals(Integer.valueOf(240), shifts.getJSONObject(0).getInteger("totalMinute"));
    }

    @Test
    public void ganttShiftQueryReturnsEmptyListForMissingDate() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/scheduling/schedulingshift/listSchedulingShiftVoByDateId",
                HttpMethod.POST,
                new HttpEntity<>(shiftQuery(4999L, false), jsonHeaders()),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        assertEquals(0, body.getJSONArray("schedulingShiftVoList").size());
        assertEquals(Integer.valueOf(0), body.getJSONObject("ganttStatisticsVo").getInteger("totalShiftNum"));
    }

    @Test
    public void schedulingDateAndShiftUserFunctionalQueriesReturnExpectedRows() {
        Map<String, Object> condition = new HashMap<>();
        condition.put("day", "2026-5-1");
        condition.put("positionIdList", Collections.emptyList());
        condition.put("userIdList", Collections.emptyList());
        condition.put("taskId", 3001L);

        JSONObject dateBody = assertSuccessResponse(restTemplate.exchange(
                "/scheduling/schedulingdate/listDateByCondition",
                HttpMethod.POST,
                new HttpEntity<>(condition, jsonHeaders()),
                String.class
        ));
        JSONObject dateMap = dateBody.getJSONObject("dateEntityMap");
        assertNotNull(dateMap);
        assertTrue(dateMap.toJSONString().contains("4001"));

        Map<String, Object> restQuery = new HashMap<>();
        restQuery.put("date", "2026-05-02 00:00:00");
        restQuery.put("storeId", 10L);
        JSONObject restBody = assertSuccessResponse(restTemplate.exchange(
                "/scheduling/schedulingdate/judgeOneDateIsRest",
                HttpMethod.POST,
                new HttpEntity<>(restQuery, jsonHeaders()),
                String.class
        ));
        assertEquals(Boolean.FALSE, restBody.getBoolean("isRest"));

        Map<String, Object> workDate = new HashMap<>();
        workDate.put("date", "2026-05-02 00:00:00");
        workDate.put("storeId", 10L);
        JSONObject userByWorkDateBody = assertSuccessResponse(restTemplate.exchange(
                "/scheduling/shiftuser/listUserIdByWorkDate",
                HttpMethod.POST,
                new HttpEntity<>(workDate, jsonHeaders()),
                String.class
        ));
        assertTrue(userByWorkDateBody.getJSONArray("userIdList").toJSONString().contains("1001"));

        JSONObject staffWorkBody = assertSuccessResponse(restTemplate.exchange(
                "/scheduling/shiftuser/listStaffWorkDtoByWorkDate",
                HttpMethod.POST,
                new HttpEntity<>(workDate, jsonHeaders()),
                String.class
        ));
        assertTrue(staffWorkBody.getJSONArray("staffWorkDtoList").toJSONString().contains("5001"));

        Map<String, Object> busy = new HashMap<>();
        busy.put("shiftStartDate", "2026-05-02 10:00:00");
        busy.put("shiftEndDate", "2026-05-02 12:00:00");
        busy.put("storeId", 10L);
        JSONObject busyBody = assertSuccessResponse(restTemplate.exchange(
                "/scheduling/shiftuser/listUserIdListIsBusy",
                HttpMethod.POST,
                new HttpEntity<>(busy, jsonHeaders()),
                String.class
        ));
        assertTrue(busyBody.getJSONArray("userIdListIsBusy").toJSONString().contains("1001"));

        Map<String, Object> segment = new HashMap<>();
        segment.put("startDate", "2026-05-01");
        segment.put("endDate", "2026-05-04");
        segment.put("storeId", 10L);
        JSONObject segmentBody = assertSuccessResponse(restTemplate.exchange(
                "/scheduling/shiftuser/listUserIdByDateSegment",
                HttpMethod.POST,
                new HttpEntity<>(segment, jsonHeaders()),
                String.class
        ));
        assertTrue(segmentBody.getJSONArray("userIdList").toJSONString().contains("1001"));
    }

    private Map<String, Object> shiftQuery(Long dateId, boolean onlyUnassigned) {
        Map<String, Object> request = new HashMap<>();
        request.put("dateId", dateId);
        request.put("positionIdArr", Collections.emptyList());
        request.put("userIdList", Collections.emptyList());
        if (onlyUnassigned) {
            request.put("isSearchUnAssignedShifts", true);
        }
        return request;
    }

    private HttpEntity<Void> authEntity() {
        return new HttpEntity<>(authHeaders());
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = authHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("token", token);
        return headers;
    }

    private JSONObject assertSuccessResponse(ResponseEntity<String> response) {
        assertTrue(response.getStatusCode().is2xxSuccessful());
        JSONObject body = JSON.parseObject(response.getBody());
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        return body;
    }
}
