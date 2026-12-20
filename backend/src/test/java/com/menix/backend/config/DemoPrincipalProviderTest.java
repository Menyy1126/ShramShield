package com.menix.backend.config;

import com.menix.backend.enums.ActorRole;
import com.menix.backend.exception.DomainException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;

class DemoPrincipalProviderTest {
    private final DemoPrincipalProvider provider = new DemoPrincipalProvider(ActorRole.WORKER);

    @Test
    void demoIdentityIsRestrictedToLoopbackAndCannotBeSelectedByHeaders() {
        MockHttpServletRequest local = new MockHttpServletRequest();
        local.setRemoteAddr("127.0.0.1");
        local.addHeader("X-Actor-Role", "COORDINATOR");
        local.addHeader("X-Worker-ID", "W002");
        assertEquals("W001", provider.current(local).workerId());
        assertEquals(ActorRole.WORKER, provider.current(local).role());

        HttpServletRequest remote = new MockHttpServletRequest();
        ((MockHttpServletRequest) remote).setRemoteAddr("203.0.113.10");
        DomainException denied = assertThrows(DomainException.class, () -> provider.current(remote));
        assertEquals("DEMO_LOOPBACK_ONLY", denied.code());
    }
}
