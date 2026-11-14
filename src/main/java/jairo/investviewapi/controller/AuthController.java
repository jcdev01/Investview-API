package jairo.investviewapi.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jairo.investviewapi.dto.LoginRequest;
import jairo.investviewapi.dto.RefreshTokenRequest;
import jairo.investviewapi.dto.TokenResponse;
import jairo.investviewapi.dto.UserResponse;
import jairo.investviewapi.entity.User;
import jairo.investviewapi.service.GoogleUserService;
import jairo.investviewapi.service.TokenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Autenticação", description = "Gerenciamento de login local (e-mail/senha) e Google OAuth2")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final GoogleUserService googleUserService;
    private final TokenService tokenService;

    @Operation(summary = "Realiza o login com e-mail e senha tradicionais e retorna um JWT")
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@RequestBody @Valid LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );
        return ResponseEntity.ok(tokenService.issue(authentication.getName()));
    }

    @Operation(summary = "Renova o token de acesso usando o refresh token")
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@RequestBody @Valid RefreshTokenRequest request) {
        return ResponseEntity.ok(tokenService.refresh(request.refreshToken()));
    }

    @Operation(summary = "Revoga o refresh token (logout)")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody @Valid RefreshTokenRequest request) {
        tokenService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Retorna o usuário autenticado a partir do token do Google")
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal Jwt jwt) {
        if (jwt == null) {
            throw new IllegalArgumentException("Token do Google ausente");
        }
        String email = jwt.getClaimAsString("email");
        Object emailVerifiedClaim = jwt.getClaim("email_verified");
        boolean emailVerified = emailVerifiedClaim instanceof Boolean value && value;

        if (email == null || !emailVerified) {
            throw new IllegalArgumentException("Token do Google sem email verificado");
        }

        User user = googleUserService.provision(
                email, jwt.getClaimAsString("name"), jwt.getSubject());

        return ResponseEntity.ok(UserResponse.from(user));
    }
}