package com.societycart.domain.resident;

import jakarta.persistence.*;
import java.util.UUID;

/** Keep Hibernate-managed test and H2 databases aligned with the Flyway history table. */
@Entity
@Table(name = "sign_in_history")
class SignInEvent {
    @Id private UUID id;
    @Column(name = "principal_id", nullable = false) private UUID principalId;
    @Column(name = "happened_at", nullable = false) private long happenedAt;
    protected SignInEvent() {}
}
