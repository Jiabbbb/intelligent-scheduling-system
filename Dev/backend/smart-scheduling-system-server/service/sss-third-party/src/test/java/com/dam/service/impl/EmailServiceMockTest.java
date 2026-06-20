package com.dam.service.impl;

import com.dam.config.mail.MailConfig;
import com.dam.exception.SSSException;
import com.dam.model.dto.third_party.EmailDto;
import org.junit.Before;
import org.junit.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.util.ReflectionTestUtils;

import javax.mail.internet.MimeMessage;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 测试说明：用 Mock 依赖验证邮件发送服务的成功和失败分支。
 */
public class EmailServiceMockTest {

    private JavaMailSenderImpl mailSender;
    private EmailServiceImpl emailService;

    @Before
    public void setUp() {
        MailConfig mailConfig = new MailConfig();
        mailConfig.setUsername("noreply@example.com");
        mailSender = mock(JavaMailSenderImpl.class);
        emailService = new EmailServiceImpl();
        ReflectionTestUtils.setField(emailService, "mailConfig", mailConfig);
        ReflectionTestUtils.setField(emailService, "mailSender", mailSender);
    }

    @Test
    public void sendSimpleMailReturnsTrueWhenSenderSucceeds() {
        // 正常等价类：type=0 表示纯文本邮件，应该封装 SimpleMailMessage 并调用发送器。
        boolean result = emailService.send(new EmailDto("to@example.com", "subject", "content", 0));

        assertTrue(result);
        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    public void sendHtmlMailReturnsTrueWhenSenderSucceeds() {
        // 正常等价类：type=1 表示 HTML 邮件，验证 MimeMessage 分支也能被覆盖。
        MimeMessage mimeMessage = new JavaMailSenderImpl().createMimeMessage();
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        boolean result = emailService.send(new EmailDto("to@example.com", "html subject", "<b>content</b>", 1));

        assertTrue(result);
        verify(mailSender).createMimeMessage();
        verify(mailSender).send(mimeMessage);
    }

    @Test(expected = SSSException.class)
    public void sendSimpleMailThrowsBusinessExceptionWhenSenderFails() {
        // 错误推测法：模拟 SMTP 发送失败，业务层应转换为 SSSException。
        doThrow(new RuntimeException("smtp failed")).when(mailSender).send(any(SimpleMailMessage.class));

        emailService.send(new EmailDto("to@example.com", "subject", "content", 0));
    }

    @Test
    public void sendReturnsFalseForUnsupportedMailType() {
        // 无效等价类：未知邮件类型不应调用真实发送器。
        assertFalse(emailService.send(new EmailDto("to@example.com", "subject", "content", 9)));
        verifyNoMoreInteractions(mailSender);
    }
}
