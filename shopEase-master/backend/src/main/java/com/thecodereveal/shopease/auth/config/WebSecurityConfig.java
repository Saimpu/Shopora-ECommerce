package com.thecodereveal.shopease.auth.config;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

@Configuration
@EnableWebSecurity
public class WebSecurityConfig {

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private JWTTokenHelper jwtTokenHelper;

    @Autowired
    private OAuth2AuthenticationFailureHandler oAuth2AuthenticationFailureHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http.csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())

                .authorizeHttpRequests(auth -> auth

                        // Internal error dispatches
                        .dispatcherTypeMatchers(
                                DispatcherType.ERROR
                        ).permitAll()

                        // Public authentication APIs
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/auth/verify",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password"
                        ).permitAll()

                        // Swagger documentation
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/v3/api-docs/**"
                        ).permitAll()

                        // Google OAuth2
                        .requestMatchers(
                                "/oauth2/authorization/**",
                                "/login/oauth2/code/**"
                        ).permitAll()

                        // The session-bound one-time code is the only public
                        // OAuth token-exchange entry point.
                        .requestMatchers(
                                HttpMethod.OPTIONS,
                                "/oauth2/exchange"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/oauth2/exchange"
                        ).permitAll()

                        .requestMatchers("/oauth2/success")
                        .authenticated()

                        // Everyone can view products and categories
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/products",
                                "/api/products/**",
                                "/api/category",
                                "/api/category/**"
                        ).permitAll()

                        // Only ADMIN can manage products and categories
                        .requestMatchers(
                                "/api/products",
                                "/api/products/**",
                                "/api/category",
                                "/api/category/**"
                        ).hasAuthority("ADMIN")

                        // Only ADMIN can manage image uploads
                        .requestMatchers(
                                "/api/file",
                                "/api/file/**"
                        ).hasAuthority("ADMIN")
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/webhook/stripe"
                        ).permitAll()

                        // Order administration is server-side ADMIN-only.
                        .requestMatchers("/api/admin/**").hasAuthority("ADMIN")
                        // Remaining APIs require authentication
                        .anyRequest().authenticated()
                )

                // Google OAuth2 login
                .oauth2Login(oauth2 -> oauth2
                        .defaultSuccessUrl("/oauth2/success", true)
                        .loginPage("/oauth2/authorization/google")
                        .failureHandler(oAuth2AuthenticationFailureHandler)
                )

                // Return 401 for unauthenticated API requests
                .exceptionHandling(exception -> exception
                        .defaultAuthenticationEntryPointFor(
                                new HttpStatusEntryPoint(
                                        HttpStatus.UNAUTHORIZED
                                ),
                                new AntPathRequestMatcher("/api/**")
                        )
                )

                // JWT authentication
                .addFilterBefore(
                        new JWTAuthenticationFilter(
                                jwtTokenHelper,
                                userDetailsService
                        ),
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager() {

        DaoAuthenticationProvider daoAuthenticationProvider =
                new DaoAuthenticationProvider();

        daoAuthenticationProvider.setUserDetailsService(
                userDetailsService
        );

        daoAuthenticationProvider.setPasswordEncoder(
                passwordEncoder()
        );

        return new ProviderManager(daoAuthenticationProvider);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {

        return PasswordEncoderFactories
                .createDelegatingPasswordEncoder();
    }
}
