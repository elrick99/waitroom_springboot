package com.gestattente.waitingroom.common.event;

import java.time.Instant;

public record DisplayMessageEvent(String type, String message, Instant timestamp) {

    public DisplayMessageEvent(String message, Instant timestamp) {
        this("DISPLAY_MESSAGE", message, timestamp);
    }
}
