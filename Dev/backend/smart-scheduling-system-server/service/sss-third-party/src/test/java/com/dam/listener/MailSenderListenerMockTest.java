package com.dam.listener;

import com.dam.model.dto.third_party.EmailDto;
import com.dam.service.EmailService;
import com.rabbitmq.client.Channel;
import org.junit.Before;
import org.junit.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 测试说明：测试 RabbitMQ 邮件监听器收到消息后是否调用邮件发送逻辑。
 */
public class MailSenderListenerMockTest {

    private EmailService emailService;
    private Channel channel;
    private MailSenderListener listener;

    @Before
    public void setUp() {
        emailService = mock(EmailService.class);
        channel = mock(Channel.class);
        listener = new MailSenderListener();
        ReflectionTestUtils.setField(listener, "emailService", emailService);
    }

    @Test
    public void handleMessageAcknowledgesRabbitMessageWhenMailSendSucceeds() throws Exception {
        EmailDto emailDto = new EmailDto("to@example.com", "subject", "content", 0);
        when(emailService.send(emailDto)).thenReturn(true);
        Message message = messageWithDeliveryTag(123L);

        listener.handleStockLockedRelease(emailDto, message, channel);

        verify(channel).basicAck(123L, false);
    }

    @Test
    public void handleMessageRejectsAndRequeuesWhenMailSendFails() throws Exception {
        EmailDto emailDto = new EmailDto("to@example.com", "subject", "content", 0);
        doThrow(new RuntimeException("mail failed")).when(emailService).send(emailDto);
        Message message = messageWithDeliveryTag(456L);

        listener.handleStockLockedRelease(emailDto, message, channel);

        verify(channel).basicReject(456L, true);
    }

    private Message messageWithDeliveryTag(long deliveryTag) {
        MessageProperties properties = new MessageProperties();
        properties.setDeliveryTag(deliveryTag);
        return new Message(new byte[0], properties);
    }
}
