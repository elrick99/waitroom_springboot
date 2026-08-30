package com.gestattente.waitingroom.ticket.entity;

import com.gestattente.waitingroom.common.entity.BaseEntity;
import com.gestattente.waitingroom.common.enums.TicketPriority;
import com.gestattente.waitingroom.common.enums.TicketStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

/**
 * Le ticket garde le même id et le même ticketNumber pendant tout son cycle de vie,
 * y compris après un ou plusieurs transferts (serviceId/queueId sont alors mutés,
 * l'historique des services traversés est conservé dans TicketTransfer).
 */
@Entity
@Table(name = "tickets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ticket extends BaseEntity {

    @Column(name = "ticket_number", nullable = false, length = 20)
    private String ticketNumber;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "queue_id", nullable = false)
    private UUID queueId;

    /** Remis à null après COMPLETED/CANCELLED/NO_SHOW ou lors d'un transfert. */
    @Column(name = "counter_id")
    private UUID counterId;

    @Column(name = "customer_name", length = 150)
    private String customerName;

    @Column(name = "customer_phone", length = 30)
    private String customerPhone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private TicketPriority priority = TicketPriority.NORMAL;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private TicketStatus status = TicketStatus.WAITING;

    private Integer position;

    @Column(name = "appointment_id")
    private UUID appointmentId;

    /** Agent qui a appelé/traite ce ticket ; remis à null au repassage en WAITING. */
    @Column(name = "served_by")
    private UUID servedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "called_at")
    private Instant calledAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Integer version = 0;
}
