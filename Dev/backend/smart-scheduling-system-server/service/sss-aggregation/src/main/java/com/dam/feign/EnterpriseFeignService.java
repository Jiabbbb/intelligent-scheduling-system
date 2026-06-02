package com.dam.feign;

import com.dam.model.entity.enterprise.UserPositionEntity;
import com.dam.model.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Map;

/**
 * 聚合启动模式下使用的企业服务 Feign 契约。
 * 原项目各子模块中同名接口源码被注释，聚合压测需要在本地恢复该契约。
 */
@FeignClient(value = "sss-enterprise", url = "${aggregation.remote-url:}")
public interface EnterpriseFeignService {

    @RequestMapping("/enterprise/enterprise/info/{id}")
    R getEnterpriseEntityById(@PathVariable("id") Long id);

    @RequestMapping("/enterprise/enterprise/getAllEnterpriseNum")
    R getAllEnterpriseNum();

    @RequestMapping("/enterprise/store/listAllStoreByAppointEnterpriseId")
    R listAllStoreByAppointEnterpriseId(@RequestParam("enterpriseId") Long enterpriseId);

    @RequestMapping("/enterprise/store/info/{id}")
    R getStoreEntityById(@PathVariable("id") Long id);

    @RequestMapping("/enterprise/store/getAllStoreNum")
    R getAllStoreNum();

    @PostMapping("/enterprise/store/getStoreMapByIdList")
    R getStoreMapByIdList(@RequestBody List<Long> storeIdList);

    @PostMapping("/enterprise/enterprise/getEnterpriseMapByIdList")
    R getEnterpriseMapByIdList(@RequestBody List<Long> enterpriseIdList);

    @RequestMapping("/enterprise/position/info/{id}")
    R getPositionEntityById(@PathVariable("id") Long id);

    @RequestMapping("/enterprise/position/listAllSonPosition")
    R listAllSonPosition(@RequestParam("storeId") Long storeId);

    @RequestMapping("/enterprise/position/getStoreIdAndPositionList")
    R getStoreIdAndPositionList(@RequestBody List<Long> storeIdList);

    @PostMapping("/enterprise/position/getPositionMapByIdList")
    R getPositionMapByIdList(@RequestBody List<Long> positionIdList);

    @PostMapping("/enterprise/userposition/getUserIdAndPositionIdMapByUserIdList")
    R getUserIdAndPositionIdMapByUserIdList(@RequestBody List<Long> userIdList);

    @RequestMapping("/enterprise/userposition/saveBatch")
    R saveUserPositionList(@RequestBody List<UserPositionEntity> userPositionList);

    @RequestMapping("/enterprise/userposition/infoByUserId")
    R infoUserPositionByUserId(@RequestParam("userId") Long userId);

    @RequestMapping("/enterprise/userposition/listUserIdList")
    List<Long> listUserIdList(@RequestParam("PositionIdList") List<Long> positionIdList);

    @RequestMapping("/enterprise/userposition/deleteUserPositionByUserIdList")
    R deleteUserPositionByUserIdList(@RequestBody List<Long> userIdList);

    @RequestMapping("/enterprise/schedulingrule/getSchedulingRuleVoByGiveStoreId")
    R getSchedulingRuleVoByGiveStoreId(@RequestParam("storeId") Long storeId);

    @RequestMapping("/enterprise/schedulingrule/copySchedulingRule")
    R copySchedulingRule(@RequestParam("storeId") Long storeId);

    @RequestMapping("/enterprise/schedulingrule/getSchedulingRuleVoById")
    R getSchedulingRuleVoById(@RequestParam("ruleId") Long ruleId);

    @RequestMapping("/enterprise/position/listByStoreId")
    R listByStoreId(@RequestParam("storeId") Long storeId);

    @PostMapping("/enterprise/position/listPositionListByPositionIdList")
    R listPositionListByPositionIdList(@RequestBody List<Long> positionIdList);

    @PostMapping("/enterprise/message/sendMesToUserList")
    R sendMesToUserList(@RequestBody Map<String, Object> paramMap);

    @PostMapping(path = "/enterprise/quartz/addJob")
    @ResponseBody
    R addJob(@RequestBody Map<String, Object> paramMap);

    @PostMapping(path = "/enterprise/quartz/deleteJob")
    @ResponseBody
    R deleteJob(@RequestBody Map<String, Object> paramMap);
}
