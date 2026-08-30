package com.gestattente.waitingroom.notification.service;

import com.gestattente.waitingroom.common.enums.NotificationChannel;
import com.gestattente.waitingroom.common.enums.NotificationStatus;
import com.gestattente.waitingroom.notification.entity.Notification;
import com.gestattente.waitingroom.notification.repository.NotificationRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Point d'entrée unique utilisé par les autres modules pour envoyer une notification, quel que soit le canal. */
@Slf4j
@Service
public class NotificationDispatcher {

    private final NotificationRepository notificationRepository;
    private final Map<NotificationChannel, NotificationService> sendersByChannel;

    public NotificationDispatcher(NotificationRepository notificationRepository, List<NotificationService> senders) {
        this.notificationRepository = notificationRepository;
        this.sendersByChannel = senders.stream().collect(Collectors.toMap(NotificationService::getChannel, Function.identity()));
    }

    @Transactional
    public Notification dispatch(
            NotificationChannel channel,
            UUID organizationId,
            UUID ticketId,
            UUID userId,
            String recipient,
            String subject,
            String content) {
        Notification notification = notificationRepository.save(Notification.builder()
                .organizationId(organizationId)
                .ticketId(ticketId)
                .userId(userId)
                .channel(channel)
                .recipient(recipient)
                .subject(subject)
                .content(content)
                .status(NotificationStatus.PENDING)
                .build());
        try {
            NotificationService sender = sendersByChannel.get(channel);
            if (sender == null) {
                throw new IllegalStateException("Aucun émetteur configuré pour le canal " + channel);
            }
            sender.send(notification);
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(Instant.now());
        } catch (RuntimeException e) {
            log.warn("Échec d'envoi de la notification {} via {} : {}", notification.getId(), channel, e.getMessage());
            notification.setStatus(NotificationStatus.FAILED);
        }
        return notificationRepository.save(notification);
    }
}
