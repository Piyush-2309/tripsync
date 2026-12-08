
package com.tripsync.email.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

@Service
public class EmailService {

    private final RestClient restClient = RestClient.create();

    @Value("${app.email.resend.api-key}")
    private String apiKey;

    @Value("${app.email.resend.from}")
    private String fromEmail;

    public void sendHtmlEmail(String to, String subject, String htmlBody) {

        try {
            restClient.post()
                    .uri("https://api.resend.com/emails")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "from", fromEmail,
                            "to", List.of(to),
                            "subject", subject,
                            "html", htmlBody
                    ))
                    .retrieve()
                    .toBodilessEntity();

        } catch (RestClientResponseException exception) {
            throw new IllegalStateException(
                    "Resend API rejected the email request. HTTP "
                            + exception.getStatusCode().value()
                            + ": " + exception.getResponseBodyAsString(),
                    exception
            );

        } catch (RestClientException exception) {
            throw new IllegalStateException(
                    "Failed to communicate with Resend API.",
                    exception
            );
        }
    }
}
