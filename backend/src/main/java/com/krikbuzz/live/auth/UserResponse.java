package com.krikbuzz.live.auth;

import com.krikbuzz.live.security.UserPrincipal;
import com.krikbuzz.live.user.User;

import java.util.UUID;

public record UserResponse(
        UUID id,
        String name,
        String email,
        String role
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name()
        );
    }

    public static UserResponse from(UserPrincipal principal) {
        return new UserResponse(
                principal.getId(),
                principal.getName(),
                principal.getUsername(),
                principal.getRole().name()
        );
    }
}
