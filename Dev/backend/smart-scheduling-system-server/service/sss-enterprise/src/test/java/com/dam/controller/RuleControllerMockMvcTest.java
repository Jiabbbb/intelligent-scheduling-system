package com.dam.controller;

import com.dam.model.entity.enterprise.RuleEntity;
import com.dam.service.RuleService;
import com.dam.utils.PageUtils;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class RuleControllerMockMvcTest {

    private RuleService ruleService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        ruleService = mock(RuleService.class);
        RuleController controller = new RuleController();
        ReflectionTestUtils.setField(controller, "ruleService", ruleService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listReturnsPagedRuleData() throws Exception {
        // 正常等价类：规则列表查询应把分页参数传给 Service，并返回 PageUtils 结构。
        RuleEntity rule = new RuleEntity();
        rule.setId(21L);
        rule.setName("opening-rule");
        when(ruleService.queryPage(anyMap()))
                .thenReturn(new PageUtils(Collections.singletonList(rule), 1, 10, 1));

        mockMvc.perform(post("/enterprise/rule/list")
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.totalCount").value(1))
                .andExpect(jsonPath("$.page.list[0].name").value("opening-rule"));
    }

    @Test
    public void infoReturnsRuleEntityFromService() throws Exception {
        // 正常等价类：根据存在的规则 id 查询详情。
        RuleEntity rule = new RuleEntity();
        rule.setId(11L);
        rule.setName("min-shift-hours");
        when(ruleService.getById(11L)).thenReturn(rule);

        mockMvc.perform(post("/enterprise/rule/info/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.rule.id").value(11))
                .andExpect(jsonPath("$.rule.name").value("min-shift-hours"));
    }

    @Test
    public void saveDelegatesRuleCreationToService() throws Exception {
        // Mock 交互验证：新增规则时 Controller 应把请求体转成 RuleEntity 并调用 save。
        mockMvc.perform(post("/enterprise/rule/save")
                        .contentType("application/json")
                        .content("{\"name\":\"rule-A\",\"type\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<RuleEntity> captor = ArgumentCaptor.forClass(RuleEntity.class);
        verify(ruleService).save(captor.capture());
        assertEquals("rule-A", captor.getValue().getName());
    }

    @Test
    public void updateDelegatesRuleUpdateToService() throws Exception {
        // Mock 交互验证：修改规则应调用 updateById。
        mockMvc.perform(post("/enterprise/rule/update")
                        .contentType("application/json")
                        .content("{\"id\":11,\"name\":\"rule-B\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(ruleService).updateById(any(RuleEntity.class));
    }

    @Test
    public void deleteBatchDelegatesIdsToService() throws Exception {
        // 边界值：批量删除至少覆盖多个 id 的数组传递。
        mockMvc.perform(post("/enterprise/rule/deleteBatch")
                        .contentType("application/json")
                        .content("[11,12]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(ruleService).removeByIds(Arrays.asList(11L, 12L));
    }
}
