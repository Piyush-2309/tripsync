package com.tripsync.email.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class EmailService {

    // Spring Boot automatically configures this using spring.mail properties.
    private final JavaMailSender mailSender;

    // Email address from which emails will be sent.
    @Value("${spring.mail.username}")
    private String fromEmail;


    /**
     * Sends an HTML email to the specified recipient.
     *
     * @param to       recipient's email address
     * @param subject  email subject
     * @param htmlBody HTML content of the email
     */
    public void sendHtmlEmail(
            String to,
            String subject,
            String htmlBody) {

        try {

            // Create a new email message.
            MimeMessage message = mailSender.createMimeMessage();

            // Helper simplifies configuring the email message.
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    false,
                    StandardCharsets.UTF_8.name()
            );

            // Set sender and recipient email addresses.
            helper.setFrom(fromEmail);
            helper.setTo(to);

            // Set the email subject.
            helper.setSubject(subject);

            // Set the email body.
            // true indicates that the content is HTML.
            helper.setText(htmlBody, true);

            // Send the email through Gmail SMTP.
            mailSender.send(message);

        } catch (MessagingException | MailException exception) {

            // Propagate the failure to the calling service.
            throw new IllegalStateException(
                    "Failed to send email to: " + to,
                    exception
            );
        }
    }
}
