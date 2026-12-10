package com.thecodereveal.shopease.auth.services;

import com.thecodereveal.shopease.auth.entities.User;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;


import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Service
public class EmailService {

    private static final Logger log =
            LoggerFactory.getLogger(EmailService.class);

    private final EmailTransport emailTransport;

    public EmailService(EmailTransport emailTransport) {
        this.emailTransport = emailTransport;
    }

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    // Registration verification email
    public String sendMail(User user) {

        String subject = "Verify your Shopora email address";

        String mailContent =
                "Hello " + user.getFirstName() + ",\n\n"
                        + "Your verification code is: "
                        + user.getVerificationCode() + "\n\n"
                        + "Please enter this code to verify your email.\n\n"
                        + "If you did not request this code, you can ignore this email.\n\n"
                        + "Regards,\nShopora";

        try {
            log.info("Sending registration verification email");
            emailTransport.send(user.getEmail(), subject, mailContent, false);

            log.info("Verification email accepted by email provider");

            return "Email sent successfully";

        } catch (Exception e) {

            log.error(
                    "Verification email failed. Error type: {}",
                    e.getClass().getSimpleName()
            );

            throw new RuntimeException(
                    "Failed to send verification email", e
            );
        }
    }

    // Password reset email
    public void sendPasswordResetMail(
            User user,
            String resetLink) {

        String content =
                "Hello " + user.getFirstName() + ",\n\n"
                        + "We received a password reset request "
                        + "for your Shopora account.\n\n"
                        + "Reset your password using this link:\n"
                        + resetLink + "\n\n"
                        + "This link expires in 15 minutes.\n\n"
                        + "If you did not request a password reset, "
                        + "please ignore this email.\n\n"
                        + "Regards,\nShopora";

        log.info("Sending password reset email");

        emailTransport.send(user.getEmail(), "Reset your Shopora password", content, false);

        log.info("Password reset email accepted by email provider");
    }

    // Order and refund notification emails
    public void sendOrderNotification(
            String recipient,
            String customerName,
            String orderId,
            String eventType,
            Date orderDate,
            String orderStatus,
            String paymentMethod,
            BigDecimal orderAmount,
            List<String> productSummary,
            String carrier,
            String trackingNumber,
            String trackingUrl,
            Date expectedDelivery,
            BigDecimal refundAmount,
            String refundStatus) throws Exception {

        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException(
                    "Notification recipient is missing"
            );
        }

        log.info(
                "Preparing order email. Order: {}, Event: {}",
                orderId,
                eventType
        );

        Map<String, String> titles = Map.ofEntries(
                Map.entry(
                        "ORDER_PLACED",
                        "Your order has been placed"
                ),
                Map.entry(
                        "PAYMENT_SUCCESS",
                        "Your payment was received"
                ),
                Map.entry(
                        "COD_CONFIRMED",
                        "Your cash-on-delivery order is confirmed"
                ),
                Map.entry(
                        "ORDER_SHIPPED",
                        "Your order has shipped"
                ),
                Map.entry(
                        "ORDER_DELIVERED",
                        "Your order was delivered"
                ),
                Map.entry(
                        "ORDER_CANCELLED",
                        "Your order was cancelled"
                ),
                Map.entry(
                        "REFUND_INITIATED",
                        "Your refund is being processed"
                ),
                Map.entry(
                        "REFUND_COMPLETED",
                        "Your refund is complete"
                ),
                Map.entry(
                        "REFUND_FAILED",
                        "Your refund needs attention"
                ),
                Map.entry(
                        "DELIVERY_DATE_UPDATED",
                        "Your delivery estimate changed"
                )
        );

        String title = titles.getOrDefault(
                eventType,
                "Shopora order update"
        );

        String safeName = escapeHtml(
                customerName == null
                        ? "Shopora customer"
                        : customerName
        );

        String safeOrderId = escapeHtml(orderId);

        StringBuilder details = new StringBuilder();

        details.append("<p><strong>Order:</strong> ")
                .append(safeOrderId)
                .append("</p>");

        if (orderDate != null) {

            details.append("<p><strong>Order date:</strong> ")
                    .append(escapeHtml(
                            new SimpleDateFormat("d MMM yyyy")
                                    .format(orderDate)
                    ))
                    .append("</p>");
        }

        details.append("<p><strong>Order status:</strong> ")
                .append(escapeHtml(orderStatus))
                .append("</p>");

        details.append("<p><strong>Payment method:</strong> ")
                .append(escapeHtml(paymentMethod))
                .append("</p>");

        details.append("<p><strong>Order total:</strong> INR ")
                .append(orderAmount == null
                        ? "—"
                        : escapeHtml(orderAmount.toPlainString()))
                .append("</p>");

        // Product details
        if (productSummary != null && !productSummary.isEmpty()) {

            details.append("<p><strong>Items</strong></p><ul>");

            for (String item : productSummary) {

                details.append("<li>")
                        .append(escapeHtml(item))
                        .append("</li>");
            }

            details.append("</ul>");
        }

        // Delivery partner
        if (carrier != null && !carrier.isBlank()) {

            details.append("<p><strong>Delivery partner:</strong> ")
                    .append(escapeHtml(carrier))
                    .append("</p>");
        }

        // Shipment tracking number
        if (trackingNumber != null && !trackingNumber.isBlank()) {

            details.append("<p><strong>Tracking number:</strong> ")
                    .append(escapeHtml(trackingNumber))
                    .append("</p>");
        }

        // Shipment tracking link
        String safeTrackingUrl = safeHttpUrl(trackingUrl);

        if (safeTrackingUrl != null) {

            details.append("<p><a href=\"")
                    .append(escapeHtml(safeTrackingUrl))
                    .append("\">Track your package</a></p>");
        }

