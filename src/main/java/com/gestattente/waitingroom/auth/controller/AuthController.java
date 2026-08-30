package com.gestattente.waitingroom.auth.controller;

import com.gestattente.waitingroom.auth.dto.AuthSessionResponse;
import com.gestattente.waitingroom.auth.dto.ChangePasswordRequest;
import com.gestattente.waitingroom.auth.dto.ForgotPasswordRequest;
import com.gestattente.waitingroom.auth.dto.LoginRequest;
import com.gestattente.waitingroom.auth.dto.RefreshTokenRequest;
import com.gestattente.waitingroom.auth.dto.RegisterOrganizationRequest;
import com.gestattente.waitingroom.auth.dto.ResetPasswordRequest;
import com.gestattente.waitingroom.auth.service.AuthService;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.user.dto.UserResponse;
import com.gestattente.waitingroom.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth", description = "Inscription, connexion, tokens, profil et mot de passe")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    @Operation(summary = "Inscrire un nouvel établissement", description = "Crée l'établissement et son premier compte ADMIN, renvoie une session (access + refresh token).")
    @SecurityRequirements()
    @PostMapping("/register-organization")
    public ResponseEntity<ApiResponse<AuthSessionResponse>> registerOrganization(
            @Valid @RequestBody RegisterOrganizationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of("Établissement créé avec succès", authService.registerOrganization(request)));
    }

    @Operation(summary = "Se connecter", description = "Authentifie un utilisateur par e-mail/mot de passe et renvoie une nouvelle session.")
    @SecurityRequirements()
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthSessionResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.of(authService.login(request)));
    }

    @Operation(summary = "Rafraîchir la session", description = "Échange un refresh token valide (non révoqué, non expiré) contre une nouvelle paire de tokens ; l'ancien refresh token est révoqué (rotation).")
    @SecurityRequirements()
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthSessionResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(ApiResponse.of(authService.refresh(request.refreshToken())));
    }

    @Operation(summary = "Se déconnecter", description = "Révoque le refresh token fourni côté serveur. L'access token reste valide jusqu'à son expiration naturelle (le client doit le supprimer).")
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.ok(ApiResponse.of("Déconnexion réussie", null));
    }

    @Operation(summary = "Profil courant", description = "Renvoie les informations de l'utilisateur authentifié.")
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> me(@AuthenticationPrincipal CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.of(userService.get(currentUser.userId())));
    }

    @Operation(summary = "Changer son mot de passe", description = "Nécessite le mot de passe actuel. Révoque tous les refresh tokens existants de l'utilisateur.")
    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal CurrentUser currentUser, @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(currentUser.userId(), request);
        return ResponseEntity.ok(ApiResponse.of("Mot de passe modifié", null));
    }

    @Operation(summary = "Demander une réinitialisation de mot de passe", description = "Envoie un code de réinitialisation par e-mail si le compte existe. Réponse identique dans tous les cas (ne révèle pas l'existence du compte).")
    @SecurityRequirements()
    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.of("Si un compte existe, un e-mail a été envoyé", null));
    }

    @Operation(summary = "Réinitialiser le mot de passe", description = "Valide le code reçu par e-mail (valable 1h, usage unique) et définit un nouveau mot de passe. Révoque tous les refresh tokens existants.")
    @SecurityRequirements()
    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.of("Mot de passe réinitialisé", null));
    }
}
