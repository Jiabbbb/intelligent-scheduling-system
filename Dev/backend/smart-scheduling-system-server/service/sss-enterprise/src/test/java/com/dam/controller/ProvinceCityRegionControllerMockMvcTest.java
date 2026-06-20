package com.dam.controller;

import com.dam.model.entity.enterprise.ProvinceCityRegionEntity;
import com.dam.model.vo.enterprise.AreaItemVo;
import com.dam.service.ProvinceCityRegionService;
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
import static org.mockito.ArgumentMatchers.anyMap;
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
public class ProvinceCityRegionControllerMockMvcTest {

    private ProvinceCityRegionService provinceCityRegionService;
    private MockMvc mockMvc;

    @Before
    public void setUp() {
        provinceCityRegionService = mock(ProvinceCityRegionService.class);
        ProvinceCityRegionController controller = new ProvinceCityRegionController();
        ReflectionTestUtils.setField(controller, "provinceCityRegionService", provinceCityRegionService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void listReturnsPagedAreaData() throws Exception {
        // 正常等价类：行政区划列表返回分页结果。
        ProvinceCityRegionEntity entity = new ProvinceCityRegionEntity();
        entity.setId(370200L);
        entity.setName("青岛市");
        when(provinceCityRegionService.queryPage(anyMap()))
                .thenReturn(new PageUtils(Collections.singletonList(entity), 1, 10, 1));

        mockMvc.perform(get("/enterprise/provincecityregion/list")
                        .param("page", "1")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.page.list[0].name").value("青岛市"));
    }

    @Test
    public void saveDelegatesAreaEntityToService() throws Exception {
        // Mock 交互验证：保存行政区划时请求体应转成实体。
        mockMvc.perform(post("/enterprise/provincecityregion/save")
                        .contentType("application/json")
                        .content("{\"id\":370200,\"name\":\"青岛市\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<ProvinceCityRegionEntity> captor = ArgumentCaptor.forClass(ProvinceCityRegionEntity.class);
        verify(provinceCityRegionService).save(captor.capture());
        assertEquals("青岛市", captor.getValue().getName());
    }

    @Test
    public void getAreaTreeReturnsTreeNodes() throws Exception {
        // 场景法：省市区树形结构应直接返回 Service 构造好的节点。
        AreaItemVo city = new AreaItemVo(370200L, "青岛市");
        when(provinceCityRegionService.getAreaTree()).thenReturn(Collections.singletonList(city));

        mockMvc.perform(get("/enterprise/provincecityregion/getAreaTree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.areaItemVoList[0].label").value("青岛市"));
    }

    @Test
    public void saveDataToDatabaseDelegatesImportToService() throws Exception {
        // 场景法：初始化行政区划数据时应调用导入服务。
        mockMvc.perform(get("/enterprise/provincecityregion/saveDataToDatabase"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(provinceCityRegionService).saveAreaDataToDatabase();
    }

    @Test
    public void deleteDelegatesIdsToService() throws Exception {
        // 边界值：批量删除覆盖多个行政区划 id。
        mockMvc.perform(post("/enterprise/provincecityregion/delete")
                        .contentType("application/json")
                        .content("[370200,370201]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(provinceCityRegionService).removeByIds(Arrays.asList(370200L, 370201L));
    }
}
