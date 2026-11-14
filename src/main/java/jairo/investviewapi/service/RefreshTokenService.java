package jairo.investviewapi.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenStore store;
    private final Duration ttl;

    public RefreshTokenService(
            RefreshTokenStore store,
            @Value("${app.jwt.refresh-ttl}") Duration ttl) {
        this.store = store;
        this.ttl = ttl;
    }

    public String create(String email) {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        store.store(hash(token), email, ttl);
        return token;
    }

    public Optional<String> consume(String token) {
        return store.consume(hash(token));
    }

    public void revoke(String token) {
        store.revoke(hash(token));
    }

    public long ttlSeconds() {
        return ttl.toSeconds();
    }

    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 indisponível", ex);
        }
    }
}
