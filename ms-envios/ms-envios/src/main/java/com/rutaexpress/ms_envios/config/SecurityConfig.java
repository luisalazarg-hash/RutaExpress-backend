
package com.rutaexpress.ms_envios.config;

import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final Set<String> SHIPMENT_AUTHORITIES =
            Set.of("ROLE_ADMIN", "ROLE_DESPACHADOR", "ROLE_CLIENTE");

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter rolesConverter =
                new JwtGrantedAuthoritiesConverter();

        rolesConverter.setAuthoritiesClaimName("roles");
        rolesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter jwtConverter =
                new JwtAuthenticationConverter();

        jwtConverter.setJwtGrantedAuthoritiesConverter(
                rolesConverter
        );

        return jwtConverter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter
    ) throws Exception {

        AccessDeniedHandler defaultHandler = new AccessDeniedHandlerImpl();

        return http

                .csrf(csrf -> csrf.disable())

                .exceptionHandling(exceptions -> exceptions
                        .accessDeniedHandler((request, response, exception) -> {
                            Authentication authentication =
                                    SecurityContextHolder.getContext().getAuthentication();

                            log.warn(
                                    "Access denied at shipments: method={}, path={}, authorities={}",
                                    request.getMethod(),
                                    request.getRequestURI(),
                                    authentication == null ? "none" : authentication.getAuthorities());

                            defaultHandler.handle(request, response, exception);
                        }))

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(
                                HttpMethod.OPTIONS, "/**"
                        ).permitAll()

                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/health/**"
                        ).permitAll()

                        .requestMatchers(
                                "/api/shipments",
                                "/api/shipments/**"
                        ).access((authenticationSupplier, context) -> {
                            Authentication authentication = authenticationSupplier.get();
                            var authorities = authentication == null
                                    ? java.util.List.<String>of()
                                    : authentication.getAuthorities().stream()
                                            .map(GrantedAuthority::getAuthority)
                                            .toList();
                            boolean allowed = authorities.stream()
                                    .anyMatch(SHIPMENT_AUTHORITIES::contains);

                            if (!allowed
                                    || HttpMethod.PATCH.matches(
                                            context.getRequest().getMethod())) {
                                log.warn(
                                        "Shipment authorization decision: method={}, path={}, authorities={}, granted={}",
                                        context.getRequest().getMethod(),
                                        context.getRequest().getRequestURI(),
                                        authorities,
                                        allowed);
                            }

                            return new AuthorizationDecision(allowed);
                        })

                        .anyRequest().authenticated()
                )

                .oauth2ResourceServer(oauth ->
                        oauth.jwt(jwt ->
                                jwt.jwtAuthenticationConverter(
                                        jwtAuthenticationConverter
                                )
                        )
                )

                .build();
    }
}
