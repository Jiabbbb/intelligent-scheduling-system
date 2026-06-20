package com.dam.controller;

import com.dam.model.entity.enterprise.SchedulingRuleEntity;
import com.dam.model.vo.enterprise.SchedulingRuleVo;
import com.dam.service.SchedulingRuleService;
import com.dam.service.StoreService;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class SchedulingRuleControllerMockMvcTest {

    private SchedulingRuleService schedulingRuleService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        schedulingRuleService = mock(SchedulingRuleService.class);
        SchedulingRuleController controller = new SchedulingRuleController();
        ReflectionTestUtils.setField(controller, "schedulingRuleService", schedulingRuleService);
        ReflectionTestUtils.setField(controller, "storeService", mock(StoreService.class));
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void saveRuleUsesStoreIdFromToken() throws Exception {
        String token = JwtUtil.createToken(1L, "store_manager", 7L, 88L, 2);

        mockMvc.perform(post("/enterprise/schedulingrule/save")
                        .header("token", token)
                        .contentType("application/json")
                        .content("{\"id\":31,\"ruleType\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<SchedulingRuleEntity> captor = ArgumentCaptor.forClass(SchedulingRuleEntity.class);
        verify(schedulingRuleService).saveRule(captor.capture(), eq(88L));
        assertEquals(Long.valueOf(31L), captor.getValue().getId());
    }

    @Test
    public void copySchedulingRuleClonesTemplateRuleAsTaskRule() throws Exception {
        SchedulingRuleEntity template = new SchedulingRuleEntity();
        template.setId(30L);
        template.setStoreId(88L);
        template.setRuleType(0);
        when(schedulingRuleService.getSchedulingRuleVoByStoreIdAndType(88L, 0)).thenReturn(template);

        mockMvc.perform(post("/enterprise/schedulingrule/copySchedulingRule")
                        .param("storeId", "88"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<SchedulingRuleEntity> captor = ArgumentCaptor.forClass(SchedulingRuleEntity.class);
        verify(schedulingRuleService).save(captor.capture());
        assertEquals(Integer.valueOf(1), captor.getValue().getRuleType());
        assertEquals(Long.valueOf(88L), captor.getValue().getStoreId());
    }

    @Test
    public void getSchedulingRuleVoByIdReturnsWrappedRuleVo() throws Exception {
        SchedulingRuleVo vo = new SchedulingRuleVo();
        when(schedulingRuleService.getSchedulingRuleVoByRuleId(31L)).thenReturn(vo);

        mockMvc.perform(post("/enterprise/schedulingrule/getSchedulingRuleVoById")
                        .param("ruleId", "31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.schedulingRuleVo").exists());
    }

    @Test
    public void deleteDelegatesIdsToService() throws Exception {
        mockMvc.perform(post("/enterprise/schedulingrule/delete")
                        .contentType("application/json")
                        .content("[31,32]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(schedulingRuleService).removeByIds(Arrays.asList(31L, 32L));
    }
}
