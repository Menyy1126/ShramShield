package com.menix.backend.config;

import com.menix.backend.exception.DomainException;
import com.menix.backend.model.ActorPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@Profile("!demo")
public class UnavailablePrincipalProvider implements ActorPrincipalProvider {
    @Override
    public ActorPrincipal current(HttpServletRequest request) {
        throw new DomainException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                "A verified authenticated identity is required.");
    }
}
