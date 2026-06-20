package com.dam.function;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.dam.SystemServerApplication;
import com.dam.constant.RedisConstant;
import com.dam.feign.EnterpriseFeignService;
import com.dam.feign.ShiftSchedulingCalculateFeignService;
import com.dam.model.entity.enterprise.EnterpriseEntity;
import com.dam.model.entity.enterprise.PositionEntity;
import com.dam.model.entity.enterprise.StoreEntity;
import com.dam.model.result.R;
import com.dam.utils.JwtUtil;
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

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
        classes = SystemServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("real-it")
@Sql(scripts = {"/db/system-schema.sql", "/db/system-data.sql"})
public class SystemManagementFunctionIT {

    private String adminToken;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @MockBean
    private EnterpriseFeignService enterpriseFeignService;

    @MockBean
    private ShiftSchedulingCalculateFeignService shiftSchedulingCalculateFeignService;

    @Before
    public void setUp() {
        adminToken = JwtUtil.createToken(1L, "admin", 1L, 10L, 0);
        stringRedisTemplate.opsForValue().set(
                RedisConstant.AUTHORITY_PERMISSION + "admin",
                "["
                        + "{\"authority\":\"bnt.user.list\"},"
                        + "{\"authority\":\"bnt.user.add\"},"
                        + "{\"authority\":\"bnt.user.update\"},"
                        + "{\"authority\":\"bnt.user.delete\"},"
                        + "{\"authority\":\"bnt.role.list\"},"
                        + "{\"authority\":\"bnt.role.add\"},"
                        + "{\"authority\":\"bnt.role.update\"},"
                        + "{\"authority\":\"bnt.role.delete\"},"
                        + "{\"authority\":\"bnt.role.assignAuth\"},"
                        + "{\"authority\":\"bnt.sysMenu.list\"},"
                        + "{\"authority\":\"bnt.sysMenu.add\"},"
                        + "{\"authority\":\"bnt.sysMenu.update\"},"
                        + "{\"authority\":\"bnt.sysMenu.delete\"},"
                        + "{\"authority\":\"bnt.sysMenu.doAssign\"},"
                        + "{\"authority\":\"bnt.loginLog.list\"},"
                        + "{\"authority\":\"bnt.loginLog.delete\"},"
                        + "{\"authority\":\"bnt.operLog.list\"},"
                        + "{\"authority\":\"bnt.operLog.delete\"}"
                        + "]"
        );

        EnterpriseEntity enterprise = new EnterpriseEntity();
        enterprise.setId(1L);
        enterprise.setName("Test Enterprise");
        enterprise.setDetail("enterprise for function test");

        StoreEntity store = new StoreEntity();
        store.setId(10L);
        store.setName("Test Store");
        store.setEnterpriseId(1L);

        PositionEntity position = new PositionEntity();
        position.setId(3001L);
        position.setName("Cashier");

        Map<Long, EnterpriseEntity> enterpriseMap = new HashMap<>();
        enterpriseMap.put(1L, enterprise);
        Map<Long, StoreEntity> storeMap = new HashMap<>();
        storeMap.put(10L, store);
        Map<Long, PositionEntity> positionMap = new HashMap<>();
        positionMap.put(3001L, position);

        when(enterpriseFeignService.getEnterpriseEntityById(anyLong()))
                .thenReturn(R.ok().addData("enterprise", enterprise));
        when(enterpriseFeignService.getStoreEntityById(anyLong()))
                .thenReturn(R.ok().addData("store", store));
        when(enterpriseFeignService.getEnterpriseMapByIdList(anyList()))
                .thenReturn(R.ok().addData("idAndEnterpriseEntityMap", enterpriseMap));
        when(enterpriseFeignService.getStoreMapByIdList(anyList()))
                .thenReturn(R.ok().addData("idAndStoreEntityMap", storeMap));
        when(enterpriseFeignService.getPositionMapByIdList(anyList()))
                .thenReturn(R.ok().addData("idAndPositionEntityMap", positionMap));
        when(enterpriseFeignService.getUserIdAndPositionIdMapByUserIdList(anyList()))
                .thenReturn(R.ok().addData("userIdAndPositionIdMap", Collections.emptyMap()));
        when(enterpriseFeignService.infoUserPositionByUserId(anyLong()))
                .thenReturn(R.ok().addData("userPosition", null));
        when(enterpriseFeignService.listUserIdList(anyList()))
                .thenReturn(Collections.emptyList());
        when(shiftSchedulingCalculateFeignService.listUserIdIsBusy(anyMap()))
                .thenReturn(R.ok().addData("userIdListIsBusy", Collections.emptyList()));
        when(shiftSchedulingCalculateFeignService.listUserIdByDateSegment(anyMap()))
                .thenReturn(R.ok().addData("userIdList", Collections.emptyList()));
    }

