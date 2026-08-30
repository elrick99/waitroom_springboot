package com.gestattente.waitingroom.ticket.repository;

import com.gestattente.waitingroom.ticket.entity.TicketTransfer;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketTransferRepository extends JpaRepository<TicketTransfer, UUID> {

    List<TicketTransfer> findByTicketIdOrderByCreatedAtAsc(UUID ticketId);
}
