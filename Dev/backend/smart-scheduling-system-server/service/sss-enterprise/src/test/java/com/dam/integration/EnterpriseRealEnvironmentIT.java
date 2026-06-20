package com.dam.integration;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.dam.EnterpriseApplication;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 测试说明：真实环境集成测试，验证 HTTP、数据库和中间件等外部依赖能否协同工作。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = EnterpriseApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("real-it")
@Sql(scripts = {"/db/enterprise-schema.sql", "/db/enterprise-data.sql"})
public class EnterpriseRealEnvironmentIT {

    private String token;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Before
    public void setUpToken() {
        token = JwtUtil.createToken(1001L, "real-it-manager", 1L, 10L, 2);
        stringRedisTemplate.opsForValue().set(
                RedisConstant.AUTHORITY_PERMISSION + "real-it-manager",
                "[{\"authority\":\"bnt.store.list\"}]"
        );
    }

    @Test
    public void storeInfoReadsRealMySqlThroughHttpControllerServiceAndMapper() {
        Integer storeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM store WHERE id = 10 AND is_deleted = 0",
                Integer.class
        );
        assertEquals(Integer.valueOf(1), storeCount);

        ResponseEntity<String> response = restTemplate.exchange(
                "/enterprise/store/info/10",
                HttpMethod.GET,
                authEntity(),
                String.class
        );
        assertTrue(response.getStatusCode().is2xxSuccessful());

        JSONObject body = JSON.parseObject(response.getBody());
        JSONObject store = body.getJSONObject("store");
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        assertEquals(Long.valueOf(10L), store.getLong("id"));
        assertEquals("Test Store", store.getString("name"));
        assertEquals("test address", store.getString("address"));
    }

    @Test
    public void positionListUsesRealDatabaseAndRealRedisConnectionIsAvailable() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/enterprise/position/listAllSonPosition?storeId=10",
                HttpMethod.GET,
                authEntity(),
                String.class
        );
        assertTrue(response.getStatusCode().is2xxSuccessful());

        JSONObject body = JSON.parseObject(response.getBody());
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        assertEquals(2, body.getJSONArray("sonPositionList").size());

        stringRedisTemplate.opsForValue().set("sss:real-it:enterprise", "redis-ok");
        assertEquals("redis-ok", stringRedisTemplate.opsForValue().get("sss:real-it:enterprise"));
    }

    private HttpEntity<Void> authEntity() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("token", token);
        return new HttpEntity<>(headers);
    }
}
