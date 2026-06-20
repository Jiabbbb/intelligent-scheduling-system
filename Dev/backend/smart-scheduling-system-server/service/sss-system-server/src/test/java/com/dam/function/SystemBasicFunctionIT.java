package com.dam.function;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.dam.SystemServerApplication;
import com.dam.constant.RedisConstant;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.redisson.api.RBloomFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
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

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 测试说明：系统功能级后端测试，按真实业务流程验证接口、数据和权限链路。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = SystemServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("real-it")
@Sql(scripts = {"/db/system-schema.sql", "/db/system-data.sql"})
public class SystemBasicFunctionIT {

    private String token;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    @Qualifier("userRegisterCachePenetrationBloomFilter")
    private RBloomFilter<String> userRegisterCachePenetrationBloomFilter;

    @Before
    public void setUpToken() {
        token = JwtUtil.createToken(1001L, "member2", 1L, 10L, 10);
        stringRedisTemplate.opsForValue().set(
                RedisConstant.AUTHORITY_PERMISSION + "member2",
                "[{\"authority\":\"bnt.user.list\"},{\"authority\":\"bnt.menu.list\"}]"
        );
        userRegisterCachePenetrationBloomFilter.add("member2");
    }

    @Test
    public void verificationCodeInterfaceReturnsUuidAndImagePayload() {
        ResponseEntity<String> response = restTemplate.getForEntity(
                "/system/login/generateVerificationCode",
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        assertEquals(32, body.getString("uuid").length());
        assertNotNull(body.getString("image"));
        assertFalse(body.getString("image").isEmpty());
    }

    @Test
    public void usernameCheckDistinguishesExistingAndNewAccount() {
        JSONObject existing = assertSuccessResponse(restTemplate.getForEntity(
                "/system/login/usernameCheck/member2",
                String.class
        ));
        assertEquals(Boolean.TRUE, existing.getBoolean("isExist"));

        JSONObject missing = assertSuccessResponse(restTemplate.getForEntity(
                "/system/login/usernameCheck/member2_new",
                String.class
        ));
        assertEquals(Boolean.FALSE, missing.getBoolean("isExist"));
    }

    @Test
    public void getUserByTokenReturnsCurrentUserProfile() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/system/login/getUserByToken",
                HttpMethod.GET,
                authEntity(),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONObject user = body.getJSONObject("data");
        assertEquals(Long.valueOf(1001L), user.getLong("id"));
        assertEquals("member2", user.getString("username"));
        assertEquals("Member Two", user.getString("name"));
        assertEquals(Long.valueOf(10L), user.getLong("storeId"));
        assertEquals(Long.valueOf(1L), user.getLong("enterpriseId"));
    }

    @Test
    public void userListByStoreReturnsOnlyActiveUsersInThatStore() {
        Integer activeUserCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user WHERE store_id = 10 AND is_deleted = 0",
                Integer.class
        );
        assertEquals(Integer.valueOf(2), activeUserCount);

        ResponseEntity<String> response = restTemplate.exchange(
                "/system/user/listUserEntityByStoreId?storeId=10",
                HttpMethod.GET,
                authEntity(),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONArray userList = body.getJSONArray("userList");
        assertEquals(2, userList.size());

        Set<String> usernames = new HashSet<>();
        for (int i = 0; i < userList.size(); i++) {
            usernames.add(userList.getJSONObject(i).getString("username"));
        }
        assertTrue(usernames.contains("member2"));
        assertTrue(usernames.contains("assigned"));
        assertFalse(usernames.contains("deleted"));
    }

    @Test
    public void userListByEmptyStoreReturnsEmptyArray() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/system/user/listUserEntityByStoreId?storeId=999",
                HttpMethod.GET,
                authEntity(),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        assertEquals(0, body.getJSONArray("userList").size());
    }

    private HttpEntity<Void> authEntity() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("token", token);
        return new HttpEntity<>(headers);
    }

    private JSONObject assertSuccessResponse(ResponseEntity<String> response) {
        assertTrue(response.getStatusCode().is2xxSuccessful());
        JSONObject body = JSON.parseObject(response.getBody());
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        return body;
    }
}
