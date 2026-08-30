package com.gestattente.waitingroom.auth.service;

import com.gestattente.waitingroom.auth.dto.AuthSessionResponse;
import com.gestattente.waitingroom.auth.dto.ChangePasswordRequest;
import com.gestattente.waitingroom.auth.dto.ForgotPasswordRequest;
import com.gestattente.waitingroom.auth.dto.LoginRequest;
import com.gestattente.waitingroom.auth.dto.RegisterOrganizationRequest;
import com.gestattente.waitingroom.auth.dto.ResetPasswordRequest;
import com.gestattente.waitingroom.auth.entity.PasswordResetToken;
import com.gestattente.waitingroom.auth.entity.RefreshToken;
import com.gestattente.waitingroom.auth.repository.PasswordResetTokenRepository;
import com.gestattente.waitingroom.auth.repository.RefreshTokenRepository;
import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.enums.NotificationChannel;
import com.gestattente.waitingroom.common.enums.OrganizationStatus;
import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.common.enums.UserStatus;
import com.gestattente.waitingroom.common.exception.ConflictException;
import com.gestattente.waitingroom.common.exception.InvalidCredentialsException;
import com.gestattente.waitingroom.notification.service.NotificationDispatcher;
import com.gestattente.waitingroom.organization.entity.Organization;
import com.gestattente.waitingroom.organization.repository.OrganizationRepository;
import com.gestattente.waitingroom.security.JwtService;
import com.gestattente.waitingroom.security.SecureTokenGenerator;
import com.gestattente.waitingroom.security.TokenHasher;
import com.gestattente.waitingroom.user.dto.UserCreateRequest;
import com.gestattente.waitingroom.user.entity.User;
import com.gestattente.waitingroom.user.mapper.UserMapper;
import com.gestattente.waitingroom.user.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private static final long PASSWORD_RESET_TOKEN_TTL_MINUTES = 60;

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final NotificationDispatcher notificationDispatcher;
    private final AuditLogService auditLogService;

    @Value("${app.jwt.refresh-token-expiration-ms}")
    private long refreshTokenExpirationMs;

    public AuthSessionResponse registerOrganization(RegisterOrganizationRequest request) {
        if (organizationRepository.existsByCode(request.organizationCode())) {
            throw new ConflictException("ORGANIZATION_CODE_TAKEN", "Ce code d'établissement est déjà utilisé");
        }
        if (userRepository.existsByEmail(request.adminEmail())) {
            throw new ConflictException("EMAIL_TAKEN", "Cette adresse e-mail est déjà utilisée");
        }

        Organization organization = organizationRepository.save(Organization.builder()
                .name(request.organizationName())
                .code(request.organizationCode())
                .timezone(request.timezone() != null ? request.timezone() : "UTC")
                .status(OrganizationStatus.ACTIVE)
                .build());

        User admin = UserMapper.toEntity(
                new UserCreateRequest(
                        request.adminEmail(),
                        request.adminPassword(),
                        request.adminFirstName(),
                        request.adminLastName(),
                        request.adminPhone(),
                        UserRole.ADMIN),
                organization.getId(),
                passwordEncoder.encode(request.adminPassword()));
        admin = userRepository.save(admin);

        auditLogService.record(organization.getId(), admin.getId(), "ORGANIZATION_REGISTERED", "Organization", organization.getId(),
                "Inscription de l'établissement " + organization.getName());

        return buildSession(admin);
    }

    public AuthSessionResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new InvalidCredentialsException("Email ou mot de passe invalide"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Email ou mot de passe invalide");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidCredentialsException("Compte désactivé");
        }
        user.setLastLoginAt(Instant.now());
        userRepository.save(user);

        auditLogService.record(user.getOrganizationId(), user.getId(), "USER_LOGIN", "User", user.getId(), null);

        return buildSession(user);
    }

    public AuthSessionResponse refresh(String rawRefreshToken) {
        RefreshToken stored = refreshTokenRepository.findByTokenHash(TokenHasher.sha256(rawRefreshToken))
                .orElseThrow(() -> new InvalidCredentialsException("Refresh token invalide"));
        if (stored.getRevoked() || stored.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidCredentialsException("Refresh token invalide ou expiré");
        }
        User user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> new InvalidCredentialsException("Refresh token invalide"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidCredentialsException("Compte désactivé");
        }

        stored.setRevoked(true);
        refreshTokenRepository.save(stored);

        return buildSession(user);
    }

    public void logout(String rawRefreshToken) {
        refreshTokenRepository.findByTokenHash(TokenHasher.sha256(rawRefreshToken))
                .ifPresent(token -> {
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                    userRepository.findById(token.getUserId())
                            .ifPresent(user -> auditLogService.record(
                                    user.getOrganizationId(), user.getId(), "USER_LOGOUT", "User", user.getId(), null));
                });
    }

    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidCredentialsException("Utilisateur introuvable"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Mot de passe actuel incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenRepository.deleteByUserId(user.getId());

        auditLogService.record(user.getOrganizationId(), user.getId(), "PASSWORD_CHANGED", "User", user.getId(), null);
    }

    public void forgotPassword(ForgotPasswordRequest request) {
        userRepository.findByEmail(request.email()).ifPresent(user -> {
            String rawToken = SecureTokenGenerator.generate();
            passwordResetTokenRepository.save(PasswordResetToken.builder()
                    .userId(user.getId())
                    .tokenHash(TokenHasher.sha256(rawToken))
                    .expiresAt(Instant.now().plus(PASSWORD_RESET_TOKEN_TTL_MINUTES, ChronoUnit.MINUTES))
                    .used(false)
                    .build());
            notificationDispatcher.dispatch(
                    NotificationChannel.EMAIL,
                    user.getOrganizationId(),
                    null,
                    user.getId(),
                    user.getEmail(),
                    "Réinitialisation de votre mot de passe",
                    "Votre code de réinitialisation (valable 1h) : " + rawToken);
        });
    }

    public void resetPassword(ResetPasswordRequest request) {
        PasswordResetToken token = passwordResetTokenRepository.findByTokenHash(TokenHasher.sha256(request.token()))
                .orElseThrow(() -> new InvalidCredentialsException("Token de réinitialisation invalide"));
        if (token.getUsed() || token.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidCredentialsException("Token de réinitialisation invalide ou expiré");
        }
        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new InvalidCredentialsException("Token de réinitialisation invalide"));

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        token.setUsed(true);
        passwordResetTokenRepository.save(token);

        refreshTokenRepository.deleteByUserId(user.getId());

        auditLogService.record(user.getOrganizationId(), user.getId(), "PASSWORD_RESET", "User", user.getId(), null);
    }

    private AuthSessionResponse buildSession(User user) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getOrganizationId(), user.getRole(), user.getEmail());
        String rawRefreshToken = SecureTokenGenerator.generate();
        refreshTokenRepository.save(RefreshToken.builder()
                .userId(user.getId())
                .tokenHash(TokenHasher.sha256(rawRefreshToken))
                .expiresAt(Instant.now().plusMillis(refreshTokenExpirationMs))
                .revoked(false)
                .build());
        return new AuthSessionResponse(
                accessToken, rawRefreshToken, "Bearer", jwtService.getAccessTokenExpirationSeconds(), UserMapper.toResponse(user));
    }
}
