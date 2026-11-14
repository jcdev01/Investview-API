package jairo.investviewapi.dto;

public record TokenResponse(
        String token,
        String tokenType,
        long expiresIn,
        String refreshToken,
        long refreshExpiresIn) {
}
