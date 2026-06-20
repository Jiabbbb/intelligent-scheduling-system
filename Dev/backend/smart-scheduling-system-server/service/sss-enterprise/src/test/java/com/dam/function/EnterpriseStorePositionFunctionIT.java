package com.dam.function;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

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
public class EnterpriseStorePositionFunctionIT {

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
                "[{\"authority\":\"bnt.store.list\"},{\"authority\":\"bnt.position.list\"}]"
        );
    }

    @Test
    public void storePageReturnsStoreWithRegionNamesForAuthorizedUser() {
        Integer storeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM store WHERE enterprise_id = 1 AND is_deleted = 0",
                Integer.class
        );
        assertEquals(Integer.valueOf(1), storeCount);

        ResponseEntity<String> response = restTemplate.exchange(
                "/enterprise/store/list?page=1&limit=10",
                HttpMethod.GET,
                authEntity(),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONObject page = body.getJSONObject("page");
        assertEquals(Integer.valueOf(1), page.getInteger("totalCount"));

        JSONArray stores = page.getJSONArray("list");
        assertEquals(1, stores.size());
        JSONObject store = stores.getJSONObject(0);
        assertEquals(Long.valueOf(10L), store.getLong("id"));
        assertEquals("Test Store", store.getString("name"));
        assertEquals("test address", store.getString("address"));
        assertEquals("Test Province", store.getString("provinceName"));
        assertEquals("Test City", store.getString("cityName"));
        assertEquals("Test Region", store.getString("regionName"));
    }

    @Test
    public void storePageWithoutTokenReturnsPermissionResult() {
        ResponseEntity<String> response = restTemplate.getForEntity(
                "/enterprise/store/list?page=1&limit=10",
                String.class
        );

        assertTrue(response.getStatusCode().is2xxSuccessful());
        JSONObject body = JSON.parseObject(response.getBody());
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        assertNotNull(body.get("data"));
        assertTrue(body.get("data").toString().contains("PERMISSION")
                || body.get("data").toString().contains("201")
                || body.get("data").toString().contains("permission"));
    }

    @Test
    public void storeInfoReturnsDetailForExistingStore() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/enterprise/store/info/10",
                HttpMethod.GET,
                authEntity(),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONObject store = body.getJSONObject("store");
        assertEquals(Long.valueOf(10L), store.getLong("id"));
        assertEquals("Test Store", store.getString("name"));
        assertEquals(Long.valueOf(1L), store.getLong("enterpriseId"));
        assertEquals("test address", store.getString("address"));
    }

    @Test
    public void storeListByEnterpriseTokenReturnsCurrentEnterpriseStores() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/enterprise/store/listAllStoreByEnterpriseId",
                HttpMethod.GET,
                authEntity(),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONArray stores = body.getJSONArray("list");
        assertEquals(1, stores.size());
        assertEquals("Test Store", stores.getJSONObject(0).getString("name"));
    }

    @Test
    public void positionLeafListReturnsCashierAndGuide() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/enterprise/position/listAllSonPosition?storeId=10",
                HttpMethod.GET,
                authEntity(),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONArray positions = body.getJSONArray("sonPositionList");
        assertEquals(2, positions.size());

        Set<String> names = new HashSet<>();
        for (int i = 0; i < positions.size(); i++) {
            names.add(positions.getJSONObject(i).getString("name"));
        }
        assertTrue(names.contains("Cashier"));
        assertTrue(names.contains("Guide"));
    }

    @Test
    public void positionTreeSearchReturnsStorePositionTree() {
        Map<String, Object> request = new HashMap<>();

        ResponseEntity<String> response = restTemplate.exchange(
                "/enterprise/position/findNodes",
                HttpMethod.POST,
                new HttpEntity<>(request, jsonHeaders()),
                String.class
        );

        JSONObject body = assertSuccessResponse(response);
        JSONArray tree = body.getJSONArray("data");
        assertNotNull(tree);
        assertTrue(body.toJSONString().contains("Service Group"));
        assertTrue(body.toJSONString().contains("Cashier"));
        assertTrue(body.toJSONString().contains("Guide"));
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
