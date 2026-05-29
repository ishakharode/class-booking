package com.undoschool.booking.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI classBookingOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Class Offering Booking System API")
                        .description("""
                                Backend service for a global live-learning platform.
                                
                                **Timezone handling:** All times are stored as UTC internally.
                                Teachers submit times in their own timezone; parents see times
                                converted to their local timezone.
                                
                                **Concurrency:** Booking uses pessimistic locking at the DB level
                                to prevent double-bookings and race conditions.
                                
                                Pass `X-User-Id` header to identify the calling user.
                                """)
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("UndoSchool Engineering")
                                .email("hr@undoschool.com")))
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("Local dev")
                ));
    }
}
