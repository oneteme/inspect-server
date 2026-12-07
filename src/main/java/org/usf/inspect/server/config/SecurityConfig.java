package org.usf.inspect.server.config;

import static org.springframework.security.config.Customizer.withDefaults;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer.FrameOptionsConfig;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 
 * @author u$f
 *
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {
	
    @Bean
    @Order(1)
    @ConditionalOnProperty(name = "spring.security.enabled", havingValue = "true")
    public SecurityFilterChain basicSecurityFilterChain(HttpSecurity http, JdbcTemplate jdbc) {
    	 var provider = new NamespaceAuthenticationCacheProvider(jdbc, passwordEncoder()); 
	    var manager = new ProviderManager(provider); 
    	return http
    			.csrf(AbstractHttpConfigurer::disable)
    			.cors(withDefaults())
    			.securityMatcher("/v5/trace/**")
    			.authenticationManager(manager)
    			.httpBasic(withDefaults())
    			.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
    			.build();
    }
    
	@Bean
    @Order(2)
	@ConditionalOnProperty(name = "spring.security.enabled", havingValue = "true")
	SecurityFilterChain jwtSecurityFilterChain(HttpSecurity http)  {
		return http
				.csrf(AbstractHttpConfigurer::disable)
				.cors(withDefaults())
				.headers(headers -> headers.frameOptions(FrameOptionsConfig::sameOrigin)) //H2 frames
				.oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()))
				.authorizeHttpRequests(auth-> auth
						.requestMatchers("/public/**", "/h2/**", "/actuator/**", "/v4/trace/**").permitAll()
						.anyRequest().authenticated())
				.build();
	}
	
	@Bean
	@ConditionalOnProperty(name = "spring.security.enabled", havingValue = "false", matchIfMissing = true)
	public SecurityFilterChain noSecurityFilterChain(HttpSecurity http)  {
	    return http
	    		.csrf(AbstractHttpConfigurer::disable)
	    		.headers(headers -> headers.frameOptions(FrameOptionsConfig::sameOrigin)) //H2 frames
	    		.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
				.build();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}