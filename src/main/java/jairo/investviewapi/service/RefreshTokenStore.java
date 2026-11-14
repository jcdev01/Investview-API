package jairo.investviewapi.service;

import java.time.Duration;
import java.util.Optional;

public interface RefreshTokenStore {

    void store(String tokenHash, String email, Duration ttl);

    Optional<String> consume(String tokenHash);

    void revoke(String tokenHash);
}
