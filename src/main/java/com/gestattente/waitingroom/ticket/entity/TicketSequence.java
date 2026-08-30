package com.gestattente.waitingroom.ticket.entity;

import com.gestattente.waitingroom.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Compteur thread-safe par service/période, verrouillé via SELECT ... FOR UPDATE
 * au niveau repository lors de la génération d'un numéro de ticket.
 */
@Entity
@Table(name = "ticket_sequences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketSequence extends BaseEntity {

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    /** Ex: "2026-08-29" (DAILY), "2026-08" (MONTHLY), "ALL" (NONE) — calculé sur le fuseau de l'organisation. */
    @Column(name = "period_key", nullable = false, length = 20)
    private String periodKey;

    @Column(name = "last_number", nullable = false)
    @Builder.Default
    private Integer lastNumber = 0;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