        // Expected delivery date
        if (expectedDelivery != null) {

            details.append("<p><strong>Estimated delivery:</strong> ")
                    .append(new SimpleDateFormat("d MMM yyyy")
                            .format(expectedDelivery))
                    .append("</p>");
        }

        // Refund details
        if (refundAmount != null) {

            details.append("<p><strong>Refund:</strong> INR ")
                    .append(escapeHtml(refundAmount.toPlainString()))
                    .append(" (")
                    .append(escapeHtml(
                            refundStatus == null
                                    ? "PENDING"
                                    : refundStatus
                    ))
                    .append(")</p>");
        }

        // Frontend order details link
        String safeFrontend = safeHttpUrl(frontendUrl);

        if (safeFrontend == null) {
            safeFrontend = "http://localhost:3000";
        }

        String orderLink =
                safeFrontend.replaceAll("/+$", "")
                        + "/account-details/orders?order="
                        + URLEncoder.encode(
                        orderId,
                        StandardCharsets.UTF_8
                );

        // HTML email template
        String htmlContent =
                "<!doctype html>"
                        + "<html>"
                        + "<body style='margin:0;"
                        + "background:#f5f5f4;"
                        + "font-family:Arial,sans-serif;"
                        + "color:#1c1917'>"

                        + "<div style='max-width:600px;"
                        + "margin:24px auto;"
                        + "background:#fff;"
                        + "border-radius:16px;"
                        + "overflow:hidden'>"

                        + "<header style='padding:24px 28px;"
                        + "background:#18181b;"
                        + "color:#fff;"
                        + "font-weight:700'>"
                        + "Shopora</header>"

                        + "<main style='padding:28px'>"

                        + "<h1 style='font-size:22px;"
                        + "margin:0 0 12px'>"
                        + escapeHtml(title)
                        + "</h1>"

                        + "<p>Hello " + safeName + ",</p>"

                        + "<p>Here is the latest update for your order.</p>"

                        + details

                        + "<p style='margin-top:28px'>"

                        + "<a href=\"" + escapeHtml(orderLink) + "\""

                        + " style='display:inline-block;"
                        + "padding:12px 18px;"
                        + "background:#18181b;"
                        + "color:#fff;"
                        + "text-decoration:none;"
                        + "border-radius:8px'>"

                        + "View order details</a></p>"

                        + "<p>Thank you,</p><p>Shopora Team</p>"
                        + "</main></div></body></html>";

        // Plain-text alternative containing the same order information.
        StringBuilder plain = new StringBuilder()
                .append(title).append("\n\n")
                .append("Hello ")
                .append(customerName == null ? "Shopora customer" : customerName)
                .append(",\n\n")
                .append("Here is the latest update for your order.\n\n")
                .append("Order: ").append(textValue(orderId)).append("\n");

        if (orderDate != null) {
            plain.append("Order date: ")
                    .append(new SimpleDateFormat("d MMM yyyy").format(orderDate))
                    .append("\n");
        }

        plain.append("Order status: ").append(textValue(orderStatus)).append("\n")
                .append("Payment method: ").append(textValue(paymentMethod)).append("\n")
                .append("Order total: INR ")
                .append(orderAmount == null ? "—" : orderAmount.toPlainString())
                .append("\n");

        if (productSummary != null && !productSummary.isEmpty()) {
            plain.append("\nItems:\n");
            for (String item : productSummary) {
                plain.append("- ").append(textValue(item)).append("\n");
            }
        }

        if (carrier != null && !carrier.isBlank()) {
            plain.append("Delivery partner: ").append(carrier).append("\n");
        }

        if (trackingNumber != null && !trackingNumber.isBlank()) {
            plain.append("Tracking number: ").append(trackingNumber).append("\n");
        }

        if (safeTrackingUrl != null) {
            plain.append("Track your package: ").append(safeTrackingUrl).append("\n");
        }

        if (expectedDelivery != null) {
            plain.append("Estimated delivery: ")
                    .append(new SimpleDateFormat("d MMM yyyy").format(expectedDelivery))
                    .append("\n");
        }

        if (refundAmount != null) {
            plain.append("Refund: INR ").append(refundAmount.toPlainString())
                    .append(" (").append(refundStatus == null ? "PENDING" : refundStatus)
                    .append(")\n");
        }

        plain.append("\nView order details: ").append(orderLink)
                .append("\n\nThank you,\nShopora Team");

        // Send email through configured provider
        log.info(
                "Sending order email through configured provider. Order: {}, Event: {}",
                orderId,
                eventType
        );

        try {

            emailTransport.send(recipient, "Shopora: " + title, plain.toString(), htmlContent);

            log.info(
                    "Order email accepted by email provider. Order: {}, Event: {}",
                    orderId,
                    eventType
            );

        } catch (Exception exception) {

            log.error(
                    "Order email failed. Order: {}, Event: {}, Error: {}",
                    orderId,
                    eventType,
                    exception.getClass().getSimpleName()
            );

            // Pass the exception to the dispatcher
            // so the notification can be retried.
            throw exception;
        }
    }

    // Validate HTTP and HTTPS URLs
    private String safeHttpUrl(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        try {

            URI uri = URI.create(value.trim());

            if (uri.getHost() == null
                    || uri.getUserInfo() != null
                    || !("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))) {

                return null;
            }

            return uri.toASCIIString();

        } catch (IllegalArgumentException ignored) {

            return null;
        }
    }

    private String textValue(String value) {
        return value == null ? "" : value;
    }

    // Prevent HTML injection
    private String escapeHtml(String value) {

        return value == null ? "" : value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
