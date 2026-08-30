package com.gestattente.waitingroom.display.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DisplayMessageRequest(@NotBlank @Size(max = 500) String message) {
}
