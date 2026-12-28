package com.groupchat.thesis.auth.dto;

import com.groupchat.thesis.auth.AuthUser;

public record AuthResponse(String token, AuthUser user) {
}
