package com.dam.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dam.model.entity.enterprise.EnterpriseEntity;
import com.dam.model.entity.enterprise.PositionEntity;
import com.dam.model.entity.enterprise.ProvinceCityRegionEntity;
import com.dam.model.entity.enterprise.StoreEntity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.SpringRunner;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 测试说明：Mapper/DAO 测试，验证 SQL、实体字段和测试数据是否匹配。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(classes = EnterpriseDaoMapperTest.DaoTestApplication.class)
@ActiveProfiles("test")
@Sql(scripts = {"/db/enterprise-schema.sql", "/db/enterprise-data.sql"})
public class EnterpriseDaoMapperTest {

    @Autowired
    private EnterpriseDao enterpriseDao;

    @Autowired
    private StoreDao storeDao;

    @Autowired
    private PositionDao positionDao;

    @Autowired
    private ProvinceCityRegionDao provinceCityRegionDao;

    @Test
    public void enterpriseBaseMapperShouldReadSeededEnterprise() {
        // 企业基础资料是门店和岗位的上游数据，先验证真实企业表映射。
        EnterpriseEntity enterprise = enterpriseDao.selectById(1L);

        assertNotNull(enterprise);
        assertEquals("Test Enterprise", enterprise.getName());
        assertEquals("enterprise for function test", enterprise.getDetail());
    }

    @Test
    public void storeBaseMapperShouldReadSeededStore() {
        StoreEntity store = storeDao.selectById(10L);

        assertNotNull(store);
        assertEquals("Test Store", store.getName());
        assertEquals(new BigDecimal("120.50"), store.getSize());
    }

    @Test
    public void storeInsertAndSelectShouldUseRealDatabase() {
        StoreEntity store = new StoreEntity();
        store.setId(11L);
        store.setName("Created Store");
        store.setEnterpriseId(1L);
        store.setProvinceId(11L);
        store.setCityId(12L);
        store.setRegionId(13L);
        store.setAddress("created address");
        store.setSize(new BigDecimal("66.00"));
        store.setStatus(0);

        assertEquals(1, storeDao.insert(store));

        StoreEntity selected = storeDao.selectById(11L);
        assertNotNull(selected);
        assertEquals("Created Store", selected.getName());
    }

    @Test
    public void listAllSonPositionShouldReturnOnlyLeafPositions() {
        List<PositionEntity> positions = positionDao.listAllSonPosition(10L);
        Set<String> names = positions.stream().map(PositionEntity::getName).collect(Collectors.toSet());

        assertEquals(2, positions.size());
        assertTrue(names.contains("Cashier"));
        assertTrue(names.contains("Guide"));
    }

    @Test
    public void provinceCityRegionMapperShouldReadThreeLevelAreaData() {
        // 门店页面需要展示省市区名称，这里验证地区字典三层数据能从真实 Mapper 读取。
        ProvinceCityRegionEntity province = provinceCityRegionDao.selectById(11L);
        ProvinceCityRegionEntity city = provinceCityRegionDao.selectById(12L);
        ProvinceCityRegionEntity region = provinceCityRegionDao.selectById(13L);

        assertNotNull(province);
        assertNotNull(city);
        assertNotNull(region);
        assertEquals("Test Province", province.getName());
        assertEquals("Test City", city.getName());
        assertEquals("Test Region", region.getName());
        assertEquals(Long.valueOf(11L), city.getParentId());
        assertEquals(Long.valueOf(12L), region.getParentId());
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(excludeName = {
            "org.redisson.spring.starter.RedissonAutoConfiguration",
            "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration",
            "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration",
            "org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration",
            "org.springframework.boot.autoconfigure.quartz.QuartzAutoConfiguration"
    })
    @MapperScan(basePackages = "com.dam.dao", markerInterface = BaseMapper.class)
    static class DaoTestApplication {
    }
}
