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

/**
 * LoginController 的轻量 MockMvc 单元测试。
 *
 * <p>调用逻辑：测试方法 -> MockMvc 模拟 HTTP GET
 * -> LoginController.usernameCheck -> mock LoginService
 * -> 返回 JSON -> jsonPath 断言响应字段。</p>
 *
 * <p>这里使用 standaloneSetup，不启动完整 Spring 容器，也不连接数据库。
 * LoginService 的返回值由 when(...).thenReturn(...) 手动指定，因此本测试只关注
 * Controller 是否正确接收路径参数并封装响应。</p>
 */
public class LoginControllerMockMvcTest {

    // 被 Controller 调用的业务服务是 Mock，不会真的访问数据库。
    private LoginService loginService;
    // MockMvc 用来模拟 HTTP 请求，但不需要真正启动 Tomcat。
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        // 手动创建 LoginController 需要的依赖；除 loginService 外，其余依赖本用例不关心，直接 mock。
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
        // 准备 Mock 行为：假设 Service 查到 member2 已存在。
        when(loginService.isUserNameExit("member2")).thenReturn(true);

        // 发送 GET 请求，断言 Controller 把 Service 返回值转换成 isExist=true。
        mockMvc.perform(get("/system/login/usernameCheck/member2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.isExist").value(true));
    }

    @Test
    public void usernameCheckReturnsFalseWhenUsernameDoesNotExist() throws Exception {
        // 准备 Mock 行为：假设 Service 查不到 new_member。
        when(loginService.isUserNameExit("new_member")).thenReturn(false);

        // 断言不存在用户名时，接口仍然成功返回，只是 isExist=false。
        mockMvc.perform(get("/system/login/usernameCheck/new_member"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.isExist").value(false));
    }
}
