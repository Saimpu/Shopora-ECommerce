package com.thecodereveal.shopease.auth.services;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.*;

import java.util.Locale;

@Service
public class EmailTransport {

    private static final Logger log =
            LoggerFactory.getLogger(EmailTransport.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final ObjectProvider<SesV2Client> sesClient;

    @Value("${app.mail.provider:smtp}")
    private String provider;

    @Value("${app.mail.sender}")
    private String sender;

    @Value("${app.mail.sender-name:Shopora}")
    private String senderName;

    public EmailTransport(
            ObjectProvider<JavaMailSender> mailSender,
            ObjectProvider<SesV2Client> sesClient) {
        this.mailSender = mailSender;
        this.sesClient = sesClient;
    }

    // Preserve the original method for existing callers.
    public void send(String recipient, String subject,
                     String content, boolean html) {
        sendMessage(recipient, subject,
                html ? null : content, html ? content : null);
    }

    // Send a single email with both plain-text and HTML alternatives.
    public void send(String recipient, String subject,
                     String plainText, String htmlContent) {
        sendMessage(recipient, subject, plainText, htmlContent);
    }

    private void sendMessage(String recipient, String subject,
                             String plainText, String htmlContent) {
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("Email recipient is missing");
        }
        if (plainText == null && htmlContent == null) {
            throw new IllegalArgumentException("Email content is missing");
        }

        switch (provider.toLowerCase(Locale.ROOT)) {
            case "ses" -> sendUsingSes(recipient, subject, plainText, htmlContent);
            case "smtp" -> sendUsingSmtp(recipient, subject, plainText, htmlContent);
            default -> throw new IllegalStateException("Unsupported email provider");
        }
    }

    private Content utf8Content(String value) {
        return Content.builder().data(value).charset("UTF-8").build();
    }

    private void sendUsingSes(String recipient, String subject,
                              String plainText, String htmlContent) {
        Body.Builder body = Body.builder();
        if (plainText != null) {
            body.text(utf8Content(plainText));
        }
        if (htmlContent != null) {
            body.html(utf8Content(htmlContent));
        }

        Message message = Message.builder()
                .subject(utf8Content(subject))
                .body(body.build())
                .build();

        SendEmailRequest request = SendEmailRequest.builder()
                .fromEmailAddress(sender)
                .destination(Destination.builder().toAddresses(recipient).build())
                .content(EmailContent.builder().simple(message).build())
                .build();

        SendEmailResponse response = sesClient.getObject().sendEmail(request);
        log.info("Email accepted by Amazon SES. Message ID: {}", response.messageId());
    }

    private void sendUsingSmtp(String recipient, String subject,
                               String plainText, String htmlContent) {
        try {
            JavaMailSender javaMailSender = mailSender.getObject();
            MimeMessage message = javaMailSender.createMimeMessage();

            boolean alternative = plainText != null && htmlContent != null;
            MimeMessageHelper helper =
                    new MimeMessageHelper(message, alternative, "UTF-8");

            helper.setFrom(sender, senderName);
            helper.setTo(recipient);
            helper.setSubject(subject);

            if (alternative) {
                helper.setText(plainText, htmlContent);
            } else if (htmlContent != null) {
                helper.setText(htmlContent, true);
            } else {
                helper.setText(plainText, false);
            }

            javaMailSender.send(message);
            log.info("Email accepted by SMTP");

        } catch (Exception e) {
            // Preserve exception propagation so the dispatcher can retry.
            throw new IllegalStateException("SMTP email sending failed", e);
        }
    }
}
