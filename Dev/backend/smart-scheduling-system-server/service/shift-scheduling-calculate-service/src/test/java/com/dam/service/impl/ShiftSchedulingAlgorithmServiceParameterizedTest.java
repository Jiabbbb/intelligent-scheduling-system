package com.dam.service.impl;

import com.dam.exception.SSSException;
import com.dam.model.vo.scheduling_calculate_service.DateVo;
import com.dam.model.vo.scheduling_calculate_service.PassengerFlowVo;
import com.dam.model.vo.scheduling_calculate_service.SchedulingCalculateVo;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Consumer;

/**
 * 测试说明：Service 参数化测试，用多组输入覆盖业务分支和边界情况。
 */
@RunWith(Parameterized.class)
public class ShiftSchedulingAlgorithmServiceParameterizedTest {

    private final String caseName;
    private final Consumer<SchedulingCalculateVo> invalidMutation;
    private final ShiftSchedulingAlgorithmServiceImpl service = new ShiftSchedulingAlgorithmServiceImpl();

    public ShiftSchedulingAlgorithmServiceParameterizedTest(String caseName,
                                                            Consumer<SchedulingCalculateVo> invalidMutation) {
        this.caseName = caseName;
        this.invalidMutation = invalidMutation;
    }

    @Parameterized.Parameters(name = "{index}: {0}")
    public static Collection<Object[]> data() {
        // 判定表：排班计算前置参数每缺一个关键条件，都应该被 Service 拦截。
        return Arrays.asList(new Object[][]{
                {"missing task id", (Consumer<SchedulingCalculateVo>) vo -> vo.setTaskId(null)},
                {"missing scheduling rule id", (Consumer<SchedulingCalculateVo>) vo -> vo.setSchedulingRuleId(null)},
                {"missing work date list", (Consumer<SchedulingCalculateVo>) vo -> vo.setDateVoList(null)},
                {"empty passenger flow", (Consumer<SchedulingCalculateVo>) vo -> {
                    DateVo dateVo = validDateVo();
                    dateVo.setPassengerFlowVoList(Collections.emptyList());
                    vo.setDateVoList(Collections.singletonList(dateVo));
                }},
                {"missing step one algorithm", (Consumer<SchedulingCalculateVo>) vo -> vo.setStepOneAlg(null)},
                {"missing step two algorithm", (Consumer<SchedulingCalculateVo>) vo -> vo.setStepTwoAlg(null)},
                {"missing step two parameters", (Consumer<SchedulingCalculateVo>) vo -> vo.setStepTwoAlgParam(null)}
        });
    }

    @Test(expected = SSSException.class)
    public void invalidSchedulingCalculateVoShouldBeRejected() {
        // 参数化异常断言：每组非法输入都应抛出统一业务异常。
        SchedulingCalculateVo vo = validCalculateVo();
        invalidMutation.accept(vo);

        service.judgeWhetherSchedulingCalculateVoEffective(vo);
    }

    @Override
    public String toString() {
        return caseName;
    }

    private static SchedulingCalculateVo validCalculateVo() {
        SchedulingCalculateVo vo = new SchedulingCalculateVo();
        vo.setTaskId(1L);
        vo.setSchedulingRuleId(2L);
        vo.setStepOneAlg("GOA");
        vo.setStepTwoAlg("[\"heuristic\",\"EASA\"]");
        vo.setStepTwoAlgParam("{}");
        vo.setDateVoList(Collections.singletonList(validDateVo()));
        return vo;
    }

    private static DateVo validDateVo() {
        DateVo dateVo = new DateVo();
        dateVo.setDate("2024/1/1");
        dateVo.setIsNeedWork(true);
        dateVo.setPassengerFlowVoList(Collections.singletonList(validPassengerFlowVo()));
        return dateVo;
    }

    private static PassengerFlowVo validPassengerFlowVo() {
        PassengerFlowVo passengerFlowVo = new PassengerFlowVo();
        passengerFlowVo.setDate("2024/1/1");
        passengerFlowVo.setStartTime("09:00");
        passengerFlowVo.setEndTime("10:00");
        passengerFlowVo.setPassengerFlow(12.0);
        return passengerFlowVo;
    }
}
