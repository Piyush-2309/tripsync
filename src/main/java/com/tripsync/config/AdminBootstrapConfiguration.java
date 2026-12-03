package com.tripsync.config;

import com.tripsync.user.service.AdminBootstrapService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AdminBootstrapConfiguration {

    // Logger for recording bootstrap-related information if needed.
    private static final Logger log =
            LoggerFactory.getLogger(AdminBootstrapConfiguration.class);

    // Creates a CommandLineRunner bean.
    // Spring Boot executes its run() method after application startup.
    @Bean

    // This bean is created only when:
    // app.admin-bootstrap.enabled=true
    @ConditionalOnProperty(
            prefix = "app.admin-bootstrap",
            name = "enabled",
            havingValue = "true"
    )
    CommandLineRunner createInitialAdmin(

            // Service containing the actual admin creation logic.
            AdminBootstrapService adminBootstrapService,

            // Reads admin email from application properties or environment.
            // Defaults to an empty string if not configured.
            @Value("${app.admin-bootstrap.email:}") String email,

            // Reads admin password from configuration.
            @Value("${app.admin-bootstrap.password:}") String password,

            // Reads admin name; uses "TripSync Admin" as the default.
            @Value("${app.admin-bootstrap.full-name:TripSync Admin}")
            String fullName
    ) {

        // The code inside this lambda runs after the Spring application starts.
        return args ->
                adminBootstrapService.createInitialAdmin(
                        email, password, fullName
                );
    }
}
