package com.thecodereveal.shopease;

import com.stripe.Stripe;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Bean;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.List;

@SpringBootApplication
@EnableScheduling
public class ShopeaseApplication {

	@Value("${stripe.secret}")
	private String stripeSecret;

	@Value("${app.frontend-url:http://localhost:3000}")
	private String frontendUrl;

	public static void main(String[] args) {
		SpringApplication.run(
				ShopeaseApplication.class, args
		);
	}

	@PostConstruct
	public void init() {
		Stripe.apiKey = this.stripeSecret;
	}

	@Bean
	public CorsFilter corsFilter() {

		UrlBasedCorsConfigurationSource source =
				new UrlBasedCorsConfigurationSource();

		CorsConfiguration config =
				new CorsConfiguration();

		// Allow only the configured frontend
		config.setAllowedOrigins(
				List.of(frontendUrl)
		);

		// Required for OAuth2 session cookies
		config.setAllowCredentials(true);

		// Allowed request headers
		config.setAllowedHeaders(List.of(
				"Origin",
				"Content-Type",
				"Accept",
				"responseType",
				"Authorization",
				"x-authorization",
				"content-range",
				"range",
				"X-Requested-With"
		));

		// Allowed HTTP methods
		config.setAllowedMethods(List.of(
				"GET",
				"POST",
				"PUT",
				"OPTIONS",
				"DELETE",
				"PATCH"
		));

		// Headers required by frontend and React Admin
		config.setExposedHeaders(List.of(
				"X-Total-Count",
				"content-range",
				"Content-Type",
				"Accept",
				"X-Requested-With",
				"remember-me"
		));

		// Cache preflight response for one hour
		config.setMaxAge(3600L);

		source.registerCorsConfiguration(
				"/**", config
		);

		return new CorsFilter(source);
	}
}
