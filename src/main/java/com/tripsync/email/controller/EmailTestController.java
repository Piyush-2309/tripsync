package com.tripsync.email.controller;

import com.tripsync.email.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/test-email")
public class EmailTestController {

    private final EmailService emailService;

    @PostMapping
    public ResponseEntity<String> sendTestEmail() {

        emailService.sendHtmlEmail(
                "patilpiyushanil23092006@gmail.com",
                "TripSync Email Test",
                """
                <h2>Hello!</h2>
                <p>Your TripSync email service is working.</p>
                """
        );

        return ResponseEntity.ok("Test email sent successfully");
    }
}