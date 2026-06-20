package com.dam.service.impl;

import com.dam.model.vo.shiftScheduling.GanttShiftVo;
import com.dam.model.vo.shiftScheduling.GanttStatisticsVo;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;

/**
 * 测试说明：Service 层单元测试，重点验证业务分支、数据组装和依赖调用。
 */
public class SchedulingShiftServiceImplTest {

    private final SchedulingShiftServiceImpl service = new SchedulingShiftServiceImpl();

    @Test
    public void getGanttStatisticsVoCountsOnlyRootShiftsForWorkload() {
        GanttShiftVo first = shift("1", null, "101", 120, 0);
        GanttShiftVo firstMealSegment = shift("1|1", "1", "101", 30, 0);
        GanttShiftVo second = shift("2", null, "102", 180, 1);

        GanttStatisticsVo statistics = service.getGanttStatisticsVo(Arrays.asList(first, firstMealSegment, second));

        assertEquals(Integer.valueOf(2), statistics.getTotalShiftNum());
        assertEquals(Long.valueOf(300L), statistics.getTotalShiftMinute());
        assertEquals(Integer.valueOf(2), statistics.getStaffNum());
        assertEquals(Double.valueOf(150.0), statistics.getAverageWorkMinute());
        assertEquals(Integer.valueOf(2), statistics.getLunchPersonNum());
        assertEquals(Integer.valueOf(1), statistics.getDinnerPersonNum());
    }

    @Test
    public void getGanttStatisticsVoReturnsZeroAverageWhenNoStaffAssigned() {
        GanttShiftVo unassigned = shift("1", null, "", 60, 2);

        GanttStatisticsVo statistics = service.getGanttStatisticsVo(Arrays.asList(unassigned));

        assertEquals(Integer.valueOf(1), statistics.getTotalShiftNum());
        assertEquals(Integer.valueOf(0), statistics.getStaffNum());
        assertEquals(Double.valueOf(0.0), statistics.getAverageWorkMinute());
    }

    private GanttShiftVo shift(String id, String parent, String eid, int totalMinute, int mealType) {
        GanttShiftVo vo = new GanttShiftVo();
        vo.setId(id);
        vo.setParent(parent);
        vo.setEid(eid);
        vo.setTotalMinute(totalMinute);
        vo.setMealType(mealType);
        return vo;
    }
}
