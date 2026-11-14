package jairo.investviewapi.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.refresh-token.store", havingValue = "memory")
public class InMemoryRefreshTokenStore implements RefreshTokenStore {

    private static final int PURGE_THRESHOLD = 1_000;

    private final Map<String, Entry> tokens = new ConcurrentHashMap<>();

    @Override
    public void store(String tokenHash, String email, Duration ttl) {
        if (tokens.size() > PURGE_THRESHOLD) {
            Instant now = Instant.now();
            tokens.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
        }
        tokens.put(tokenHash, new Entry(email, Instant.now().plus(ttl)));
    }

    @Override
    public Optional<String> consume(String tokenHash) {
        Entry entry = tokens.remove(tokenHash);
        if (entry == null || entry.expiresAt().isBefore(Instant.now())) {
            return Optional.empty();
        }
        return Optional.of(entry.email());
    }

    @Override
    public void revoke(String tokenHash) {
        tokens.remove(tokenHash);
    }

    private record Entry(String email, Instant expiresAt) {
    }
}
