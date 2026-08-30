package com.gestattente.waitingroom.notification.repository;

import com.gestattente.waitingroom.common.enums.NotificationStatus;
import com.gestattente.waitingroom.notification.entity.Notification;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByStatus(NotificationStatus status);

    List<Notification> findByTicketId(UUID ticketId);
}
