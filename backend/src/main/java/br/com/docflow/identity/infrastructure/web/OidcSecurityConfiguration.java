package br.com.docflow.identity.infrastructure.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Configuration(proxyBeanMethods = false)
@Profile("oidc-local & !prod")
class OidcSecurityConfiguration {
    private static final String ISSUER = "http://auth.localhost:8081";
    private static final String LOGIN = "/api/oauth2/authorization";
    private static final String CALLBACK = "/api/login/oauth2/code";
    private static final String REGISTRATION = "zitadel";
    private static final String ME = "/api/v1/me";

    @Bean
    ClientRegistrationRepository localIdentityClient(
            @Value("${docflow.oidc.client-id}") String clientId,
            @Value("${docflow.oidc.client-secret}") String clientSecret,
            @Value("${docflow.oidc.docker-backchannel:false}") boolean dockerBackchannel) {
        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw new IllegalStateException("Local OIDC requires a client identifier and secret");
        }
        String backchannel = dockerBackchannel ? "http://traefik:8083" : ISSUER;
        var registration = ClientRegistration.withRegistrationId(REGISTRATION)
                .clientId(clientId)
                .clientSecret(clientSecret)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .clientSettings(ClientRegistration.ClientSettings.builder().requireProofKey(true).build())
                .redirectUri("http://app.localhost:8081" + CALLBACK + "/" + REGISTRATION)
                .scope("openid", "profile", "email")
                .issuerUri(ISSUER)
                .authorizationUri(ISSUER + "/oauth/v2/authorize")
                .tokenUri(backchannel + "/oauth/v2/token")
                .jwkSetUri(backchannel + "/oauth/v2/keys")
                .userInfoUri(backchannel + "/oidc/v1/userinfo")
                .userNameAttributeName("sub")
                .build();
        return new InMemoryClientRegistrationRepository(registration);
    }

    @Bean
    @Order(1)
    SecurityFilterChain identitySecurity(HttpSecurity http, ClientRegistrationRepository clients, Environment environment) {
        var paths = PathPatternRequestMatcher.withDefaults();
        return http.securityMatcher("/api/**")
                .requestCache(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(UNAUTHORIZED)))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, LOGIN + "/" + REGISTRATION,
                                CALLBACK + "/" + REGISTRATION).permitAll()
                        .requestMatchers(HttpMethod.GET, ME, "/api/v1/csrf").authenticated()
                        .anyRequest().denyAll())
                .sessionManagement(session -> session.sessionFixation(fixation -> fixation.changeSessionId()))
                .oauth2Login(oidc -> oidc.clientRegistrationRepository(clients)
                        .authorizedClientRepository(new HttpSessionOAuth2AuthorizedClientRepository())
                        .authorizationEndpoint(endpoint -> endpoint.baseUri(LOGIN))
                        .redirectionEndpoint(endpoint -> endpoint.baseUri(CALLBACK + "/*"))
                        .defaultSuccessUrl(ME, true)
                        .failureHandler((request, response, exception) -> response.setStatus(401)))
                .logout(logout -> {
                    logout.logoutRequestMatcher(paths.matcher(HttpMethod.POST, "/api/logout"))
                            .invalidateHttpSession(true)
                            .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204));
                    if (!environment.matchesProfiles("persistence")) {
                        logout.deleteCookies("JSESSIONID");
                    }
                })
                .build();
    }
}
