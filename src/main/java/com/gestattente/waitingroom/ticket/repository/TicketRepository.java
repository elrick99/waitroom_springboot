package com.gestattente.waitingroom.ticket.repository;

import com.gestattente.waitingroom.common.enums.TicketPriority;
import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, UUID>, JpaSpecificationExecutor<Ticket> {

    Optional<Ticket> findByOrganizationIdAndTicketNumber(UUID organizationId, String ticketNumber);

    long countByQueueIdAndStatus(UUID queueId, TicketStatus status);

    long countByQueueIdAndStatusAndCreatedAtBefore(UUID queueId, TicketStatus status, Instant createdBefore);

    List<Ticket> findByQueueIdAndStatusOrderByCreatedAtAsc(UUID queueId, TicketStatus status);

    Page<Ticket> findByQueueIdAndStatus(UUID queueId, TicketStatus status, Pageable pageable);

    /**
     * Recalcule la colonne "position" des tickets WAITING d'une file en une seule instruction
     * atomique (UPDATE ... FROM avec ROW_NUMBER()), sans lecture/modification d'entités JPA.
     * Volontairement PAS implémenté en "lire N tickets puis sauvegarder chacun" : sous forte
     * concurrence (plusieurs guichets appellent "suivant" sur la même file en même temps), ce
     * pattern provoque des conflits de verrouillage optimiste. Un verrou explicite (ligne de
     * file ou verrou consultatif) a aussi été testé et écarté : il finit par attendre un ticket
     * qu'une AUTRE transaction est justement en train de faire sortir de WAITING (SELECT ...
     * FOR UPDATE non encore validé), créant un deadlock croisé entre les deux opérations.
     * FOR UPDATE SKIP LOCKED règle le problème à la racine : cette requête ignore simplement
     * les tickets momentanément verrouillés par une autre transaction plutôt que d'attendre —
     * ils seront repositionnés correctement au prochain recalcul (déclenché par cette même
     * transaction). Conséquence acceptée : "position" est un champ d'affichage non utilisé par
     * la logique métier (sélection/appel) ; une incohérence transitoire sous forte charge
     * s'autocorrige au recalcul suivant.
     */
    @Modifying
    @Query(
            value = """
                WITH locked AS (
                    SELECT id, created_at FROM tickets
                    WHERE queue_id = :queueId AND status = 'WAITING'
                    FOR UPDATE SKIP LOCKED
                ), numbered AS (
                    SELECT id, ROW_NUMBER() OVER (ORDER BY created_at ASC) AS rn FROM locked
                )
                UPDATE tickets t SET position = numbered.rn
                FROM numbered
                WHERE t.id = numbered.id
                """,
            nativeQuery = true)
    void recalculatePositionsForQueue(@Param("queueId") UUID queueId);

    long countByServiceIdAndStatus(UUID serviceId, TicketStatus status);

    List<Ticket> findByServiceIdInAndStatusIn(Collection<UUID> serviceIds, Collection<TicketStatus> statuses);

    List<Ticket> findTop10ByServiceIdInAndCalledAtIsNotNullOrderByCalledAtDesc(Collection<UUID> serviceIds);

    List<Ticket> findByOrganizationIdAndCreatedAtBetween(UUID organizationId, Instant from, Instant to);

    List<Ticket> findByOrganizationIdAndServedByIsNotNullAndCompletedAtBetween(UUID organizationId, Instant from, Instant to);

    /** Support de la stratégie de ratio de priorité (voir NextTicketSelectorService). */
    boolean existsByServiceIdAndStatusAndPriority(UUID serviceId, TicketStatus status, TicketPriority priority);

    Optional<Ticket> findTopByServiceIdAndPriorityAndCalledAtIsNotNullOrderByCalledAtDesc(UUID serviceId, TicketPriority priority);

    long countByServiceIdAndPriorityAndCalledAtAfter(UUID serviceId, TicketPriority priority, Instant after);

    /**
     * Prochain ticket éligible sur les services compatibles avec le guichet appelant :
     * URGENT toujours prioritaire, puis FIFO. Verrou "SELECT ... FOR UPDATE SKIP LOCKED"
     * pour qu'un second agent appelant en même temps ignore la ligne déjà prise et
     * obtienne immédiatement le ticket suivant, sans jamais recevoir le même ticket.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("""
        SELECT t FROM Ticket t
        WHERE t.serviceId IN :serviceIds AND t.status = :status
        ORDER BY CASE WHEN t.priority = com.gestattente.waitingroom.common.enums.TicketPriority.URGENT THEN 0 ELSE 1 END,
                 t.createdAt ASC
        """)
    List<Ticket> lockNextEligible(
            @Param("serviceIds") Collection<UUID> serviceIds,
            @Param("status") TicketStatus status,
            Pageable pageable);

    /** Variante ciblant une priorité précise, utilisée par la logique de ratio de priorité. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("""
        SELECT t FROM Ticket t
        WHERE t.serviceId IN :serviceIds AND t.status = :status AND t.priority = :priority
        ORDER BY t.createdAt ASC
        """)
    List<Ticket> lockOldestWaitingByPriority(
            @Param("serviceIds") Collection<UUID> serviceIds,
            @Param("status") TicketStatus status,
            @Param("priority") TicketPriority priority,
            Pageable pageable);

    /**
     * Support du NO_SHOW automatique (job planifié), scopé par service car le délai est
     * configurable par service — verrou SKIP LOCKED pour ne pas bloquer un agent concurrent.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("SELECT t FROM Ticket t WHERE t.serviceId = :serviceId AND t.status = :status AND t.calledAt < :cutoff")
    List<Ticket> lockCalledBeforeForService(
            @Param("serviceId") UUID serviceId, @Param("status") TicketStatus status, @Param("cutoff") Instant cutoff);
}
