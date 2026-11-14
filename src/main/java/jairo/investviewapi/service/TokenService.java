package jairo.investviewapi.service;

import jairo.investviewapi.dto.TokenResponse;
import jairo.investviewapi.entity.User;
import jairo.investviewapi.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TokenService {

    private final JwtEncoder jwtEncoder;
    private final UserRepository userRepository;
    private final RefreshTokenService refreshTokenService;
    private final String issuer;
    private final String audience;
    private final Duration ttl;

    public TokenService(
            JwtEncoder jwtEncoder,
            UserRepository userRepository,
            RefreshTokenService refreshTokenService,
            @Value("${app.jwt.issuer}") String issuer,
            @Value("${app.jwt.audience}") String audience,
            @Value("${app.jwt.ttl}") Duration ttl) {
        this.jwtEncoder = jwtEncoder;
        this.userRepository = userRepository;
        this.refreshTokenService = refreshTokenService;
        this.issuer = issuer;
        this.audience = audience;
        this.ttl = ttl;
    }

    @Transactional(readOnly = true)
    public TokenResponse issue(String email) {
        User user = findUser(email);
        return new TokenResponse(
                createAccessToken(user),
                "Bearer",
                ttl.toSeconds(),
                refreshTokenService.create(user.getEmail()),
                refreshTokenService.ttlSeconds());
    }

    @Transactional(readOnly = true)
    public TokenResponse refresh(String refreshToken) {
        String email = refreshTokenService.consume(refreshToken)
                .orElseThrow(() -> new BadCredentialsException("Refresh token inválido ou expirado"));
        User user = findUser(email);
        return new TokenResponse(
                createAccessToken(user),
                "Bearer",
                ttl.toSeconds(),
                refreshTokenService.create(user.getEmail()),
                refreshTokenService.ttlSeconds());
    }

    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException(
                        "Login local disponível apenas para usuários cadastrados."));
    }

    private String createAccessToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .claim("email", user.getEmail())
                .claim("email_verified", true)
                .claim("name", user.getName())
                .claim("role", user.getRole().name())
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }
}
