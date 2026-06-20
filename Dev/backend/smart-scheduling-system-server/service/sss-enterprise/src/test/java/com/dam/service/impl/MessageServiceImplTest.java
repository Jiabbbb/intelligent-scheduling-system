package com.dam.service.impl;

import com.dam.feign.SystemFeignService;
import com.dam.feign.ThirdPartyFeignService;
import com.dam.model.dto.third_party.EmailDto;
import com.dam.model.entity.enterprise.MessageEntity;
import com.dam.model.entity.system.UserEntity;
import com.dam.model.enums.ResultCodeEnum;
import com.dam.model.result.R;
import com.dam.model.vo.enterprise.MessageItemVo;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 测试说明：Service 层单元测试，重点验证业务分支、数据组装和依赖调用。
 */
public class MessageServiceImplTest {

    private MessageServiceImpl service;
    private SystemFeignService systemFeignService;
    private ThirdPartyFeignService thirdPartyFeignService;

    @Before
    public void setUp() {
        service = new MessageServiceImpl();
        systemFeignService = mock(SystemFeignService.class);
        thirdPartyFeignService = mock(ThirdPartyFeignService.class);
        ReflectionTestUtils.setField(service, "systemFeignService", systemFeignService);
        ReflectionTestUtils.setField(service, "thirdPartyFeignService", thirdPartyFeignService);
    }

    @Test
    public void sendMailMessageSendsOnlyLegalMailAddresses() {
        // 等价类：合法邮箱应发送，非法邮箱应跳过。
        when(systemFeignService.listAllMailByUserIdList(Arrays.asList(1L, 2L)))
                .thenReturn(R.ok().addData("mailList", Arrays.asList("staff@example.com", "bad-mail")));

        service.sendMailMessage(Arrays.asList(1L, 2L), "schedule notice", "schedule published", 0);

        ArgumentCaptor<EmailDto> captor = ArgumentCaptor.forClass(EmailDto.class);
        verify(thirdPartyFeignService).send(captor.capture());
        assertEquals("staff@example.com", captor.getValue().getTo());
        assertEquals("schedule notice", captor.getValue().getSubject());
        assertEquals("schedule published", captor.getValue().getContent());
        assertEquals(Integer.valueOf(0), captor.getValue().getType());
    }

    @Test
    public void sendMailMessageSendsEveryLegalAddressFromRemoteResult() {
        // 边界/等价类组合：多个合法邮箱都要发送，不能只发送第一条。
        when(systemFeignService.listAllMailByUserIdList(Arrays.asList(1L, 2L)))
                .thenReturn(R.ok().addData("mailList", Arrays.asList("a@example.com", "b@example.com")));

        service.sendMailMessage(Arrays.asList(1L, 2L), "schedule notice", "schedule published", 0);

        ArgumentCaptor<EmailDto> captor = ArgumentCaptor.forClass(EmailDto.class);
        verify(thirdPartyFeignService, times(2)).send(captor.capture());
        assertEquals("a@example.com", captor.getAllValues().get(0).getTo());
        assertEquals("b@example.com", captor.getAllValues().get(1).getTo());
    }

    @Test
    public void sendMailMessageDoesNotSendWhenSystemFeignFails() {
        // 错误推测法：系统服务获取邮箱失败时，不应继续调用第三方邮件服务。
        when(systemFeignService.listAllMailByUserIdList(Arrays.asList(1L, 2L)))
                .thenReturn(R.error(ResultCodeEnum.Feign_ERROR));

        service.sendMailMessage(Arrays.asList(1L, 2L), "schedule notice", "schedule published", 0);

        verify(thirdPartyFeignService, never()).send(any(EmailDto.class));
    }

    @Test
    public void sendMailMessageDoesNotSendWhenRemoteMailListIsEmpty() {
        // 边界值：远程返回空邮箱列表时，邮件发送次数应为 0。
        when(systemFeignService.listAllMailByUserIdList(Collections.singletonList(1L)))
                .thenReturn(R.ok().addData("mailList", Collections.emptyList()));

        service.sendMailMessage(Collections.singletonList(1L), "schedule notice", "schedule published", 0);

        verify(thirdPartyFeignService, never()).send(any(EmailDto.class));
    }

    @Test
    public void buildMessageItemVoListUsesSystemUserMapAndRobotFallback() {
        // 白盒分支：发布人存在时取用户信息，发布人为 -1 时使用系统默认“小智”。
        MessageEntity managerMessage = new MessageEntity();
        managerMessage.setId(10L);
        managerMessage.setPublishUserId(6L);
        managerMessage.setPublishTime(new Date());
        MessageEntity robotMessage = new MessageEntity();
        robotMessage.setId(11L);
        robotMessage.setPublishUserId(-1L);
        robotMessage.setPublishTime(new Date());

        UserEntity user = new UserEntity();
        user.setUsername("manager6");
        user.setName("门店经理");
        user.setAvatar("avatar.png");
        Map<Long, UserEntity> userMap = new HashMap<>();
        userMap.put(6L, user);
        when(systemFeignService.getUserMapByIdList(Collections.singletonList(6L)))
                .thenReturn(R.ok().addData("idAndUserEntityMap", userMap));

        List<MessageItemVo> result = service.buildMessageItemVoList(Arrays.asList(managerMessage, robotMessage));

        assertEquals("manager6", result.get(0).getPublishUsername());
        assertEquals("门店经理", result.get(0).getPublishName());
        assertEquals("小智", result.get(1).getPublishUsername());
        assertEquals("小智", result.get(1).getPublishName());
    }
}
