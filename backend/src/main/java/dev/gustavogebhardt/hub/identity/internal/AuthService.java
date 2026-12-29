package dev.gustavogebhardt.hub.identity.internal;

import dev.gustavogebhardt.hub.identity.AuthUser;
import dev.gustavogebhardt.hub.shared.ApiException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserAccountRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResult login(String email, String password) {
        UserAccount account = users.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> ApiException.unauthorized("E-mail ou senha inválidos."));
        if (!passwordEncoder.matches(password, account.getPasswordHash())) {
            throw ApiException.unauthorized("E-mail ou senha inválidos.");
        }
        AuthUser user = new AuthUser(account.getId(), account.getEmail(), account.getDisplayName(), account.getRole());
        return new LoginResult(jwtService.issue(user), user);
    }

    public record LoginResult(String token, AuthUser user) {
    }
}
