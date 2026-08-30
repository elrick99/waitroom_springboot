package com.gestattente.waitingroom.notification.service;

import com.gestattente.waitingroom.common.enums.NotificationChannel;
import com.gestattente.waitingroom.notification.entity.Notification;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/** recipient = destination STOMP (ex: /topic/queue/{id}), content = payload envoyé tel quel. */
@Service
@RequiredArgsConstructor
public class WebSocketNotificationService implements NotificationService {

    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public NotificationChannel getChannel() {
        return NotificationChannel.WEBSOCKET;
    }

    @Override
    public void send(Notification notification) {
        messagingTemplate.convertAndSend(notification.getRecipient(), notification.getContent());
    }
}
