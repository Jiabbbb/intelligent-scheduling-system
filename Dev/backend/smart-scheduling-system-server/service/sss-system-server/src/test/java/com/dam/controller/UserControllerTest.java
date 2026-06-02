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

@RunWith(MockitoJUnitRunner.class)
public class UserControllerTest {

    @Mock
    private UserService userService;
    @Mock
    private UserRoleService userRoleService;
    @Mock
    private ShiftSchedulingCalculateFeignService shiftSchedulingCalculateFeignService;

    private MockMvc mockMvc;

    @Before
    public void setUp() {
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "userRoleService", userRoleService);
        ReflectionTestUtils.setField(controller, "shiftSchedulingCalculateFeignService", shiftSchedulingCalculateFeignService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void saveShouldRejectDuplicateUsername() throws Exception {
        UserEntity user = buildUser("member6", "123456");
        when(userService.count(any())).thenReturn(1L);

        mockMvc.perform(post("/system/user/save")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.FAIL.getCode())))
                .andExpect(jsonPath("$.message", is("该用户名已经存在，请更换用户名")));

        verify(userService, never()).save(any(UserEntity.class));
    }

    @Test
    public void saveShouldEncryptPasswordAndFillDefaultAvatar() throws Exception {
        UserEntity user = buildUser("fresh-user", "123456");
        when(userService.count(any())).thenReturn(0L);

        mockMvc.perform(post("/system/user/save")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userService).save(userCaptor.capture());
        UserEntity saved = userCaptor.getValue();
        assertNotEquals("123456", saved.getPassword());
        assertTrue(saved.getAvatar().contains("头像.png"));
    }

    @Test
    public void directSaveShouldCreateDefaultRoleRelation() throws Exception {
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
