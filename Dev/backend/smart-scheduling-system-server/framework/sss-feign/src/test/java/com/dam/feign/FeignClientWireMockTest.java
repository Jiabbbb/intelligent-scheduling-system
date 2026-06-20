package com.dam.feign;

import com.alibaba.fastjson.TypeReference;
import com.dam.model.dto.third_party.EmailDto;
import com.dam.model.result.R;
import com.github.tomakehurst.wiremock.client.WireMock;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.junit.Assert.assertEquals;

/**
 * 测试说明：用 WireMock 模拟远程服务，验证 Feign 请求路径、参数和响应解析契约。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(
        classes = FeignClientWireMockTest.FeignClientTestApplication.class,
        properties = {
                "aggregation.remote-url=http://localhost:${wiremock.server.port}",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.cloud.nacos.discovery.register-enabled=false",
                "spring.main.allow-bean-definition-overriding=true"
        }
)
@AutoConfigureWireMock(port = 0)
public class FeignClientWireMockTest {

    @Autowired
    private SystemFeignService systemFeignService;
    @Autowired
    private EnterpriseFeignService enterpriseFeignService;
    @Autowired
    private ShiftSchedulingCalculateFeignService shiftSchedulingCalculateFeignService;
    @Autowired
    private ThirdPartyFeignService thirdPartyFeignService;

    @Test
    public void systemFeignPostsUserIdsAndParsesMailList() {
        // 正常场景：验证 Feign 请求体、接口路径和返回数据解析是否一致。
        stubFor(post(urlPathEqualTo("/system/user/listAllMailByUserIdList"))
                .withRequestBody(equalToJson("[1,2]"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":200,\"message\":\"success\",\"mailList\":[\"a@example.com\",\"b@example.com\"]}")));

        R response = systemFeignService.listAllMailByUserIdList(Arrays.asList(1L, 2L));

        assertEquals(Integer.valueOf(200), response.getCode());
        List<String> mailList = response.getData("mailList", new TypeReference<List<String>>() {
        });
        assertEquals(Arrays.asList("a@example.com", "b@example.com"), mailList);
        verify(postRequestedFor(urlPathEqualTo("/system/user/listAllMailByUserIdList"))
                .withRequestBody(equalToJson("[1,2]")));
    }

    @Test
    public void systemFeignParsesEmptyMailListAsEmptyCollection() {
        // 边界值：远程服务返回空列表时，调用方不能把空结果误判为异常。
        stubFor(post(urlPathEqualTo("/system/user/listAllMailByUserIdList"))
                .withRequestBody(equalToJson("[]"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":200,\"message\":\"success\",\"mailList\":[]}")));

        R response = systemFeignService.listAllMailByUserIdList(Arrays.<Long>asList());

        assertEquals(Integer.valueOf(200), response.getCode());
        List<String> mailList = response.getData("mailList", new TypeReference<List<String>>() {
        });
        assertEquals(0, mailList.size());
        verify(postRequestedFor(urlPathEqualTo("/system/user/listAllMailByUserIdList"))
                .withRequestBody(equalToJson("[]")));
    }

    @Test
    public void enterpriseFeignSendsQueryParameterWhenCopyingSchedulingRule() {
        // 正常场景：验证 GET 查询参数能够被正确传递到企业服务。
        stubFor(get(urlPathEqualTo("/enterprise/schedulingrule/copySchedulingRule"))
                .withQueryParam("storeId", equalTo("100"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":200,\"message\":\"success\",\"ruleId\":9001}")));

        R response = enterpriseFeignService.copySchedulingRule(100L);

        assertEquals(Integer.valueOf(200), response.getCode());
        Long ruleId = response.getData("ruleId", new TypeReference<Long>() {
        });
        assertEquals(Long.valueOf(9001L), ruleId);
        verify(anyRequestedFor(urlPathEqualTo("/enterprise/schedulingrule/copySchedulingRule"))
                .withQueryParam("storeId", equalTo("100")));
    }

    @Test
    public void enterpriseFeignKeepsBusinessFailureCodeFromRemoteService() {
        // 错误推测法：远程 HTTP 成功但业务 code 失败，Feign 结果应保留业务失败信息。
        stubFor(get(urlPathEqualTo("/enterprise/schedulingrule/copySchedulingRule"))
                .withQueryParam("storeId", equalTo("999"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":201,\"message\":\"门店规则不存在\"}")));

        R response = enterpriseFeignService.copySchedulingRule(999L);

        assertEquals(Integer.valueOf(201), response.getCode());
        assertEquals("门店规则不存在", response.get("message"));
        verify(anyRequestedFor(urlPathEqualTo("/enterprise/schedulingrule/copySchedulingRule"))
                .withQueryParam("storeId", equalTo("999")));
    }

    @Test
    public void shiftSchedulingFeignPostsBusyUserQueryAndParsesUserIds() {
        // 正常场景：验证排班服务的忙碌员工查询参数和返回列表。
        stubFor(post(urlPathEqualTo("/scheduling/shiftuser/listUserIdListIsBusy"))
                .withRequestBody(equalToJson("{\"storeId\":100,\"shiftStartDate\":\"2026-05-12 09:00\",\"shiftEndDate\":\"2026-05-12 10:00\"}"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":200,\"message\":\"success\",\"userIdListIsBusy\":[7,8]}")));

        Map<String, Object> params = new HashMap<>();
        params.put("storeId", 100L);
        params.put("shiftStartDate", "2026-05-12 09:00");
        params.put("shiftEndDate", "2026-05-12 10:00");
        R response = shiftSchedulingCalculateFeignService.listUserIdIsBusy(params);

        assertEquals(Integer.valueOf(200), response.getCode());
        List<Long> userIdListIsBusy = response.getData("userIdListIsBusy", new TypeReference<List<Long>>() {
        });
        assertEquals(Arrays.asList(7L, 8L), userIdListIsBusy);
        verify(postRequestedFor(urlPathEqualTo("/scheduling/shiftuser/listUserIdListIsBusy")));
    }

    @Test
    public void thirdPartyFeignPostsEmailDtoToMailService() {
        // 正常场景：验证邮件 DTO 会完整序列化给第三方服务。
        stubFor(post(urlPathEqualTo("/thirdParty/mail/send"))
                .withRequestBody(equalToJson("{\"to\":\"staff@example.com\",\"subject\":\"排班通知\",\"content\":\"明日排班已发布\",\"type\":0}", true, true))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":200,\"message\":\"success\"}")));

        EmailDto emailDto = new EmailDto();
        emailDto.setTo("staff@example.com");
        emailDto.setSubject("排班通知");
        emailDto.setContent("明日排班已发布");
        emailDto.setType(0);
        R response = thirdPartyFeignService.send(emailDto);

        assertEquals(Integer.valueOf(200), response.getCode());
        verify(postRequestedFor(urlPathEqualTo("/thirdParty/mail/send"))
                .withRequestBody(equalToJson("{\"to\":\"staff@example.com\",\"subject\":\"排班通知\",\"content\":\"明日排班已发布\",\"type\":0}", true, true)));
    }

    @Test
    public void thirdPartyFeignReturnsFailureCodeWhenMailServiceRejectsRequest() {
        // 错误推测法：第三方邮件服务拒绝请求时，调用方应拿到原始业务错误码。
        stubFor(post(urlPathEqualTo("/thirdParty/mail/send"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":201,\"message\":\"邮件发送失败\"}")));

        EmailDto emailDto = new EmailDto();
        emailDto.setTo("bad@example.com");
        emailDto.setSubject("bad");
        emailDto.setContent("bad");
        emailDto.setType(0);
        R response = thirdPartyFeignService.send(emailDto);

        assertEquals(Integer.valueOf(201), response.getCode());
        assertEquals("邮件发送失败", response.get("message"));
        verify(postRequestedFor(urlPathEqualTo("/thirdParty/mail/send")));
    }

    @SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
    @EnableFeignClients(clients = {
            SystemFeignService.class,
            EnterpriseFeignService.class,
            ShiftSchedulingCalculateFeignService.class,
            ThirdPartyFeignService.class
    })
    static class FeignClientTestApplication {
    }
}
