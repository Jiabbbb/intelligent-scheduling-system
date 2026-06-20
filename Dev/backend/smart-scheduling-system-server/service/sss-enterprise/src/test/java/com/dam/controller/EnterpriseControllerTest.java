package com.dam.controller;

import com.alibaba.fastjson.JSON;
import com.dam.constant.RedisConstant;
import com.dam.feign.SystemFeignService;
import com.dam.model.entity.enterprise.EnterpriseEntity;
import com.dam.model.entity.system.UserEntity;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.model.result.R;
import com.dam.service.EnterpriseService;
import com.dam.utils.JwtUtil;
import com.dam.utils.PageUtils;
import com.dam.utils.vo.EnterpriseRegisterVo;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.data.redis.core.BoundHashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层单元测试，主要验证参数处理、返回封装和 Service 交互。
 */
@RunWith(MockitoJUnitRunner.class)
public class EnterpriseControllerTest {

    @Mock
    private EnterpriseService enterpriseService;
    @Mock
    private SystemFeignService systemFeignService;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private BoundHashOperations<String, Object, Object> boundHashOperations;

    private EnterpriseController enterpriseController;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        enterpriseController = new EnterpriseController();
        ReflectionTestUtils.setField(enterpriseController, "enterpriseService", enterpriseService);
        ReflectionTestUtils.setField(enterpriseController, "systemFeignService", systemFeignService);
        ReflectionTestUtils.setField(enterpriseController, "redisTemplate", redisTemplate);
        mockMvc = MockMvcBuilders.standaloneSetup(enterpriseController).build();
    }

    @Test
    public void listAllEnterpriseRegisterVoFromRedisShouldReturnPendingApplicationsForSystemManager() {
        String token = JwtUtil.createToken(6L, "system-admin", 0L, 0L, 0);
        UserEntity user = new UserEntity();
        user.setType(0);

        EnterpriseRegisterVo first = new EnterpriseRegisterVo();
        first.setUuid("u-1");
        first.setName("enterprise-one");
        EnterpriseRegisterVo second = new EnterpriseRegisterVo();
        second.setUuid("u-2");
        second.setName("enterprise-two");

        when(systemFeignService.getUserById(6L)).thenReturn(R.ok().addData("user", user));
        when(redisTemplate.boundHashOps(RedisConstant.ENTERPRISE_REGISTER)).thenReturn(boundHashOperations);
        when(boundHashOperations.values()).thenReturn(Arrays.asList(JSON.toJSONString(first), JSON.toJSONString(second)));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", token);

        R result = enterpriseController.listAllEnterpriseRegisterVoFromRedis(request);

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        List<?> registerVoList = (List<?>) result.get("registerVoList");
        assertEquals(2, registerVoList.size());
    }

    @Test
    public void passEnterpriseRegisterShouldDeleteRedisCacheAfterSuccess() throws Exception {
        EnterpriseRegisterVo registerVo = new EnterpriseRegisterVo();
        registerVo.setUuid("uuid-pass");
        registerVo.setName("accepted-enterprise");
        when(enterpriseService.passEnterpriseRegister(any(EnterpriseRegisterVo.class))).thenReturn(true);
        when(redisTemplate.boundHashOps(RedisConstant.ENTERPRISE_REGISTER)).thenReturn(boundHashOperations);

        mockMvc.perform(post("/enterprise/enterprise/passEnterpriseRegister")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(registerVo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        verify(boundHashOperations).delete("uuid-pass");
    }

    @Test
    public void rejectEnterpriseRegisterShouldReturnErrorWhenServiceFails() throws Exception {
        EnterpriseRegisterVo registerVo = new EnterpriseRegisterVo();
        registerVo.setUuid("uuid-reject");
        registerVo.setRejectReason("missing license");
        when(enterpriseService.rejectEnterpriseRegister(any(EnterpriseRegisterVo.class))).thenReturn(false);

        mockMvc.perform(post("/enterprise/enterprise/rejectEnterpriseRegister")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(registerVo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.FAIL.getCode())));

        verify(redisTemplate, never()).boundHashOps(RedisConstant.ENTERPRISE_REGISTER);
    }

    @Test
    public void saveShouldDelegateEnterpriseCreation() throws Exception {
        EnterpriseEntity enterprise = new EnterpriseEntity();
        enterprise.setName("course-enterprise");
        enterprise.setDetail("enterprise management unit test");
        enterprise.setLogo("logo.png");

        mockMvc.perform(post("/enterprise/enterprise/save")
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(enterprise)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        verify(enterpriseService).save(any(EnterpriseEntity.class));
    }

    @Test
    public void listEnterpriseVoShouldReturnWrappedPage() {
        EnterpriseEntity enterpriseEntity = new EnterpriseEntity();
        enterpriseEntity.setName("enterprise-one");
        PageUtils page = new PageUtils(Collections.singletonList(enterpriseEntity), 1, 10, 1);
        when(enterpriseService.queryPage(any())).thenReturn(page);
        when(enterpriseService.buildEnterpriseVoList(any())).thenReturn(Collections.emptyList());

        R result = enterpriseController.listEnterpriseVo(new HashMap<String, Object>());

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        assertNotNull(result.get("page"));
    }
}
