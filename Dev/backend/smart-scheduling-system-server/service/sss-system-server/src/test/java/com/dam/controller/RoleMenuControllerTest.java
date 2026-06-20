package com.dam.controller;

import com.alibaba.fastjson.JSON;
import com.dam.constant.RedisConstant;
import com.dam.exception.SSSException;
import com.dam.model.entity.system.MenuEntity;
import com.dam.model.entity.system.RoleEntity;
import com.dam.model.entity.system.UserEntity;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.service.MenuService;
import com.dam.service.RoleService;
import com.dam.service.UserService;
import com.dam.utils.JwtUtil;
import com.dam.utils.vo.AssginMenuVo;
import com.dam.utils.vo.AssginRoleVo;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 角色、菜单和权限缓存相关 Controller 的单元测试。
 *
 * <p>调用逻辑：MockMvc 模拟角色/菜单接口请求
 * -> RoleController 或 MenuController 解析 token、请求体和路径参数
 * -> 调用 mock RoleService/MenuService/UserService/Redis
 * -> 断言返回 JSON，或 verify 检查角色绑定、菜单绑定、权限缓存写入是否发生。</p>
 *
 * <p>这里不查真实角色表、菜单表，也不连接真实 Redis。
 * 测试重点是 Controller 对权限管理流程的参数转发和异常返回。</p>
 */
@RunWith(MockitoJUnitRunner.class)
public class RoleMenuControllerTest {

    // 角色业务逻辑 Mock，用来验证角色保存、分配、分页等调用。
    @Mock
    private RoleService roleService;
    // 用户服务 Mock，用来提供当前用户类型等上下文。
    @Mock
    private UserService userService;
    // 菜单服务 Mock，用来验证菜单树、菜单分配和按钮权限列表。
    @Mock
    private MenuService menuService;
    // Redis Mock，用来验证权限列表是否写入缓存。
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private MockMvc roleMockMvc;
    private MockMvc menuMockMvc;

    @Before
    public void setUp() {
        // 分别构建 RoleController 和 MenuController 的 standalone MockMvc。
        RoleController roleController = new RoleController();
        ReflectionTestUtils.setField(roleController, "roleService", roleService);
        ReflectionTestUtils.setField(roleController, "userService", userService);
        roleMockMvc = MockMvcBuilders.standaloneSetup(roleController).build();

        MenuController menuController = new MenuController();
        ReflectionTestUtils.setField(menuController, "menuService", menuService);
        ReflectionTestUtils.setField(menuController, "userService", userService);
        ReflectionTestUtils.setField(menuController, "redisTemplate", redisTemplate);
        menuMockMvc = MockMvcBuilders.standaloneSetup(menuController).build();
    }

    @Test
    public void roleSaveShouldReturnBusinessErrorWhenServiceThrows() throws Exception {
        // 模拟 Service 抛出业务异常，验证 Controller 会把异常转换成统一失败响应。
        String token = JwtUtil.createToken(6L, "member6", 100L, 200L, 1);
        RoleEntity role = new RoleEntity();
        role.setName("企业管理员");
        doThrow(new SSSException(ResultCodeEnum.FAIL.getCode(), "角色已存在"))
                .when(roleService).saveRole(any(RoleEntity.class), eq(6L), eq("100"), eq("200"));

        roleMockMvc.perform(post("/system/role/save")
                        .header("token", token)
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.FAIL.getCode())))
                .andExpect(jsonPath("$.message", is("角色已存在")));
    }

    @Test
    public void roleDoAssignShouldDelegateRoleBinding() throws Exception {
        // 角色分配接口只负责解析请求体并委托给 roleService.doAssign。
        AssginRoleVo assginRoleVo = new AssginRoleVo();
        assginRoleVo.setUserId(66L);
        assginRoleVo.setRoleIdList(Arrays.asList(1L, 2L));

        roleMockMvc.perform(post("/system/role/doAssign")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(assginRoleVo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        verify(roleService).doAssign(any(AssginRoleVo.class));
    }

    @Test
    public void roleToAssignShouldUseUserIdFromToken() throws Exception {
        // 查询用户可分配角色时，Controller 需要从 token 中解析当前操作人 userId。
        String token = JwtUtil.createToken(18L, "assigner", 100L, 200L, 0);
        Map<String, Object> roleMap = new HashMap<>();
        roleMap.put("assignRoleList", Collections.singletonList("系统管理员"));
        when(roleService.getRolesByUserId(18L, 66L)).thenReturn(roleMap);

        roleMockMvc.perform(get("/system/role/toAssign/66").header("token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())))
                .andExpect(jsonPath("$.data.assignRoleList[0]", is("系统管理员")));
    }

    @Test
    public void menuToAssignShouldReturnMenusForRole() throws Exception {
        String token = JwtUtil.createToken(6L, "member6", 100L, 200L, 1);
        MenuEntity menuEntity = new MenuEntity();
        menuEntity.setId(99L);
        menuEntity.setName("用户管理");
        when(menuService.findSysMenuByRoleId(7L, 6L)).thenReturn(Collections.singletonList(menuEntity));

        menuMockMvc.perform(get("/system/menu/toAssign/7").header("token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())))
                .andExpect(jsonPath("$.data[0].name", is("用户管理")));
    }

    @Test
    public void menuDoAssignShouldDelegateMenuBinding() throws Exception {
        AssginMenuVo assginMenuVo = new AssginMenuVo();
        assginMenuVo.setRoleId(7L);
        assginMenuVo.setMenuIdList(Arrays.asList(10L, 11L));

        menuMockMvc.perform(post("/system/menu/doAssign")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(assginMenuVo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        verify(menuService).doAssign(any(AssginMenuVo.class));
    }

    @Test
    public void storeAuthoritiesToRedisShouldPersistPermissionList() throws Exception {
        // 权限缓存接口：Controller 查询按钮权限列表后，写入 Redis，供后续鉴权使用。
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(menuService.getUserButtonList(6L)).thenReturn(Arrays.asList("bnt.user.list", "bnt.role.list"));

        Map<String, Object> request = new HashMap<>();
        request.put("userId", 6L);
        request.put("username", "member6");

        menuMockMvc.perform(post("/system/menu/storeAuthoritiesToRedis")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        // 捕获写入 Redis 的 JSON 字符串，确认包含两个按钮权限。
        ArgumentCaptor<String> valueCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(eq(RedisConstant.AUTHORITY_PERMISSION + "member6"), valueCaptor.capture(), eq(15L), eq(java.util.concurrent.TimeUnit.DAYS));
        assertTrue(valueCaptor.getValue().contains("bnt.user.list"));
        assertTrue(valueCaptor.getValue().contains("bnt.role.list"));
    }

    @Test
    public void roleListShouldQueryCurrentUserScopedRoles() throws Exception {
        String token = JwtUtil.createToken(6L, "system-admin", 100L, 200L, 0);
        UserEntity user = new UserEntity();
        user.setType(0);
        when(userService.getById(6L)).thenReturn(user);
        when(roleService.queryPage(any(), any())).thenReturn(new com.dam.utils.PageUtils(Collections.singletonList(new RoleEntity()), 1, 10, 1));

        roleMockMvc.perform(get("/system/role/list").header("token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        verify(roleService).queryPage(any(), any());
    }
}
