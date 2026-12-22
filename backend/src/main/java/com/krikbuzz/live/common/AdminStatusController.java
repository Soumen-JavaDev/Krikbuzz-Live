package com.krikbuzz.live.common;

import com.krikbuzz.live.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Real read-only endpoint restricted to ADMIN role for RBAC verification.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminStatusController {

    @GetMapping("/status")
    public Map<String, Object> status(@AuthenticationPrincipal UserPrincipal principal) {
        return Map.of(
                "status", "ok",
                "role", principal.getRole().name(),
                "email", principal.getUsername(),
                "timestamp", Instant.now().toString()
        );
    }
}
