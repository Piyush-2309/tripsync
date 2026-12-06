package com.tripsync.invitation.service;

import com.tripsync.email.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class InvitationEmailService {

    // Reusable service responsible for sending emails.
    private final EmailService emailService;

    // Frontend base URL, configured through application.properties.
    @Value("${app.invitation.base-url}")
    private String baseUrl;

    @Value("${app.invitation.expiration-hours:48}")
    private int expirationHours;

    /**
     * Sends a trip invitation email to the invited user.
     *
     * @param inviteeEmail recipient's email address
     * @param tripTitle    name of the trip
     * @param rawToken     original invitation token
     */
    public void sendInvitation(
            String inviteeEmail,
            String tripTitle,
            String rawToken
    ) {

        // Construct the frontend URL containing the invitation token.
        String invitationUrl = baseUrl
                + "/invitations/accept?token="
                + rawToken;

        // Prepare the HTML email content.
        String htmlBody = """
                <!DOCTYPE html>
                <html>
                <body style="font-family: Arial, sans-serif; color: #333;">

                    <h2>You have been invited to TripSync!</h2>

                    <p>
                        You have received an invitation to join the trip:
                    </p>

                    <h3>%s</h3>

                    <p>
                        Click the button below to review and accept
                        your invitation.
                    </p>

                    <a href="%s"
                       style="
                           display: inline-block;
                           padding: 12px 20px;
                           background-color: #2563eb;
                           color: white;
                           text-decoration: none;
                           border-radius: 5px;
                       ">
                        Accept Invitation
                    </a>

                    <p>
                            This invitation expires after %d hours.
                    </p>

                    <p>
                        If you were not expecting this invitation,
                        you can safely ignore this email.
                    </p>

                    <p>Thanks,<br>Team TripSync</p>

                </body>
                </html>
                """.formatted(
                escapeHtml(tripTitle),
                invitationUrl,
                expirationHours
        );

        // Delegate the actual email delivery to EmailService.
        emailService.sendHtmlEmail(
                inviteeEmail,
                "TripSync - Trip Invitation",
                htmlBody
        );
    }

    // Prevent HTML special characters in trip titles from being interpreted as markup.
    private String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}