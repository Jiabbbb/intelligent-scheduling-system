package com.dam.feign;

import com.dam.model.entity.system.UserEntity;
import com.dam.model.entity.system.UserRoleEntity;
import com.dam.model.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 聚合启动模式下使用的系统服务 Feign 契约。
 */
@FeignClient(value = "sss-system", url = "${aggregation.remote-url:}")
public interface SystemFeignService {

    @RequestMapping("/system/user/userInfoVo")
    R getUserInfoVoById(@RequestParam("id") Long id);

    @RequestMapping("/system/user/getUserById")
    R getUserById(@RequestParam("id") Long id);

    @PostMapping("/system/user/getUserMapByIdList")
    R getUserMapByIdList(@RequestBody List<Long> userIdList);

    @RequestMapping("/system/user/directSave")
    R directSave(@RequestBody UserEntity user);

    @RequestMapping("/system/userrole/save")
    R saveUserRole(@RequestBody UserRoleEntity userRole);

    @PostMapping("/system/user/getEnterpriseIdAndUserNumMap")
    R getEnterpriseIdAndUserNumMap(@RequestBody List<Long> enterpriseIdList);

    @PostMapping("/system/user/listUserInfoVoByUserIds")
    R listUserInfoVoByUserIds(@RequestBody List<Long> userIds);

    @PostMapping("/system/user/listUserByUserIds")
    R listUserByUserIds(@RequestBody List<Long> userIds);

    @GetMapping("/system/user/getUserListWithoutPosition")
    R getUserListWithoutPosition(@RequestParam("token") String token);

    @GetMapping("/system/user/getUserInfoVoListWithoutPosition")
    R getUserInfoVoListWithoutPosition(@RequestParam("token") String token);

    @PostMapping("/system/user/listAllMailByUserIdList")
    R listAllMailByUserIdList(@RequestBody List<Long> userIdList);

    @PostMapping("/system/user/getUserIdAndMailMapByUserIdList")
    R getUserIdAndMailMapByUserIdList(@RequestBody List<Long> userIdList);

    @GetMapping("/system/user/listUserByStoreId")
    R listUserByStoreId(@RequestParam("storeId") Long storeId);

    @GetMapping("/system/user/listUserEntityByStoreId")
    R listUserEntityByStoreId(@RequestParam("storeId") Long storeId);
}
