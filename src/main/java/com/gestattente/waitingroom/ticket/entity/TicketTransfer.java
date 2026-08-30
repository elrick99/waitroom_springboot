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
import org.hibernate.annotations.CreationTimestamp;

/** Source de vérité de l'historique des services traversés par un ticket. */
@Entity
@Table(name = "ticket_transfers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketTransfer extends BaseEntity {

    @Column(name = "ticket_id", nullable = false)
    private UUID ticketId;

    @Column(name = "from_service_id", nullable = false)
    private UUID fromServiceId;

    @Column(name = "to_service_id", nullable = false)
    private UUID toServiceId;

    @Column(name = "from_agent_id")
    private UUID fromAgentId;

    @Column(name = "to_agent_id")
    private UUID toAgentId;

    @Column(name = "from_counter_id")
    private UUID fromCounterId;

    @Column(length = 255)
    private String reason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
