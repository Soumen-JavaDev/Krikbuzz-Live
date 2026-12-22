package com.krikbuzz.live.auth;

public record AuthResponse(
        String token,
        UserResponse user
) {
}
