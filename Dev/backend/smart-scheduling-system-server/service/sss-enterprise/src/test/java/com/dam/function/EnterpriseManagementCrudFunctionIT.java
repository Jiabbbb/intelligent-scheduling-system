package com.dam.function;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.dam.EnterpriseApplication;
import com.dam.constant.RedisConstant;
import com.dam.feign.SystemFeignService;
import com.dam.model.entity.system.UserEntity;
import com.dam.model.result.R;
import com.dam.utils.JwtUtil;
import com.dam.utils.vo.EnterpriseRegisterVo;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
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

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 测试说明：系统功能级后端测试，按真实业务流程验证接口、数据和权限链路。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = EnterpriseApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("real-it")
@Sql(scripts = {"/db/enterprise-schema.sql", "/db/enterprise-data.sql"})
public class EnterpriseManagementCrudFunctionIT {

    private String token;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @MockBean
    private SystemFeignService systemFeignService;

    @MockBean
    private RabbitTemplate rabbitTemplate;

    @Before
    public void setUp() {
        token = JwtUtil.createToken(1L, "admin", 1L, 10L, 0);
        stringRedisTemplate.opsForValue().set(
                RedisConstant.AUTHORITY_PERMISSION + "admin",
                "["
                        + "{\"authority\":\"bnt.enterprise.list\"},"
                        + "{\"authority\":\"bnt.enterprise.add\"},"
                        + "{\"authority\":\"bnt.enterprise.update\"},"
                        + "{\"authority\":\"bnt.enterprise.delete\"},"
                        + "{\"authority\":\"bnt.store.list\"},"
                        + "{\"authority\":\"bnt.store.add\"},"
                        + "{\"authority\":\"bnt.store.update\"},"
                        + "{\"authority\":\"bnt.store.delete\"}"
                        + "]"
        );

        UserEntity admin = new UserEntity();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setType(0);
        when(systemFeignService.getUserById(anyLong())).thenReturn(R.ok().addData("user", admin));
        when(systemFeignService.directSave(any(UserEntity.class))).thenReturn(R.ok());

        Map<Long, Long> enterpriseUserCountMap = new HashMap<>();
        enterpriseUserCountMap.put(1L, 2L);
        when(systemFeignService.getEnterpriseIdAndUserNumMap(anyList()))
                .thenReturn(R.ok().addData("enterpriseIdAndUserNumMap", enterpriseUserCountMap));
    }

