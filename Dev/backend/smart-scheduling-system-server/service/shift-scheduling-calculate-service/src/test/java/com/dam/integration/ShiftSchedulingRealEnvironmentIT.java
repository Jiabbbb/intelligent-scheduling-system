package com.dam.integration;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.dam.ShiftSchedulingCalculateServerApplication;
import com.dam.constant.RedisConstant;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 测试说明：真实环境集成测试，验证 HTTP、数据库和中间件等外部依赖能否协同工作。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = ShiftSchedulingCalculateServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("real-it")
@Sql(scripts = {"/db/shift-mysql-schema.sql", "/db/shift-data.sql"})
public class ShiftSchedulingRealEnvironmentIT {

    private String token;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Before
    public void setUpToken() {
        token = JwtUtil.createToken(1002L, "real-it-scheduler", 1L, 10L, 2);
        stringRedisTemplate.opsForValue().set(
                RedisConstant.AUTHORITY_PERMISSION + "real-it-scheduler",
                "[{\"authority\":\"bnt.task.list\"}]"
        );
    }

    @Test
    public void schedulingTaskCountUsesRealHttpSpringAndMySql() {
        Integer taskCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM scheduling_task WHERE is_deleted = 0",
                Integer.class
        );
        assertEquals(Integer.valueOf(2), taskCount);

        ResponseEntity<String> response = restTemplate.exchange(
                "/scheduling/schedulingTask/getAllTaskNum",
                HttpMethod.GET,
                authEntity(),
                String.class
        );
        assertTrue(response.getStatusCode().is2xxSuccessful());

        JSONObject body = JSON.parseObject(response.getBody());
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        assertEquals(Integer.valueOf(2), body.getInteger("count"));
    }

    @Test
    public void schedulingShiftGanttDataReadsRealRowsAndRedisConnectionIsAvailable() {
        Map<String, Object> request = new HashMap<>();
        request.put("dateId", 4002L);
        request.put("positionIdArr", Collections.emptyList());
        request.put("userIdList", Collections.emptyList());

        ResponseEntity<String> response = restTemplate.exchange(
                "/scheduling/schedulingshift/listSchedulingShiftVoByDateId",
                HttpMethod.POST,
                new HttpEntity<>(request, authHeaders()),
                String.class
        );
        assertTrue(response.getStatusCode().is2xxSuccessful());

        JSONObject body = JSON.parseObject(response.getBody());
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        assertEquals(1, body.getJSONArray("schedulingShiftVoList").size());
        assertEquals("5003", body.getJSONArray("schedulingShiftVoList").getJSONObject(0).getString("id"));

        stringRedisTemplate.opsForValue().set("sss:real-it:shift", "redis-ok");
        assertEquals("redis-ok", stringRedisTemplate.opsForValue().get("sss:real-it:shift"));
    }

    private HttpEntity<Void> authEntity() {
        return new HttpEntity<>(authHeaders());
    }

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("token", token);
        return headers;
    }
}
