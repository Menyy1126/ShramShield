package com.menix.backend.config;

import com.menix.backend.model.ActorPrincipal;
import jakarta.servlet.http.HttpServletRequest;

public interface ActorPrincipalProvider {
    ActorPrincipal current(HttpServletRequest request);
}
