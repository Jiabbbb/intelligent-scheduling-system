package com.dam;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dam.controller.PositionController;
import com.dam.controller.StoreController;
import com.dam.dao.PositionDao;
import com.dam.dao.StoreDao;
import com.dam.service.StoreService;
import org.mybatis.spring.annotation.MapperScan;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import static org.junit.Assert.assertNotNull;

/**
 * 测试说明：验证 Spring Boot 测试容器能否启动，重点看核心 Bean 是否能被正确装配。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = {EnterpriseApplicationContextTest.EnterpriseContextTestApplication.class, IsolatedContainerTestConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@ActiveProfiles("test")
public class EnterpriseApplicationContextTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private StoreController storeController;

    @Autowired
    private PositionController positionController;

    @Autowired
    private StoreService storeService;

    @Autowired
    private StoreDao storeDao;

    @Autowired
    private PositionDao positionDao;

    @Test
    public void contextLoadsWithCoreEnterpriseBeans() {
        assertNotNull(applicationContext);
        assertNotNull(storeController);
        assertNotNull(positionController);
        assertNotNull(storeService);
        assertNotNull(storeDao);
        assertNotNull(positionDao);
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
    static class EnterpriseContextTestApplication {
    }
}
