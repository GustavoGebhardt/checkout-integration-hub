package dev.gustavogebhardt.hub.identity;

import java.util.UUID;

public record AuthUser(UUID id, String email, String displayName, String role) {
}
