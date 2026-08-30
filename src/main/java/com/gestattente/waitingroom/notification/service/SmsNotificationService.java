package com.gestattente.waitingroom.notification.service;

import com.gestattente.waitingroom.common.enums.NotificationChannel;
import com.gestattente.waitingroom.notification.entity.Notification;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Fournisseur SMS non branché : journalise l'envoi. Remplacer par un vrai client (Twilio...) sans toucher au reste du code. */
@Slf4j
@Service
public class SmsNotificationService implements NotificationService {

    @Override
    public NotificationChannel getChannel() {
        return NotificationChannel.SMS;
    }

    @Override
    public void send(Notification notification) {
        log.info("[SMS] -> {} : {}", notification.getRecipient(), notification.getContent());
    }
}
