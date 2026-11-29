package com.healthconnect.laboratory.config;

import com.healthconnect.laboratory.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, JwtAuthenticationFilter jwtAuthenticationFilter) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/laboratory/patients/me/reports")
                        .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/laboratory/patients/*/reports")
                        .hasRole("DOCTOR")
                        .requestMatchers(HttpMethod.POST, "/api/laboratory/labs")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/laboratory/labs/*")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/laboratory/tests",
                                "/api/laboratory/tests/*")
                        .hasAnyRole("LAB_STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/laboratory/tests/*")
                        .hasAnyRole("LAB_STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/laboratory/bookings")
                        .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/laboratory/bookings/me")
                        .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/laboratory/bookings")
                        .hasAnyRole("LAB_STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/laboratory/tests/manage")
                        .hasAnyRole("LAB_STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/laboratory/bookings/*/status")
                        .hasAnyRole("LAB_STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/laboratory/bookings/*/reports")
                        .hasAnyRole("LAB_STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/laboratory/labs/**",
                                "/api/laboratory/tests/**")
                        .hasAnyRole("PATIENT", "DOCTOR", "LAB_STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/laboratory/bookings/**",
                                "/api/laboratory/reports/**")
                        .hasAnyRole("PATIENT", "DOCTOR", "LAB_STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/laboratory/patients/**")
                        .hasAnyRole("PATIENT", "DOCTOR", "LAB_STAFF", "ADMIN")
                        .anyRequest().denyAll())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
