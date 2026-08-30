package com.gestattente.waitingroom.counter.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class CounterServiceAssignmentId implements Serializable {

    @Column(name = "counter_id")
    private UUID counterId;

    @Column(name = "service_id")
    private UUID serviceId;
}
