package com.gestattente.waitingroom.counter.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** "code" est immuable après création. */
public record CounterUpdateRequest(@NotBlank @Size(max = 100) String name) {
}
