package com.dam.dao;

import com.dam.model.entity.shiftScheduling.SchedulingShiftEntity;
import com.dam.model.entity.shiftScheduling.SchedulingTaskEntity;
import com.dam.model.vo.DateVo;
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

import java.text.SimpleDateFormat;
import java.util.Arrays;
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
@SpringBootTest(classes = ShiftSchedulingDaoMapperTest.DaoTestApplication.class)
@ActiveProfiles("test")
@Sql(scripts = {"/db/shift-schema.sql", "/db/shift-data.sql"})
public class ShiftSchedulingDaoMapperTest {

    @Autowired
    private SchedulingTaskDao schedulingTaskDao;

    @Autowired
    private SchedulingShiftDao schedulingShiftDao;

    @Test
    public void schedulingTaskBaseMapperShouldReadSeededTask() {
        SchedulingTaskEntity task = schedulingTaskDao.selectById(3001L);

        assertNotNull(task);
        assertEquals("April Task", task.getName());
        assertEquals(Integer.valueOf(480), task.getTotalMinute());
    }

    @Test
    public void listDataVoShouldReadDistinctCreateDates() {
        List<DateVo> dateVoList = schedulingTaskDao.listDataVo(10L);
        Set<String> values = dateVoList.stream()
                .map(each -> each.getYear() + "-" + each.getMonth() + "-" + each.getDay())
                .collect(Collectors.toSet());

        assertEquals(2, dateVoList.size());
        assertTrue(values.contains("2026-5-1"));
        assertTrue(values.contains("2026-6-1"));
    }

    @Test
    public void selectMaxEndDateShouldReturnLatestTaskForStore() {
        SchedulingTaskEntity task = schedulingTaskDao.selectMaxEndDate(10L);

        assertNotNull(task);
        assertEquals(Long.valueOf(3002L), task.getId());
    }

    @Test
    public void selectUnAssignedShiftsByDateIdShouldExcludeAssignedShift() {
        List<SchedulingShiftEntity> shifts = schedulingShiftDao.selectUnAssignedShiftsByDateId(4001L);

        assertEquals(1, shifts.size());
        assertEquals(Long.valueOf(5002L), shifts.get(0).getId());
    }

    @Test
    public void getOneDayShiftListOfUserShouldJoinDateTaskAndShiftUser() throws Exception {
        List<SchedulingShiftEntity> shifts = schedulingShiftDao.getOneDayShiftListOfUser(
                new SimpleDateFormat("yyyy-MM-dd").parse("2026-05-02"), 1001L);

        assertEquals(1, shifts.size());
        assertEquals(Long.valueOf(5001L), shifts.get(0).getId());
    }

    @Test
    public void listDateIdWithUnAssignedShiftsShouldUseSubquery() {
        List<Long> dateIds = schedulingShiftDao.listDateIdWithUnAssignedShifts(Arrays.asList(4001L, 4002L));

        assertEquals(2, dateIds.size());
        assertTrue(dateIds.contains(4001L));
        assertTrue(dateIds.contains(4002L));
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(excludeName = {
            "org.redisson.spring.starter.RedissonAutoConfiguration",
            "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration",
            "org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration",
            "org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration"
    })
    @MapperScan("com.dam.dao")
    static class DaoTestApplication {
    }
}
