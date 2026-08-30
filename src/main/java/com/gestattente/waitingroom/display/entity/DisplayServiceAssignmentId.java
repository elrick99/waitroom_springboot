package com.gestattente.waitingroom.display.entity;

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
public class DisplayServiceAssignmentId implements Serializable {

    @Column(name = "display_id")
    private UUID displayId;

    @Column(name = "service_id")
    private UUID serviceId;
}
