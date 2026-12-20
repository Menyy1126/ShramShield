package com.menix.backend.config;

import com.menix.backend.enums.ActorRole;
import com.menix.backend.exception.DomainException;
import com.menix.backend.model.ActorPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.net.InetAddress;

@Component
@Profile("demo")
public class DemoPrincipalProvider implements ActorPrincipalProvider {
    private final ActorRole role;
    @Value("${shramshield.demo.shared:false}") private boolean shared;
    @Value("${shramshield.demo.review-port:8082}") private int reviewPort;

    public DemoPrincipalProvider(@Value("${shramshield.demo.actor-role:WORKER}") ActorRole role) {
        this.role = role;
    }

    @Override
    public ActorPrincipal current(HttpServletRequest request) {
        try {
            if (!InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress()) {
                throw new DomainException(HttpStatus.FORBIDDEN, "DEMO_LOOPBACK_ONLY",
                        "The local demonstration profile accepts loopback requests only.");
            }
        } catch (java.net.UnknownHostException invalid) {
            throw new DomainException(HttpStatus.FORBIDDEN, "DEMO_LOOPBACK_ONLY",
                    "The local demonstration profile accepts loopback requests only.");
        }
        ActorRole localRole = shared ? (request.getLocalPort() == reviewPort ? ActorRole.COORDINATOR : ActorRole.WORKER) : role;
        return localRole == ActorRole.WORKER
                ? new ActorPrincipal("demo-worker-W001", ActorRole.WORKER, "W001", "A")
                : new ActorPrincipal("demo-coordinator-R01", localRole, null, "A");
    }
}
