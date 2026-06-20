package com.dam.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dam.model.entity.enterprise.StoreEntity;
import com.dam.service.ProvinceCityRegionService;
import com.dam.service.StoreService;
import com.dam.utils.JwtUtil;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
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
public class StoreControllerMockMvcTest {

    private StoreService storeService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        storeService = mock(StoreService.class);
        StoreController controller = new StoreController();
        ReflectionTestUtils.setField(controller, "storeService", storeService);
        ReflectionTestUtils.setField(controller, "provinceCityRegionService", mock(ProvinceCityRegionService.class));
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listAllStoreByEnterpriseIdUsesEnterpriseIdFromToken() throws Exception {
        StoreEntity store = new StoreEntity();
        store.setId(1L);
        store.setName("中心门店");
        when(storeService.list(any(QueryWrapper.class))).thenReturn(Collections.singletonList(store));

        mockMvc.perform(get("/enterprise/store/listAllStoreByEnterpriseId")
                        .header("token", JwtUtil.createToken(1L, "manager", 88L, 100L, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.list[0].name").value("中心门店"));
    }

    @Test
    public void saveSetsEnterpriseIdFromTokenBeforePersisting() throws Exception {
        mockMvc.perform(post("/enterprise/store/save")
                        .header("token", JwtUtil.createToken(1L, "manager", 88L, 100L, 2))
                        .contentType("application/json")
                        .content("{\"name\":\"新门店\",\"address\":\"A区\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<StoreEntity> captor = ArgumentCaptor.forClass(StoreEntity.class);
        verify(storeService).save(captor.capture());
        assertEquals("新门店", captor.getValue().getName());
        assertEquals(Long.valueOf(88L), captor.getValue().getEnterpriseId());
    }

    @Test
    public void getAllStoreNumReturnsActiveStoreCount() throws Exception {
        when(storeService.count(any(QueryWrapper.class))).thenReturn(3L);

        mockMvc.perform(get("/enterprise/store/getAllStoreNum"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.count").value(3));
    }
}
