package com.wskh.algo;

import com.dam.model.dto.scheduling_calculate.Employee;
import com.dam.model.dto.scheduling_calculate.Instance;
import com.dam.model.dto.scheduling_calculate.Solution;
import com.dam.model.dto.scheduling_calculate.Time;
import com.dam.model.dto.scheduling_calculate.TimeFrame;
import com.wskh.enums.AlgoEnum;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class IntelligentSchedulingPureAlgoTest {

    @Test
    public void solveGeneratesAndAssignsShiftForMinimalInstance() throws Exception {
        // 场景法：单天、单员工、客流完全可满足，用于验证最小可排班闭环。
        Solution solution = new IntelligentSchedulingPureAlgo()
                .solve(buildMinimalInstance(), AlgoEnum.PhaseOne.GOA, AlgoEnum.PhaseTwo.EASA, Collections.emptyMap());

        assertNotNull(solution);
        assertEquals(120, solution.getTotalMinute());
        assertEquals(120, solution.getTotalAssignedMinute());
        assertEquals(1.0, solution.getAllocationRatio(), 0.001);
        assertEquals(1, solution.getShiftListList().size());
        assertFalse(solution.getShiftListList().get(0).isEmpty());
        assertEquals(1, solution.getShiftPlanningListList().get(0).size());
        assertTrue(solution.getUnabsorbedShiftListList().get(0).isEmpty());
    }

    @Test
    public void solveHandlesTwoWorkDaysAndMultipleEmployees() throws Exception {
        // 场景法：多天、多员工，用于验证算法能够跨工作日生成并分配班次。
        Solution solution = new IntelligentSchedulingPureAlgo()
                .solve(buildTwoDayInstance(), AlgoEnum.PhaseOne.GOA, AlgoEnum.PhaseTwo.EASA, Collections.emptyMap());

        assertNotNull(solution);
        assertEquals(2, solution.getShiftListList().size());
        assertEquals(2, solution.getShiftPlanningListList().size());
        assertEquals(240, solution.getTotalMinute());
        assertEquals(240, solution.getTotalAssignedMinute());
        assertEquals(1.0, solution.getAllocationRatio(), 0.001);
        assertFalse(solution.getShiftPlanningListList().get(0).isEmpty());
        assertFalse(solution.getShiftPlanningListList().get(1).isEmpty());
        assertTrue(solution.getUnabsorbedShiftListList().get(0).isEmpty());
        assertTrue(solution.getUnabsorbedShiftListList().get(1).isEmpty());
    }

    @Test
    public void solveReturnsZeroAllocationWhenDayDoesNotNeedWork() throws Exception {
        // 边界值：当天不营业时没有时间段和客流，算法应返回 0 分钟而不是产生异常。
        Solution solution = new IntelligentSchedulingPureAlgo()
                .solve(buildNoWorkDayInstance(), AlgoEnum.PhaseOne.GOA, AlgoEnum.PhaseTwo.EASA, Collections.emptyMap());

        assertNotNull(solution);
        assertEquals(0, solution.getTotalMinute());
        assertEquals(0, solution.getTotalAssignedMinute());
        assertEquals(0.0, solution.getAllocationRatio(), 0.001);
        assertEquals(1, solution.getShiftListList().size());
        assertTrue(solution.getShiftListList().get(0).isEmpty());
        assertTrue(solution.getUnabsorbedShiftListList().get(0).isEmpty());
    }

    private Instance buildMinimalInstance() {
        Instance instance = new Instance();
        TimeFrame[] frames = new TimeFrame[]{
                new TimeFrame(new Time(9, 0), new Time(9, 30)),
                new TimeFrame(new Time(9, 30), new Time(10, 0)),
                new TimeFrame(new Time(10, 0), new Time(10, 30)),
                new TimeFrame(new Time(10, 30), new Time(11, 0))
        };
        instance.setTimeFramesEachDay(Collections.singletonList(frames));
        instance.setEmployeesRequiredArrEachDay(Collections.singletonList(new int[]{1, 1, 1, 1}));
        instance.setDoubleShiftTimeFramesEachDay(Collections.singletonList(new int[]{0, 3}));
        instance.setLunchFrames(Collections.singletonList(new int[]{99, 100}));
        instance.setDinnerFrames(Collections.singletonList(new int[]{99, 100}));
        instance.setWeekArr(new int[]{1});
        instance.setEmployees(new Employee[]{buildEmployee()});
        instance.setPositionConstraintArr(buildPositionConstraints());
        instance.setMinC(4);
        instance.setMaxC(4);
        instance.setIntervalC(1);
        instance.setMinuteEachC(30);
        instance.setMaxWorkCEachDay(8);
        instance.setMaxWorkCEachWeek(40);
        instance.setMaxContinuousWorkC(8);
        instance.setRestC(1);
        instance.setLunchC(1);
        instance.setDinnerC(1);
        return instance;
    }

    private Instance buildTwoDayInstance() {
        Instance instance = buildMinimalInstance();
        TimeFrame[] firstDayFrames = copyFrames(instance.getTimeFramesEachDay().get(0));
        TimeFrame[] secondDayFrames = copyFrames(instance.getTimeFramesEachDay().get(0));
        instance.setTimeFramesEachDay(Arrays.asList(firstDayFrames, secondDayFrames));
        instance.setEmployeesRequiredArrEachDay(Arrays.asList(new int[]{1, 1, 1, 1}, new int[]{1, 1, 1, 1}));
        instance.setDoubleShiftTimeFramesEachDay(Arrays.asList(new int[]{0, 3}, new int[]{0, 3}));
        instance.setLunchFrames(Arrays.asList(new int[]{99, 100}, new int[]{99, 100}));
        instance.setDinnerFrames(Arrays.asList(new int[]{99, 100}, new int[]{99, 100}));
        instance.setWeekArr(new int[]{1, 2});
        instance.setEmployees(new Employee[]{buildEmployee("id:1"), buildEmployee("id:2")});
        return instance;
    }

    private Instance buildNoWorkDayInstance() {
        Instance instance = buildMinimalInstance();
        instance.setTimeFramesEachDay(Collections.singletonList(null));
        instance.setEmployeesRequiredArrEachDay(Collections.singletonList(null));
        instance.setDoubleShiftTimeFramesEachDay(Collections.singletonList(null));
        instance.setLunchFrames(Collections.singletonList(new int[]{99, 100}));
        instance.setDinnerFrames(Collections.singletonList(new int[]{99, 100}));
        instance.setWeekArr(new int[]{1});
        return instance;
    }

    private Employee buildEmployee() {
        return buildEmployee("id:1");
    }

    private Employee buildEmployee(String id) {
        Employee employee = new Employee();
        employee.setId(id);
        employee.setPosition("1");
        return employee;
    }

    private TimeFrame[] copyFrames(TimeFrame[] frames) {
        TimeFrame[] copied = new TimeFrame[frames.length];
        for (int i = 0; i < frames.length; i++) {
            Time earliestTime = frames[i].getEarliestTime();
            Time latestTime = frames[i].getLatestTime();
            copied[i] = new TimeFrame(
                    new Time(earliestTime.getHour(), earliestTime.getMinute()),
                    new Time(latestTime.getHour(), latestTime.getMinute())
            );
        }
        return copied;
    }

    private HashSet<String>[] buildPositionConstraints() {
        HashSet<String>[] constraints = new HashSet[3];
        for (int i = 0; i < constraints.length; i++) {
            constraints[i] = new HashSet<>(Arrays.asList("1"));
        }
        return constraints;
    }
}
