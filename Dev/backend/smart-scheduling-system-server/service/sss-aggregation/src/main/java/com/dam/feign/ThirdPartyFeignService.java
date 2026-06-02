package com.dam.feign;

import com.dam.model.dto.third_party.EmailDto;
import com.dam.model.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 聚合启动模式下使用的第三方服务 Feign 契约。
 */
@FeignClient(value = "sss-third-party", url = "${aggregation.remote-url:}")
public interface ThirdPartyFeignService {

    @PostMapping("/thirdParty/mail/send")
    R send(@RequestBody EmailDto emailDto);
}
