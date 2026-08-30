package com.gestattente.waitingroom.display.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Services dont un écran d'affichage doit relayer les tickets/appels. */
@Entity
@Table(name = "display_services")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class DisplayServiceAssignment {

    @EmbeddedId
    private DisplayServiceAssignmentId id;
}
