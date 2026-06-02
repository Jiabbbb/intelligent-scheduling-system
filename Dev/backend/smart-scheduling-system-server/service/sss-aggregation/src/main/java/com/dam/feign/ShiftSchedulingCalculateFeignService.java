package com.dam.feign;

import com.dam.model.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Map;

/**
 * 聚合启动模式下使用的排班计算服务 Feign 契约。
 */
@FeignClient(value = "shift-scheduling-calculate-service", url = "${aggregation.remote-url:}")
public interface ShiftSchedulingCalculateFeignService {

    @PostMapping("/scheduling/shiftuser/listUserIdListIsBusy")
    R listUserIdIsBusy(@RequestBody Map<String, Object> params);

    @PostMapping("/scheduling/shiftuser/listUserIdByDateSegment")
    R listUserIdByDateSegment(@RequestBody Map<String, Object> paramMap);

    @RequestMapping("/scheduling/schedulingTask/getAllTaskNum")
    R getAllTaskNum();

    @PostMapping("/scheduling/shiftuser/listUserIdByWorkDate")
    R listUserIdByWorkDate(@RequestBody Map<String, Object> paramMap);

    @PostMapping("/scheduling/shiftuser/listStaffWorkDtoByWorkDate")
    R listStaffWorkDtoByWorkDate(@RequestBody Map<String, Object> paramMap);

    @PostMapping("/scheduling/schedulingdate/judgeOneDateIsRest")
    R judgeOneDateIsRest(@RequestBody Map<String, Object> paramMap);
}
