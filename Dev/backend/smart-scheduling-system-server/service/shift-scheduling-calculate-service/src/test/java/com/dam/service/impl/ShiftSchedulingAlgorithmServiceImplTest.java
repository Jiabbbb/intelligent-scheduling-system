package com.dam.service.impl;

import com.dam.exception.SSSException;
import com.dam.model.vo.scheduling_calculate_service.DateVo;
import com.dam.model.vo.scheduling_calculate_service.PassengerFlowVo;
import com.dam.model.vo.scheduling_calculate_service.SchedulingCalculateVo;
import com.wskh.enums.AlgoEnum;
import org.junit.Test;

import java.util.Collections;
import java.util.Map;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertEquals;

/**
 * 测试说明：Service 层单元测试，重点验证业务分支、数据组装和依赖调用。
 */
public class ShiftSchedulingAlgorithmServiceImplTest {

    private final ShiftSchedulingAlgorithmServiceImpl service = new ShiftSchedulingAlgorithmServiceImpl();

    @Test
    public void judgeSchedulingCalculateVoReturnsTrueForValidInput() {
        assertTrue(service.judgeWhetherSchedulingCalculateVoEffective(validCalculateVo()));
    }

    @Test(expected = SSSException.class)
    public void judgeSchedulingCalculateVoRejectsMissingTaskId() {
        SchedulingCalculateVo vo = validCalculateVo();
        vo.setTaskId(null);

        service.judgeWhetherSchedulingCalculateVoEffective(vo);
    }

    @Test(expected = SSSException.class)
    public void judgeSchedulingCalculateVoRejectsMissingRuleId() {
        SchedulingCalculateVo vo = validCalculateVo();
        vo.setSchedulingRuleId(null);

        service.judgeWhetherSchedulingCalculateVoEffective(vo);
    }

    @Test(expected = SSSException.class)
    public void judgeSchedulingCalculateVoRejectsEmptyPassengerFlow() {
        SchedulingCalculateVo vo = validCalculateVo();
        DateVo dateVo = validDateVo();
        dateVo.setPassengerFlowVoList(Collections.emptyList());
        vo.setDateVoList(Collections.singletonList(dateVo));

        service.judgeWhetherSchedulingCalculateVoEffective(vo);
    }

    @Test(expected = SSSException.class)
    public void judgeSchedulingCalculateVoRejectsMissingStepOneAlgorithm() {
        SchedulingCalculateVo vo = validCalculateVo();
        vo.setStepOneAlg(null);

        service.judgeWhetherSchedulingCalculateVoEffective(vo);
    }

    @Test(expected = SSSException.class)
    public void judgeSchedulingCalculateVoRejectsMissingStepTwoAlgorithm() {
        SchedulingCalculateVo vo = validCalculateVo();
        vo.setStepTwoAlg(null);

        service.judgeWhetherSchedulingCalculateVoEffective(vo);
    }

    @Test(expected = SSSException.class)
    public void judgeSchedulingCalculateVoRejectsMissingStepTwoParameters() {
        SchedulingCalculateVo vo = validCalculateVo();
        vo.setStepTwoAlgParam(null);

        service.judgeWhetherSchedulingCalculateVoEffective(vo);
    }

    @Test
    public void getPhaseTwoParameterReturnsEmptyMapForCurrentEasaImplementation() {
        Map<String, Object> parameter = service.getPhaseTwoParameter(validCalculateVo(), AlgoEnum.PhaseTwo.EASA);

        assertNotNull(parameter);
        assertTrue(parameter.isEmpty());
    }

    private SchedulingCalculateVo validCalculateVo() {
        SchedulingCalculateVo vo = new SchedulingCalculateVo();
        vo.setTaskId(1L);
        vo.setSchedulingRuleId(2L);
        vo.setStepOneAlg("GOA");
        vo.setStepTwoAlg("[\"heuristic\",\"EASA\"]");
        vo.setStepTwoAlgParam("{}");
        vo.setDateVoList(Collections.singletonList(validDateVo()));
        return vo;
    }

    private DateVo validDateVo() {
        DateVo dateVo = new DateVo();
        dateVo.setDate("2024/1/1");
        dateVo.setIsNeedWork(true);
        dateVo.setPassengerFlowVoList(Collections.singletonList(validPassengerFlowVo()));
        return dateVo;
    }

    private PassengerFlowVo validPassengerFlowVo() {
        PassengerFlowVo passengerFlowVo = new PassengerFlowVo();
        passengerFlowVo.setDate("2024/1/1");
        passengerFlowVo.setStartTime("09:00");
        passengerFlowVo.setEndTime("10:00");
        passengerFlowVo.setPassengerFlow(12.0);
        return passengerFlowVo;
    }
}
