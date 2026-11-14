package jairo.investviewapi.service;

import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.refresh-token.store", havingValue = "redis", matchIfMissing = true)
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final String KEY_PREFIX = "refresh:";

    private final StringRedisTemplate redisTemplate;

    @Override
    public void store(String tokenHash, String email, Duration ttl) {
        redisTemplate.opsForValue().set(key(tokenHash), email, ttl);
    }

    @Override
    public Optional<String> consume(String tokenHash) {
        return Optional.ofNullable(redisTemplate.opsForValue().getAndDelete(key(tokenHash)));
    }

    @Override
    public void revoke(String tokenHash) {
        redisTemplate.delete(key(tokenHash));
    }

    private static String key(String tokenHash) {
        return KEY_PREFIX + tokenHash;
    }
}
