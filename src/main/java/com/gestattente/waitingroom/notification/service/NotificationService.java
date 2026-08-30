package com.gestattente.waitingroom.notification.service;

import com.gestattente.waitingroom.common.enums.NotificationChannel;
import com.gestattente.waitingroom.notification.entity.Notification;

/** Abstraction par canal — jamais de dépendance directe à un fournisseur externe ailleurs dans le code. */
public interface NotificationService {

    NotificationChannel getChannel();

    /** Doit lancer une exception non contrôlée en cas d'échec d'envoi (le dispatcher marque alors FAILED). */
    void send(Notification notification);
}