    @Test
    public void enterpriseManagementSupportsListInfoMapCountAndCrud() {
        JSONObject countBody = assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/getAllEnterpriseNum",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertEquals(Integer.valueOf(1), countBody.getInteger("count"));

        JSONObject listBody = assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/list?page=1&limit=10",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertTrue(listBody.getJSONObject("page").getJSONArray("list").toJSONString().contains("Test Enterprise"));

        JSONObject voBody = assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/listEnterpriseVo?page=1&limit=10",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        JSONObject enterpriseVo = voBody.getJSONObject("page").getJSONArray("list").getJSONObject(0);
        assertEquals("Test Enterprise", enterpriseVo.getString("name"));
        assertEquals(Integer.valueOf(1), enterpriseVo.getInteger("storeNum"));
        assertEquals(Long.valueOf(2L), enterpriseVo.getLong("userNum"));

        JSONObject infoBody = assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/info/1",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertEquals("Test Enterprise", infoBody.getJSONObject("enterprise").getString("name"));

        JSONObject mapBody = assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/getEnterpriseMapByIdList",
                HttpMethod.POST,
                jsonEntity(Collections.singletonList(1L)),
                String.class
        ));
        assertTrue(mapBody.getJSONObject("idAndEnterpriseEntityMap").toJSONString().contains("Test Enterprise"));

        Map<String, Object> newEnterprise = new HashMap<>();
        newEnterprise.put("id", 30L);
        newEnterprise.put("name", "Created Enterprise");
        newEnterprise.put("detail", "created in function test");
        newEnterprise.put("logo", "created.png");
        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/save",
                HttpMethod.POST,
                jsonEntity(newEnterprise),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM enterprise WHERE id = 30 AND is_deleted = 0",
                Integer.class
        ));

        newEnterprise.put("name", "Updated Enterprise");
        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/update",
                HttpMethod.POST,
                jsonEntity(newEnterprise),
                String.class
        ));
        assertEquals("Updated Enterprise", jdbcTemplate.queryForObject(
                "SELECT name FROM enterprise WHERE id = 30",
                String.class
        ));

        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/deleteBatch",
                HttpMethod.POST,
                jsonEntity(new Long[]{30L}),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT is_deleted FROM enterprise WHERE id = 30",
                Integer.class
        ));
    }

    @Test
    public void storeAndPositionManagementSupportCreateUpdateAndDelete() {
        Map<String, Object> newStore = new HashMap<>();
        newStore.put("id", 20L);
        newStore.put("name", "Created Store");
        newStore.put("provinceId", 11L);
        newStore.put("cityId", 12L);
        newStore.put("regionId", 13L);
        newStore.put("address", "created address");
        newStore.put("size", 80.0);
        newStore.put("status", 0);
        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/store/save",
                HttpMethod.POST,
                jsonEntity(newStore),
                String.class
        ));
        assertEquals(Long.valueOf(1L), jdbcTemplate.queryForObject(
                "SELECT enterprise_id FROM store WHERE id = 20",
                Long.class
        ));

        newStore.put("name", "Updated Store");
        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/store/update",
                HttpMethod.POST,
                jsonEntity(newStore),
                String.class
        ));
        assertEquals("Updated Store", jdbcTemplate.queryForObject(
                "SELECT name FROM store WHERE id = 20",
                String.class
        ));

        Map<String, Object> newPosition = new HashMap<>();
        newPosition.put("id", 210L);
        newPosition.put("name", "Created Position");
        newPosition.put("description", "created position");
        newPosition.put("parentId", 0L);
        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/position/save",
                HttpMethod.POST,
                jsonEntity(newPosition),
                String.class
        ));
        assertEquals(Long.valueOf(10L), jdbcTemplate.queryForObject(
                "SELECT store_id FROM position WHERE id = 210",
                Long.class
        ));

        newPosition.put("name", "Updated Position");
        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/position/update",
                HttpMethod.POST,
                jsonEntity(newPosition),
                String.class
        ));
        assertEquals("Updated Position", jdbcTemplate.queryForObject(
                "SELECT name FROM position WHERE id = 210",
                String.class
        ));

        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/position/delete/210",
                HttpMethod.DELETE,
                authEntity(),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT is_deleted FROM position WHERE id = 210",
                Integer.class
        ));

        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/store/deleteBatch",
                HttpMethod.POST,
                jsonEntity(new Long[]{20L}),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT is_deleted FROM store WHERE id = 20",
                Integer.class
        ));
    }

    @Test
    public void enterpriseRegisterReviewUsesRedisAndClearsReviewedRecord() {
        EnterpriseRegisterVo pending = registerVo("reg-list", "Pending Enterprise");
        stringRedisTemplate.boundHashOps(RedisConstant.ENTERPRISE_REGISTER)
                .put(pending.getUuid(), JSON.toJSONString(pending));

        JSONObject listBody = assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/listAllEnterpriseRegisterVoFromRedis",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        JSONArray registerVoList = listBody.getJSONArray("registerVoList");
        assertEquals(1, registerVoList.size());
        assertEquals("Pending Enterprise", registerVoList.getJSONObject(0).getString("name"));

        EnterpriseRegisterVo pass = registerVo("reg-pass", "Pass Enterprise");
        stringRedisTemplate.boundHashOps(RedisConstant.ENTERPRISE_REGISTER)
                .put(pass.getUuid(), JSON.toJSONString(pass));
        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/passEnterpriseRegister",
                HttpMethod.POST,
                jsonEntity(pass),
                String.class
        ));
        assertFalse(stringRedisTemplate.boundHashOps(RedisConstant.ENTERPRISE_REGISTER).hasKey(pass.getUuid()));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM enterprise WHERE name = 'Pass Enterprise' AND is_deleted = 0",
                Integer.class
        ));

        EnterpriseRegisterVo reject = registerVo("reg-reject", "Reject Enterprise");
        reject.setRejectReason("invalid material");
        stringRedisTemplate.boundHashOps(RedisConstant.ENTERPRISE_REGISTER)
                .put(reject.getUuid(), JSON.toJSONString(reject));
        assertSuccessResponse(restTemplate.exchange(
                "/enterprise/enterprise/rejectEnterpriseRegister",
                HttpMethod.POST,
                jsonEntity(reject),
                String.class
        ));
        assertFalse(stringRedisTemplate.boundHashOps(RedisConstant.ENTERPRISE_REGISTER).hasKey(reject.getUuid()));
    }

    private EnterpriseRegisterVo registerVo(String uuid, String name) {
        EnterpriseRegisterVo vo = new EnterpriseRegisterVo();
        vo.setUuid(uuid);
        vo.setName(name);
        vo.setDetail(name + " detail");
        vo.setMail(uuid + "@example.com");
        vo.setCode("1234");
        vo.setLogo(name + ".png");
        return vo;
    }

    private HttpEntity<Void> authEntity() {
        return new HttpEntity<>(authHeaders());
    }

    private HttpEntity<Object> jsonEntity(Object body) {
        HttpHeaders headers = authHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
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
