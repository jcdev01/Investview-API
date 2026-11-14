package jairo.investviewapi.config;

import jairo.investviewapi.repository.UserRepository;
import jairo.investviewapi.security.GoogleUserSyncFilter;
import jairo.investviewapi.security.RestAccessDeniedHandler;
import jairo.investviewapi.security.RestAuthenticationEntryPoint;
import jairo.investviewapi.service.GoogleUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@Profile("prod")
@RequiredArgsConstructor
public class ProdSecurityConfig {

    private final GoogleUserService googleUserService;
    private final UserRepository userRepository;
    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;
    private final RestAccessDeniedHandler restAccessDeniedHandler;

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${app.jwt.issuer}") String localIssuer) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(restAuthenticationEntryPoint)
                        .accessDeniedHandler(restAccessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/login", "/auth/refresh", "/auth/logout").permitAll()
                        .requestMatchers("/users/*/favorites/**").hasAnyRole("USER", "ADMIN")
                        .requestMatchers("/users/*/portfolio/**").hasAnyRole("USER", "ADMIN")
                        .requestMatchers("/users/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .addFilterAfter(
                        new GoogleUserSyncFilter(
                                googleUserService, userRepository, restAuthenticationEntryPoint, localIssuer),
                        BearerTokenAuthenticationFilter.class);
        return http.build();
    }
}
