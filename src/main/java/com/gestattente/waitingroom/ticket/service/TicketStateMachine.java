package com.gestattente.waitingroom.ticket.service;

import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.common.exception.InvalidTicketStateException;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Machine à états centralisée des tickets. WAITING -> CALLED -> IN_SERVICE -> COMPLETED,
 * avec les branches CALLED -> NO_SHOW et un retour à WAITING lors d'un transfert.
 * COMPLETED, CANCELLED et NO_SHOW sont des états terminaux.
 */
public final class TicketStateMachine {

    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED = new EnumMap<>(TicketStatus.class);

    static {
        ALLOWED.put(TicketStatus.WAITING, EnumSet.of(TicketStatus.CALLED, TicketStatus.CANCELLED));
        ALLOWED.put(TicketStatus.CALLED, EnumSet.of(
                TicketStatus.IN_SERVICE, TicketStatus.NO_SHOW, TicketStatus.CANCELLED, TicketStatus.WAITING, TicketStatus.CALLED));
        ALLOWED.put(TicketStatus.IN_SERVICE, EnumSet.of(TicketStatus.COMPLETED, TicketStatus.CANCELLED, TicketStatus.WAITING));
        ALLOWED.put(TicketStatus.COMPLETED, EnumSet.noneOf(TicketStatus.class));
        ALLOWED.put(TicketStatus.CANCELLED, EnumSet.noneOf(TicketStatus.class));
        ALLOWED.put(TicketStatus.NO_SHOW, EnumSet.noneOf(TicketStatus.class));
    }

    private TicketStateMachine() {
    }

    public static void ensureTransition(TicketStatus from, TicketStatus to) {
        if (!ALLOWED.getOrDefault(from, Set.of()).contains(to)) {
            throw new InvalidTicketStateException("Transition de statut invalide : " + from + " -> " + to);
        }
    }
}
