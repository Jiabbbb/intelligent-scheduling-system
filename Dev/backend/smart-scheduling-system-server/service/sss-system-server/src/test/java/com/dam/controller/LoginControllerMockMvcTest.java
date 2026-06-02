package com.dam.controller;

import com.dam.config.IpFlowControlConfiguration;
import com.dam.config.register.RegisterConfig;
import com.dam.feign.ThirdPartyFeignService;
import com.dam.service.LoginService;
import com.dam.service.UserService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class LoginControllerMockMvcTest {

    private LoginService loginService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        loginService = mock(LoginService.class);
        LoginController loginController = new LoginController(
                mock(UserService.class),
                mock(StringRedisTemplate.class),
                mock(RegisterConfig.class),
                mock(ThirdPartyFeignService.class),
                mock(RabbitTemplate.class),
                loginService,
                mock(IpFlowControlConfiguration.class)
        );
        mockMvc = MockMvcBuilders.standaloneSetup(loginController).build();
    }

    @Test
    public void usernameCheckReturnsTrueWhenUsernameExists() throws Exception {
        when(loginService.isUserNameExit("member2")).thenReturn(true);

        mockMvc.perform(get("/system/login/usernameCheck/member2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.isExist").value(true));
    }

    @Test
    public void usernameCheckReturnsFalseWhenUsernameDoesNotExist() throws Exception {
        when(loginService.isUserNameExit("new_member")).thenReturn(false);

        mockMvc.perform(get("/system/login/usernameCheck/new_member"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.isExist").value(false));
    }
}
