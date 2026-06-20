package com.dam.controller;

import com.alibaba.fastjson.JSON;
import com.dam.feign.ShiftSchedulingCalculateFeignService;
import com.dam.model.entity.system.UserEntity;
import com.dam.model.entity.system.UserRoleEntity;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.model.vo.system.UserInfoVo;
import com.dam.service.UserRoleService;
import com.dam.service.UserService;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * UserController 的 Controller 单元测试。
 *
 * <p>调用逻辑：MockMvc 模拟用户接口请求
 * -> UserController 执行用户名查重、密码加密、默认头像、角色关系等 Controller 逻辑
 * -> 调用 mock UserService/UserRoleService/Feign
 * -> 通过 jsonPath、verify、ArgumentCaptor 验证返回值和传给 Service 的对象。</p>
 *
 * <p>这里不查真实用户表，UserService 的行为由 Mockito 指定。
 * 因此测试重点是 Controller 是否正确处理请求参数和组装保存对象。</p>
 */
@RunWith(MockitoJUnitRunner.class)
public class UserControllerTest {

    // 用户相关业务服务是 Mock，避免访问真实数据库。
    @Mock
    private UserService userService;
    // 用户角色关系服务是 Mock，用来验证 directSave 是否补默认角色。
    @Mock
    private UserRoleService userRoleService;
    // 排班服务 Feign 是 Mock，用来隔离跨服务调用。
    @Mock
    private ShiftSchedulingCalculateFeignService shiftSchedulingCalculateFeignService;

    private MockMvc mockMvc;

    @Before
    public void setUp() {
        // UserController 原代码使用字段注入，测试中通过 ReflectionTestUtils 塞入 Mock 依赖。
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "userRoleService", userRoleService);
        ReflectionTestUtils.setField(controller, "shiftSchedulingCalculateFeignService", shiftSchedulingCalculateFeignService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void saveShouldRejectDuplicateUsername() throws Exception {
        // 用户名重复分支：mock count 返回 1，表示数据库中已有同名用户。
        UserEntity user = buildUser("member6", "123456");
        when(userService.count(any())).thenReturn(1L);

        mockMvc.perform(post("/system/user/save")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.FAIL.getCode())))
                .andExpect(jsonPath("$.message", is("该用户名已经存在，请更换用户名")));

        // 重复用户名时不应继续调用 save。
        verify(userService, never()).save(any(UserEntity.class));
    }

    @Test
    public void saveShouldEncryptPasswordAndFillDefaultAvatar() throws Exception {
        // 新用户保存分支：mock count 返回 0，表示用户名可用。
        UserEntity user = buildUser("fresh-user", "123456");
        when(userService.count(any())).thenReturn(0L);

        mockMvc.perform(post("/system/user/save")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        // 捕获传给 Service 的 UserEntity，验证 Controller 已完成密码加密和默认头像填充。
        ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userService).save(userCaptor.capture());
        UserEntity saved = userCaptor.getValue();
        assertNotEquals("123456", saved.getPassword());
        assertTrue(saved.getAvatar().contains("头像.png"));
    }

    @Test
    public void directSaveShouldCreateDefaultRoleRelation() throws Exception {
        // directSave 除了保存用户，还应该给新用户绑定默认门店角色 roleId=3。
        UserEntity user = buildUser("direct-user", "123456");
        user.setId(66L);

        mockMvc.perform(post("/system/user/directSave")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        verify(userService).save(any(UserEntity.class));
        ArgumentCaptor<UserRoleEntity> roleCaptor = ArgumentCaptor.forClass(UserRoleEntity.class);
        verify(userRoleService).save(roleCaptor.capture());
        assertEquals(Long.valueOf(66L), roleCaptor.getValue().getUserId());
        assertEquals(Long.valueOf(3L), roleCaptor.getValue().getRoleId());
    }

    @Test
    public void updateStatusShouldDelegateToService() throws Exception {
        mockMvc.perform(get("/system/user/updateStatus/88/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        verify(userService).updateStatus("88", 1);
    }

    @Test
    public void getUserInfoVoByTokenShouldReturnBuiltUserInfo() throws Exception {
        // token 中包含 username，Controller 应先解析 token，再查询用户并组装 UserInfoVo。
        String token = com.dam.utils.JwtUtil.createToken(6L, "member6", 100L, 200L, 1);
        UserEntity user = buildUser("member6", "123456");
        UserInfoVo userInfoVo = new UserInfoVo();
        userInfoVo.setId(6L);
        userInfoVo.setUsername("member6");

        when(userService.getUserInfoByUsername("member6")).thenReturn(user);
        when(userService.buildUserInfoVo(user)).thenReturn(userInfoVo);

        mockMvc.perform(get("/system/user/getUserInfoVoByToken").header("token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())))
                .andExpect(jsonPath("$.userInfoVo.username", is("member6")));
    }

    private UserEntity buildUser(String username, String password) {
        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setPassword(password);
        user.setName("成员6");
        user.setMail(username + "@example.com");
        user.setType(1);
        user.setStatus(0);
        return user;
    }
}