    @Test
    public void userManagementSupportsListInfoCreateUpdateStatusAndDelete() {
        ResponseEntity<String> listResponse = restTemplate.exchange(
                "/system/user/1/10",
                HttpMethod.POST,
                jsonEntity(Collections.emptyMap()),
                String.class
        );
        JSONObject listBody = assertSuccessResponse(listResponse);
        JSONArray users = listBody.getJSONObject("page").getJSONArray("list");
        assertEquals(1, users.size());
        assertEquals("enterprise_manager", users.getJSONObject(0).getString("username"));

        JSONObject infoBody = assertSuccessResponse(restTemplate.exchange(
                "/system/user/info/1001",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertEquals("member2", infoBody.getJSONObject("data").getString("username"));

        Map<String, Object> duplicateUser = new HashMap<>();
        duplicateUser.put("username", "member2");
        duplicateUser.put("password", "123456");
        duplicateUser.put("name", "Duplicate User");
        ResponseEntity<String> duplicateResponse = restTemplate.exchange(
                "/system/user/save",
                HttpMethod.POST,
                jsonEntity(duplicateUser),
                String.class
        );
        JSONObject duplicateBody = JSON.parseObject(duplicateResponse.getBody());
        assertFalse(Integer.valueOf(200).equals(duplicateBody.getInteger("code")));

        Map<String, Object> newUser = new HashMap<>();
        newUser.put("id", 1100L);
        newUser.put("username", "function_user");
        newUser.put("password", "123456");
        newUser.put("name", "Function User");
        newUser.put("mail", "function_user@example.com");
        newUser.put("enterpriseId", 1L);
        newUser.put("storeId", 10L);
        newUser.put("type", 10);
        newUser.put("status", 0);
        assertSuccessResponse(restTemplate.exchange(
                "/system/user/save",
                HttpMethod.POST,
                jsonEntity(newUser),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user WHERE id = 1100 AND username = 'function_user' AND is_deleted = 0",
                Integer.class
        ));

        assertSuccessResponse(restTemplate.exchange(
                "/system/user/updateStatus/1100/1",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT status FROM user WHERE id = 1100",
                Integer.class
        ));

        Map<String, Object> updateUser = new HashMap<>();
        updateUser.put("id", 1100L);
        updateUser.put("name", "Function User Updated");
        assertSuccessResponse(restTemplate.exchange(
                "/system/user/update",
                HttpMethod.POST,
                jsonEntity(updateUser),
                String.class
        ));
        assertEquals("Function User Updated", jdbcTemplate.queryForObject(
                "SELECT name FROM user WHERE id = 1100",
                String.class
        ));

        assertSuccessResponse(restTemplate.exchange(
                "/system/user/delete/1100",
                HttpMethod.DELETE,
                authEntity(),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT is_deleted FROM user WHERE id = 1100",
                Integer.class
        ));
    }

    @Test
    public void roleAndMenuManagementSupportsAssigningPermissions() {
        JSONObject roleListBody = assertSuccessResponse(restTemplate.exchange(
                "/system/role/list?page=1&limit=10",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertTrue(roleListBody.getJSONObject("page").getJSONArray("list").toJSONString().contains("System Role"));

        Map<String, Object> role = new HashMap<>();
        role.put("id", 1200L);
        role.put("name", "Created System Role");
        role.put("description", "created in function test");
        assertSuccessResponse(restTemplate.exchange(
                "/system/role/save",
                HttpMethod.POST,
                jsonEntity(role),
                String.class
        ));
        assertEquals(Integer.valueOf(0), jdbcTemplate.queryForObject(
                "SELECT type FROM role WHERE id = 1200",
                Integer.class
        ));

        role.put("name", "Updated System Role");
        assertSuccessResponse(restTemplate.exchange(
                "/system/role/update",
                HttpMethod.POST,
                jsonEntity(role),
                String.class
        ));
        assertEquals("Updated System Role", jdbcTemplate.queryForObject(
                "SELECT name FROM role WHERE id = 1200",
                String.class
        ));

        JSONObject assignRoleBody = assertSuccessResponse(restTemplate.exchange(
                "/system/role/toAssign/1004",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertTrue(assignRoleBody.getJSONObject("data").getJSONArray("userRoleIds").contains(1));

        Map<String, Object> assignRole = new HashMap<>();
        assignRole.put("userId", 1004L);
        assignRole.put("roleIdList", Collections.singletonList(1200L));
        assertSuccessResponse(restTemplate.exchange(
                "/system/role/doAssign",
                HttpMethod.POST,
                jsonEntity(assignRole),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_role WHERE user_id = 1004 AND role_id = 1200 AND is_deleted = 0",
                Integer.class
        ));

        JSONObject menuTreeBody = assertSuccessResponse(restTemplate.exchange(
                "/system/menu/findNodes",
                HttpMethod.POST,
                jsonEntity(Collections.emptyMap()),
                String.class
        ));
        assertTrue(menuTreeBody.getJSONArray("data").toJSONString().contains("System Root"));

        Map<String, Object> assignMenu = new HashMap<>();
        assignMenu.put("roleId", 1200L);
        assignMenu.put("menuIdList", Arrays.asList(200L, 201L, 202L));
        assertSuccessResponse(restTemplate.exchange(
                "/system/menu/doAssign",
                HttpMethod.POST,
                jsonEntity(assignMenu),
                String.class
        ));
        assertEquals(Integer.valueOf(3), jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM role_menu WHERE role_id = 1200 AND is_deleted = 0",
                Integer.class
        ));

        Map<String, Object> cacheAuthority = new HashMap<>();
        cacheAuthority.put("userId", 1004L);
        cacheAuthority.put("username", "enterprise_manager");
        assertSuccessResponse(restTemplate.exchange(
                "/system/menu/storeAuthoritiesToRedis",
                HttpMethod.POST,
                jsonEntity(cacheAuthority),
                String.class
        ));
        String authorities = stringRedisTemplate.opsForValue().get(RedisConstant.AUTHORITY_PERMISSION + "enterprise_manager");
        assertNotNull(authorities);
        assertTrue(authorities.contains("bnt.user.list"));
        assertTrue(authorities.contains("bnt.role.list"));
    }

    @Test
    public void logManagementSupportsListInfoAndBatchDelete() {
        JSONObject loginLogBody = assertSuccessResponse(restTemplate.exchange(
                "/system/loginLog/list?page=1&limit=10",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        String loginLogJson = loginLogBody.getJSONObject("page").getJSONArray("list").toJSONString();
        assertTrue(loginLogJson.contains("member2"));
        assertTrue(loginLogJson.contains("Test Enterprise"));
        assertTrue(loginLogJson.contains("Test Store"));

        JSONObject loginLogInfoBody = assertSuccessResponse(restTemplate.exchange(
                "/system/loginLog/info/500",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertEquals("member2", loginLogInfoBody.getJSONObject("loginLog").getString("username"));

        JSONObject operationLogBody = assertSuccessResponse(restTemplate.exchange(
                "/system/operationLog/list?page=1&limit=10",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        String operationLogJson = operationLogBody.getJSONObject("page").getJSONArray("list").toJSONString();
        assertTrue(operationLogJson.contains("User Management"));
        assertTrue(operationLogJson.contains("Test Enterprise"));
        assertTrue(operationLogJson.contains("Test Store"));

        JSONObject operationInfoBody = assertSuccessResponse(restTemplate.exchange(
                "/system/operationLog/info/600",
                HttpMethod.GET,
                authEntity(),
                String.class
        ));
        assertEquals("User Management", operationInfoBody.getJSONObject("operationLog").getString("title"));

        assertSuccessResponse(restTemplate.exchange(
                "/system/loginLog/deleteBatch",
                HttpMethod.POST,
                jsonEntity(new Long[]{500L}),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT is_deleted FROM login_log WHERE id = 500",
                Integer.class
        ));

        assertSuccessResponse(restTemplate.exchange(
                "/system/operationLog/deleteBatch",
                HttpMethod.POST,
                jsonEntity(new Long[]{600L}),
                String.class
        ));
        assertEquals(Integer.valueOf(1), jdbcTemplate.queryForObject(
                "SELECT is_deleted FROM operation_log WHERE id = 600",
                Integer.class
        ));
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
        headers.set("token", adminToken);
        return headers;
    }

    private JSONObject assertSuccessResponse(ResponseEntity<String> response) {
        assertTrue(response.getStatusCode().is2xxSuccessful());
        JSONObject body = JSON.parseObject(response.getBody());
        assertEquals(Integer.valueOf(200), body.getInteger("code"));
        return body;
    }
}
