package com.dam.controller;

import com.alibaba.fastjson.JSON;
import com.dam.model.entity.enterprise.ProvinceCityRegionEntity;
import com.dam.model.entity.enterprise.StoreEntity;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.model.result.R;
import com.dam.model.vo.enterprise.StoreVo;
import com.dam.service.ProvinceCityRegionService;
import com.dam.service.StoreService;
import com.dam.utils.JwtUtil;
import com.dam.utils.PageUtils;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
public class StoreControllerTest {

    @Mock
    private StoreService storeService;
    @Mock
    private ProvinceCityRegionService provinceCityRegionService;

    private StoreController storeController;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        storeController = new StoreController();
        ReflectionTestUtils.setField(storeController, "storeService", storeService);
        ReflectionTestUtils.setField(storeController, "provinceCityRegionService", provinceCityRegionService);
        mockMvc = MockMvcBuilders.standaloneSetup(storeController).build();
    }

    @Test
    public void saveShouldCopyEnterpriseIdFromToken() throws Exception {
        String token = JwtUtil.createToken(6L, "member6", 100L, 200L, 1);
        StoreEntity store = buildStore();

        mockMvc.perform(post("/enterprise/store/save")
                        .header("token", token)
                        .contentType(APPLICATION_JSON)
                        .content(JSON.toJSONString(store)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is(ResultCodeEnum.SUCCESS.getCode())));

        ArgumentCaptor<StoreEntity> storeCaptor = ArgumentCaptor.forClass(StoreEntity.class);
        verify(storeService).save(storeCaptor.capture());
        assertEquals(Long.valueOf(100L), storeCaptor.getValue().getEnterpriseId());
    }

    @Test
    public void listShouldBuildReadableRegionNames() {
        String token = JwtUtil.createToken(6L, "member6", 100L, 200L, 1);
        StoreEntity storeEntity = buildStore();
        storeEntity.setEnterpriseId(100L);
        PageUtils page = new PageUtils(Collections.singletonList(storeEntity), 1, 10, 1);
        when(storeService.queryPage(any(), any())).thenReturn(page);
        when(provinceCityRegionService.getById(11L)).thenReturn(buildRegion("浙江省"));
        when(provinceCityRegionService.getById(22L)).thenReturn(buildRegion("杭州市"));
        when(provinceCityRegionService.getById(33L)).thenReturn(buildRegion("西湖区"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", token);

        R result = storeController.list(new HashMap<String, Object>(), request);

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        PageUtils resultPage = (PageUtils) result.get("page");
        List<?> list = resultPage.getList();
        assertEquals(1, list.size());
        StoreVo storeVo = (StoreVo) list.get(0);
        assertEquals("浙江省", storeVo.getProvinceName());
        assertEquals("杭州市", storeVo.getCityName());
        assertEquals("西湖区", storeVo.getRegionName());
    }

    @Test
    public void deleteBatchShouldDelegateToService() {
        R result = storeController.delete(new Long[]{5L, 6L});

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        verify(storeService).removeByIds(Arrays.asList(5L, 6L));
    }

    @Test
    public void listAllStoreByEnterpriseIdShouldQueryCurrentEnterprise() {
        String token = JwtUtil.createToken(6L, "member6", 100L, 200L, 1);
        when(storeService.list(any())).thenReturn(Collections.singletonList(buildStore()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", token);

        R result = storeController.listAllStoreByEnterpriseId(request);

        assertEquals(ResultCodeEnum.SUCCESS.getCode(), result.getCode());
        assertTrue(((List<?>) result.get("list")).size() == 1);
    }

    private StoreEntity buildStore() {
        StoreEntity store = new StoreEntity();
        store.setName("未来门店");
        store.setProvinceId(11L);
        store.setCityId(22L);
        store.setRegionId(33L);
        store.setAddress("西湖区文三路");
        store.setSize(new BigDecimal("120.5"));
        store.setStatus(0);
        return store;
    }

    private ProvinceCityRegionEntity buildRegion(String name) {
        ProvinceCityRegionEntity entity = new ProvinceCityRegionEntity();
        entity.setName(name);
        return entity;
    }
}
