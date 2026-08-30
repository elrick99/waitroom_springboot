package com.gestattente.waitingroom.ticket.repository;

import com.gestattente.waitingroom.ticket.entity.TicketSequence;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketSequenceRepository extends JpaRepository<TicketSequence, UUID> {

    Optional<TicketSequence> findByServiceIdAndPeriodKey(UUID serviceId, String periodKey);

    /**
     * Verrou d'écriture bloquant (SELECT ... FOR UPDATE) : les requêtes concurrentes
     * attendent leur tour plutôt que d'être ignorées, pour garantir une numérotation
     * strictement séquentielle sans doublon.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM TicketSequence s WHERE s.serviceId = :serviceId AND s.periodKey = :periodKey")
    Optional<TicketSequence> lockByServiceIdAndPeriodKey(
            @Param("serviceId") UUID serviceId, @Param("periodKey") String periodKey);

    /**
     * Crée la ligne de séquence si elle n'existe pas encore pour ce service/période, de façon
     * atomique (INSERT ... ON CONFLICT DO NOTHING) afin d'éviter toute course entre deux requêtes
     * simultanées générant le tout premier ticket d'une nouvelle période.
     */
    @Modifying
    @Query(
            value = """
                INSERT INTO ticket_sequences (id, organization_id, service_id, period_key, last_number, updated_at)
                VALUES (gen_random_uuid(), :organizationId, :serviceId, :periodKey, :initialLastNumber, now())
                ON CONFLICT (service_id, period_key) DO NOTHING
                """,
            nativeQuery = true)
    void ensureExists(
            @Param("organizationId") UUID organizationId,
            @Param("serviceId") UUID serviceId,
            @Param("periodKey") String periodKey,
            @Param("initialLastNumber") int initialLastNumber);
}
