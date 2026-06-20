package com.dam.controller;

import com.alibaba.fastjson.JSON;
import com.dam.config.IpFlowControlConfiguration;
import com.dam.config.register.RegisterConfig;
import com.dam.constant.RedisConstant;
import com.dam.feign.ThirdPartyFeignService;
import com.dam.model.dto.third_party.EmailDto;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.model.result.R;
import com.dam.service.LoginService;
import com.dam.service.UserService;
import com.dam.utils.JwtUtil;
import com.dam.utils.vo.EnterpriseRegisterVo;
import com.dam.utils.vo.RegistVo;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.BoundHashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * LoginController 的完整 Controller 单元测试。
 *
 * <p>调用逻辑：MockMvc 模拟登录相关 HTTP 请求
 * -> LoginController 解析请求体、路径参数或 token
 * -> 调用 mock LoginService/UserService/Redis/Feign/MQ
 * -> 断言返回码、返回消息，或用 verify 检查依赖是否被正确调用。</p>
 *
 * <p>这个类覆盖注册、企业注册、token 信息、退出登录、用户名检查、邮件验证码等入口。
 * 外部依赖全部 Mock，因此它只验证 Controller 的分支逻辑和参数传递，不验证数据库或 Redis 真实行为。</p>
 */
@RunWith(MockitoJUnitRunner.class)
public class LoginControllerTest {

    // 以下依赖全部是 Mock，用来隔离 Service、Redis、第三方邮件和 MQ。
    @Mock
    private UserService userService;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private RegisterConfig registerConfig;
    @Mock
    private ThirdPartyFeignService thirdPartyFeignService;
    @Mock
    private RabbitTemplate rabbitTemplate;
    @Mock
    private LoginService loginService;
    @Mock
    private IpFlowControlConfiguration ipFlowControlConfiguration;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private BoundHashOperations<String, Object, Object> boundHashOperations;

    private MockMvc mockMvc;

    @Before
    public void setUp() {
        // 手动 new Controller 并注入 Mock 依赖，再用 standalone MockMvc 模拟接口调用。
        LoginController controller = new LoginController(
                userService,
                redisTemplate,
                registerConfig,
                thirdPartyFeignService,
                rabbitTemplate,
                loginService,
                ipFlowControlConfiguration
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void userRegisterShouldDelegateToLoginService() throws Exception {
        // 注册成功路径：Controller 接收注册参数后，应把 RegistVo 转交给 LoginService。
        RegistVo registVo = new RegistVo();
        registVo.setUsername("member6");
        registVo.setPassword("123456");
        registVo.setMail("member6@example.com");

        mockMvc.perform(post("/system/login/regist")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.toJSONString(registVo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        verify(loginService).userRegister(any(RegistVo.class));
    }

    @Test
    public void enterpriseRegisterShouldRejectMissingName() throws Exception {
        // 参数校验分支：企业名称为空时，Controller 应直接返回失败，不继续写 Redis。
        EnterpriseRegisterVo registerVo = new EnterpriseRegisterVo();
        registerVo.setDetail("test-detail");
        registerVo.setMail("enterprise@example.com");
        registerVo.setCode("8888");
        registerVo.setLogo("logo.png");

        mockMvc.perform(post("/system/login/enterpriseRegister")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.toJSONString(registerVo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.FAIL.getCode())))
                .andExpect(jsonPath("$.message", is("企业名称为空")));
    }

    @Test
    public void enterpriseRegisterShouldStoreRequestWhenMailCodeMatches() throws Exception {
        // 正常企业注册申请：验证码匹配后，注册申请会先缓存到 Redis hash 中等待审核。
        EnterpriseRegisterVo registerVo = new EnterpriseRegisterVo();
        registerVo.setName("星火科技");
        registerVo.setDetail("成员6企业测试");
        registerVo.setMail("enterprise@example.com");
        registerVo.setCode("2468");
        registerVo.setLogo("logo.png");

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(RedisConstant.Mail_Code + registerVo.getMail())).thenReturn("2468");
        when(redisTemplate.boundHashOps(RedisConstant.ENTERPRISE_REGISTER)).thenReturn(boundHashOperations);

        mockMvc.perform(post("/system/login/enterpriseRegister")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.toJSONString(registerVo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        ArgumentCaptor<String> uuidCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
        verify(boundHashOperations).put(uuidCaptor.capture(), payloadCaptor.capture());
        // 捕获写入 Redis 的内容，确认 Controller 补充了 uuid 并保留了企业注册信息。
        assertNotNull(uuidCaptor.getValue());
        EnterpriseRegisterVo cached = JSON.parseObject(payloadCaptor.getValue().toString(), EnterpriseRegisterVo.class);
        assertEquals("星火科技", cached.getName());
        assertNotNull(cached.getUuid());
    }

    @Test
    public void infoShouldRejectEmptyToken() throws Exception {
        mockMvc.perform(get("/system/login/info").param("token", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.ARGUMENT_VALID_ERROR.getCode())))
                .andExpect(jsonPath("$.message", is("传入token为空，请注意")));
    }

    @Test
    public void logoutShouldDeleteCachedAuthoritiesByUsername() {
        // 退出登录不需要 MockMvc，直接构造 request 并调用 Controller 方法即可。
        String token = JwtUtil.createToken(6L, "member6", 100L, 200L, 1);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", token);

        R result = new LoginController(
                userService,
                redisTemplate,
                registerConfig,
                thirdPartyFeignService,
                rabbitTemplate,
                loginService,
                ipFlowControlConfiguration
        ).logout(request);

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        // 验证退出时删除的是当前 token 对应用户名的权限缓存。
        verify(redisTemplate).delete(RedisConstant.AUTHORITY_PERMISSION + "member6");
    }

    @Test
    public void usernameCheckShouldExposeServiceResult() throws Exception {
        when(loginService.isUserNameExit("member6")).thenReturn(true);

        mockMvc.perform(get("/system/login/usernameCheck/member6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())))
                .andExpect(jsonPath("$.isExist", is(true)));
    }

    @Test
    public void sendMailCodeShouldCacheGeneratedCodeAfterSuccessfulSend() throws Exception {
        // 发送邮件验证码：先查 Redis 是否已有验证码，再调用第三方邮件服务，成功后缓存新验证码。
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("mail", "member6@example.com");
        requestBody.put("type", 1);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("member6@example.com")).thenReturn(null);
        when(registerConfig.getCodeExpiration()).thenReturn("120");
        when(thirdPartyFeignService.send(any(EmailDto.class))).thenReturn(R.ok());

        mockMvc.perform(post("/system/login/sendMailCode")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.toJSONString(requestBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        verify(valueOperations).set(eq(RedisConstant.Mail_Code + "member6@example.com"), anyString(), eq(120L), eq(java.util.concurrent.TimeUnit.SECONDS));
    }
}
