package com.gestattente.waitingroom.service.entity;

import com.gestattente.waitingroom.common.entity.BaseEntity;
import com.gestattente.waitingroom.common.enums.ServiceStatus;
import com.gestattente.waitingroom.common.enums.TicketResetStrategy;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Représente un "service" métier de l'établissement (Accueil, Caisse, Crédit...).
 * Nommée ServiceOffering (et non Service) pour éviter toute collision avec
 * {@link org.springframework.stereotype.Service}. Mappée sur la table "services".
 */
@Entity
@Table(name = "services")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceOffering extends BaseEntity {

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 30)
    private String code;

    @Column(length = 500)
    private String description;

    @Column(nullable = false, length = 10)
    private String prefix;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ServiceStatus status = ServiceStatus.ACTIVE;

    @Column(name = "priority_enabled", nullable = false)
    @Builder.Default
    private Boolean priorityEnabled = false;

    /** Nombre de tickets NORMAL servis entre deux tickets PRIORITY. */
    @Column(name = "priority_ratio", nullable = false)
    @Builder.Default
    private Integer priorityRatio = 3;

    @Column(name = "estimated_service_time", nullable = false)
    @Builder.Default
    private Integer estimatedServiceTime = 10;

    @Enumerated(EnumType.STRING)
    @Column(name = "ticket_reset_strategy", nullable = false, length = 20)
    @Builder.Default
    private TicketResetStrategy ticketResetStrategy = TicketResetStrategy.DAILY;

    @Column(name = "ticket_start_number", nullable = false)
    @Builder.Default
    private Integer ticketStartNumber = 1;

    @Column(name = "ticket_number_padding", nullable = false)
    @Builder.Default
    private Integer ticketNumberPadding = 3;

    /** Nul = pas de bascule NO_SHOW automatique pour ce service. */
    @Column(name = "no_show_timeout_seconds")
    private Integer noShowTimeoutSeconds;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
