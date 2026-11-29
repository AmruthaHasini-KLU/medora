package com.healthconnect.auth.config;

import com.healthconnect.auth.service.AuthService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AdminInitializer {

    @Bean
    CommandLineRunner initializeAdmin(AuthService authService) {
        return args -> authService.createInitialAdmin();
    }
}