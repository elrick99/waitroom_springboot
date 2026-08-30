package com.gestattente.waitingroom.notification.service;

import com.gestattente.waitingroom.common.enums.NotificationChannel;
import com.gestattente.waitingroom.notification.entity.Notification;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Fournisseur WhatsApp non branché : journalise l'envoi. Remplacer par un vrai client sans toucher au reste du code. */
@Slf4j
@Service
public class WhatsAppNotificationService implements NotificationService {

    @Override
    public NotificationChannel getChannel() {
        return NotificationChannel.WHATSAPP;
    }

    @Override
    public void send(Notification notification) {
        log.info("[WHATSAPP] -> {} : {}", notification.getRecipient(), notification.getContent());
    }
}
