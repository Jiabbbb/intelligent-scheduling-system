package com.dam.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.feign.SystemFeignService;
import com.dam.model.entity.enterprise.PositionEntity;
import com.dam.service.PositionService;
import com.dam.service.UserPositionService;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.concurrent.Executors;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试说明：Controller 层 MockMvc 测试，验证请求参数、响应 JSON 和 Service 调用是否正确。
 */
public class PositionControllerMockMvcTest {

    private PositionService positionService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        positionService = mock(PositionService.class);
        PositionController controller = new PositionController();
        ReflectionTestUtils.setField(controller, "positionService", positionService);
        ReflectionTestUtils.setField(controller, "userPositionService", mock(UserPositionService.class));
        ReflectionTestUtils.setField(controller, "systemFeignService", mock(SystemFeignService.class));
        ReflectionTestUtils.setField(controller, "executor", Executors.newFixedThreadPool(1));
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listAllSonPositionReturnsLeafPositions() throws Exception {
        PositionEntity position = new PositionEntity();
        position.setId(11L);
        position.setName("cashier");
        when(positionService.listAllSonPosition(100L)).thenReturn(Collections.singletonList(position));

        mockMvc.perform(get("/enterprise/position/listAllSonPosition").param("storeId", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.sonPositionList[0].name").value("cashier"));
    }

    @Test
    public void getPositionMapByIdListRejectsEmptyRequest() throws Exception {
        mockMvc.perform(post("/enterprise/position/getPositionMapByIdList")
                        .contentType("application/json")
                        .content("[]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(201));
    }

    @Test
    public void saveSetsStoreIdFromTokenBeforePersisting() throws Exception {
        mockMvc.perform(post("/enterprise/position/save")
                        .header("token", JwtUtil.createToken(1L, "manager", 88L, 100L, 2))
                        .contentType("application/json")
                        .content("{\"name\":\"kitchen\",\"parentId\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<PositionEntity> captor = ArgumentCaptor.forClass(PositionEntity.class);
        verify(positionService).save(captor.capture());
        assertEquals("kitchen", captor.getValue().getName());
        assertEquals(Long.valueOf(100L), captor.getValue().getStoreId());
    }

    @Test
    public void findNodesPassesStoreIdAndSearchTextToService() throws Exception {
        PositionEntity position = new PositionEntity();
        position.setId(12L);
        position.setName("manager");
        when(positionService.findNodes(eq(100L), eq("man"), eq("lead")))
                .thenReturn(Collections.singletonList(position));

        mockMvc.perform(post("/enterprise/position/findNodes")
                        .header("token", JwtUtil.createToken(1L, "manager", 88L, 100L, 2))
                        .contentType("application/json")
                        .content("{\"name\":\"man\",\"detail\":\"lead\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].name").value("manager"));
    }
}
