package rw.ulk.iokms.shared.adapter.in.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Every {@code /api} call needs a valid Keycloak access token (spec D1 §4, D8).
 *
 * <p>Stateless: no session and no cookie, so no CSRF token either. Only the health check is open,
 * for Docker. 401 and 403 answers use the same {@link ApiError} body as every other error.
 */
@Configuration
public class SecurityConfig {

  // HttpSecurity.build() declares Exception; Spring Security leaves no narrower choice
  @SuppressWarnings("PMD.SignatureDeclareThrowsException")
  @Bean
  SecurityFilterChain api(HttpSecurity http, ObjectMapper json) throws Exception {
    JwtAuthenticationConverter tokens = new JwtAuthenticationConverter();
    tokens.setJwtGrantedAuthoritiesConverter(new KeycloakRoles());
    AuthenticationEntryPoint unauthenticated =
        (request, response, problem) ->
            write(
                json,
                response,
                HttpStatus.UNAUTHORIZED,
                error(request, "UNAUTHENTICATED", "Sign in to continue"));
    AccessDeniedHandler denied =
        (request, response, problem) ->
            write(
                json,
                response,
                HttpStatus.FORBIDDEN,
                error(request, "FORBIDDEN", "You are not allowed to do this"));
    return http.csrf(csrf -> csrf.disable())
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(requests ->
            requests.requestMatchers("/actuator/health").permitAll().anyRequest().authenticated())
        .oauth2ResourceServer(server ->
            server
                .jwt(jwt -> jwt.jwtAuthenticationConverter(tokens))
                .authenticationEntryPoint(unauthenticated)
                .accessDeniedHandler(denied))
        .exceptionHandling(handling ->
            handling.authenticationEntryPoint(unauthenticated).accessDeniedHandler(denied))
        .build();
  }

  private static ApiError error(HttpServletRequest request, String code, String message) {
    return new ApiError(code, message, RequestIdFilter.of(request), List.of());
  }

  private static void write(
      ObjectMapper json, HttpServletResponse response, HttpStatus status, ApiError error)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    json.writeValue(response.getOutputStream(), error);
  }
}
