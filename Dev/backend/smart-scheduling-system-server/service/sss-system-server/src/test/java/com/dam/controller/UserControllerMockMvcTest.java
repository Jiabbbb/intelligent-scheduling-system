package com.dam.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.exception.SSSException;
import com.dam.feign.ShiftSchedulingCalculateFeignService;
import com.dam.model.entity.system.UserEntity;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.model.vo.system.UserInfoVo;
import com.dam.service.UserRoleService;
import com.dam.service.UserService;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class UserControllerMockMvcTest {

    private UserService userService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        userService = mock(UserService.class);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "userRoleService", mock(UserRoleService.class));
        ReflectionTestUtils.setField(controller, "shiftSchedulingCalculateFeignService", mock(ShiftSchedulingCalculateFeignService.class));
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listUserByStoreIdReturnsUserInfoVoList() throws Exception {
        UserEntity user = new UserEntity();
        user.setId(1L);
        user.setName("张三");
        UserInfoVo userInfoVo = new UserInfoVo();
        userInfoVo.setId(1L);
        userInfoVo.setName("张三");
        when(userService.list(any(QueryWrapper.class))).thenReturn(Collections.singletonList(user));
        when(userService.buildUserInfoVoList(Collections.singletonList(user))).thenReturn(Collections.singletonList(userInfoVo));

        mockMvc.perform(get("/system/user/listUserByStoreId").param("storeId", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.userInfoVoList[0].name").value("张三"));
    }

    @Test
    public void listAllMailByUserIdListReturnsMailList() throws Exception {
        when(userService.listAllMailByUserIdList(Arrays.asList(1L, 2L)))
                .thenReturn(Arrays.asList("a@example.com", "b@example.com"));

        mockMvc.perform(post("/system/user/listAllMailByUserIdList")
                        .contentType("application/json")
                        .content("[1,2]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.mailList[0]").value("a@example.com"))
                .andExpect(jsonPath("$.mailList[1]").value("b@example.com"));
    }

    @Test
    public void getUserMapByIdListSkipsServiceWhenRequestIsEmpty() throws Exception {
        mockMvc.perform(post("/system/user/getUserMapByIdList")
                        .contentType("application/json")
                        .content("[]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.idAndUserEntityMap").isMap());

        verifyNoMoreInteractions(userService);
    }

    @Test
    public void changePasswordReturnsErrorWhenServiceRejectsOldPassword() throws Exception {
        String token = JwtUtil.createToken(1L, "member", 10L, 20L, 3);
        when(userService.changePassword(eq(token), eq("bad-old"), eq("newPass123")))
                .thenThrow(new SSSException(ResultCodeEnum.FAIL.getCode(), "原密码不合法"));

        mockMvc.perform(post("/system/user/changePassword")
                        .header("token", token)
                        .param("oldPassword", "bad-old")
                        .param("newPassword", "newPass123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.message").value("原密码不合法"));
    }

    @Test
    public void directSaveStoresUserAndDefaultRole() throws Exception {
        UserRoleService userRoleService = mock(UserRoleService.class);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "userRoleService", userRoleService);
        ReflectionTestUtils.setField(controller, "shiftSchedulingCalculateFeignService", mock(ShiftSchedulingCalculateFeignService.class));
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(post("/system/user/directSave")
                        .contentType("application/json")
                        .content("{\"id\":5,\"username\":\"direct_user\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(userService).save(any(UserEntity.class));
        ArgumentCaptor<com.dam.model.entity.system.UserRoleEntity> captor =
                ArgumentCaptor.forClass(com.dam.model.entity.system.UserRoleEntity.class);
        verify(userRoleService).save(captor.capture());
        assertEquals(Long.valueOf(5L), captor.getValue().getUserId());
        assertEquals(Long.valueOf(3L), captor.getValue().getRoleId());
    }
}
