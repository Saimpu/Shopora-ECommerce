package com.thecodereveal.shopease.auth.services;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceOrderNotificationTest {
    @Mock private JavaMailSender mailSender;
    @InjectMocks private EmailService service;

    @BeforeEach
    void configureService() {
        ReflectionTestUtils.setField(service, "sender", "orders@example.test");
        ReflectionTestUtils.setField(service, "frontendUrl", "https://shop.example.test");
    }

    @Test
    void escapesCustomerContentAndUsesOnlySafeTrackingLinks() throws Exception {
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);

        service.sendOrderNotification("customer@example.test", "<script>alert(1)</script>",
                "order-123", "ORDER_SHIPPED", new Date(), "SHIPPED", "CARD",
                new BigDecimal("1250.00"), List.of("<img src=x onerror=alert(1)> × 1"),
                "Courier", "track-123", "javascript:alert(1)", new Date(), null, null);

        verify(mailSender).send(message);
        String body = (String) message.getContent();
        assertTrue(body.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(body.contains("&lt;img src=x onerror=alert(1)&gt;"));
        assertTrue(body.contains("https://shop.example.test/account-details/orders?order=order-123"));
        assertFalse(body.contains("href=\"javascript:"));
    }
}
