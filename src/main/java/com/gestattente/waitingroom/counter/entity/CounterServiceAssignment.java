package com.gestattente.waitingroom.counter.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Association N:N entre un guichet et les services qu'il peut traiter. */
@Entity
@Table(name = "counter_services")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class CounterServiceAssignment {

    @EmbeddedId
    private CounterServiceAssignmentId id;
}
