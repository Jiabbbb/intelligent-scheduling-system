package com.dam.integration;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dam.IsolatedContainerTestConfig;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/**
 * 测试说明：集成测试，验证 Controller、Service、Mapper 或外部组件组合后是否仍能按预期工作。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = {EnterpriseWebLayerIntegrationTest.EnterpriseIntegrationTestApplication.class, IsolatedContainerTestConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@ActiveProfiles("test")
@Sql(scripts = {"/db/enterprise-schema.sql", "/db/enterprise-data.sql"})
public class EnterpriseWebLayerIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Before
    public void setUp() {
        mockMvc = webAppContextSetup(webApplicationContext).build();
    }

    @Test
    public void storeControllerReadsStoreInfoThroughServiceAndMapper() throws Exception {
        mockMvc.perform(get("/enterprise/store/info/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.store.id").value(10))
                .andExpect(jsonPath("$.store.name").value("Test Store"))
                .andExpect(jsonPath("$.store.enterpriseId").value(1));
    }

    @Test
    public void storeControllerBuildsStoreMapFromDatabaseRows() throws Exception {
        mockMvc.perform(post("/enterprise/store/getStoreMapByIdList")
                        .contentType("application/json")
                        .content("[10,999]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.idAndStoreEntityMap['10'].address").value("test address"))
                .andExpect(jsonPath("$.idAndStoreEntityMap['999']").doesNotExist());
    }

    @Test
    public void positionControllerReturnsStorePositionsAndLeafPositions() throws Exception {
        mockMvc.perform(get("/enterprise/position/listByStoreId")
                .param("storeId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.positionEntityList.length()").value(3));

        mockMvc.perform(get("/enterprise/position/listAllSonPosition")
                        .param("storeId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.sonPositionList.length()").value(2))
                .andExpect(jsonPath("$.sonPositionList[0].name").value("Cashier"))
                .andExpect(jsonPath("$.sonPositionList[1].name").value("Guide"));
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(excludeName = {
            "org.redisson.spring.starter.RedissonAutoConfiguration",
            "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration",
            "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration",
            "org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration",
            "org.springframework.boot.autoconfigure.quartz.QuartzAutoConfiguration"
    })
    @ComponentScan(
            basePackages = "com.dam",
            excludeFilters = {
                    @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.dam\\.config\\.quartz\\..*"),
                    @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.dam\\.custom\\.quartz\\..*"),
                    @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.dam\\.controller\\.QuartzController"),
                    @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.dam\\.service\\.impl\\.Quartz.*")
            }
    )
    @MapperScan(basePackages = "com.dam.dao", markerInterface = BaseMapper.class)
    static class EnterpriseIntegrationTestApplication {
    }
}
