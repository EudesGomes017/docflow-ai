package br.com.docflow.identity.infrastructure.web;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("oidc-local & !prod")
class IdentityController {
    @GetMapping("/api/v1/me")
    ResponseEntity<IdentityResponse> me(@AuthenticationPrincipal OidcUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new IdentityResponse(user.getSubject()));
    }

    @GetMapping("/api/v1/csrf")
    ResponseEntity<CsrfResponse> csrf(CsrfToken token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CsrfResponse(token.getHeaderName(), token.getToken()));
    }

    record IdentityResponse(String subject) {}
    record CsrfResponse(String headerName, String token) {}
}
