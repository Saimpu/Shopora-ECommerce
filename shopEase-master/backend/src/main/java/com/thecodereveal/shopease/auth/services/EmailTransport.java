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

    public EmailTransport(
            ObjectProvider<JavaMailSender> mailSender,
            ObjectProvider<SesV2Client> sesClient) {

        this.mailSender = mailSender;
        this.sesClient = sesClient;
    }

    public void send(
            String recipient,
            String subject,
            String content,
            boolean html) {

        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException(
                    "Email recipient is missing"
            );
        }

        switch (provider.toLowerCase(java.util.Locale.ROOT)) {

            case "ses" ->
                    sendUsingSes(recipient, subject, content, html);

            case "smtp" ->
                    sendUsingSmtp(recipient, subject, content, html);

            default ->
                    throw new IllegalStateException(
                            "Unsupported email provider"
                    );
        }
    }

    private void sendUsingSes(
            String recipient,
            String subject,
            String content,
            boolean html) {

        Content emailContent = Content.builder()
                .data(content)
                .charset("UTF-8")
                .build();

        Body body = html
                ? Body.builder().html(emailContent).build()
                : Body.builder().text(emailContent).build();

        Message message = Message.builder()
                .subject(Content.builder()
                        .data(subject)
                        .charset("UTF-8")
                        .build())
                .body(body)
                .build();

        SendEmailRequest request = SendEmailRequest.builder()
                .fromEmailAddress(sender)
                .destination(Destination.builder()
                        .toAddresses(recipient)
                        .build())
                .content(EmailContent.builder()
                        .simple(message)
                        .build())
                .build();

        SendEmailResponse response =
                sesClient.getObject().sendEmail(request);

        log.info("Email accepted by Amazon SES. Message ID: {}",
                response.messageId());
    }

    private void sendUsingSmtp(
            String recipient,
            String subject,
            String content,
            boolean html) {

        try {

            JavaMailSender javaMailSender =
                    mailSender.getObject();

            MimeMessage message =
                    javaMailSender.createMimeMessage();

            MimeMessageHelper helper =
                    new MimeMessageHelper(message, "UTF-8");

            helper.setFrom(sender);
            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(content, html);

            javaMailSender.send(message);

            log.info("Email accepted by SMTP");

        } catch (Exception e) {

            throw new IllegalStateException(
                    "SMTP email sending failed", e
            );
        }
    }
}