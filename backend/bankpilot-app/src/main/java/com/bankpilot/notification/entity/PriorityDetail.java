package com.bankpilot.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Extras of an urgent flag (reason, deadline); the priority value itself lives on the loan application. */
@Entity
@Table(name = "application_priority_details")
public class PriorityDetail {

    /** Same as the loan application id; assigned, not generated. */
    @Id
    private UUID applicationId;

    private String reason;

    private LocalDate deadline;

    @Column(nullable = false)
    private Instant updatedAt;

    public UUID getApplicationId() {
        return applicationId;
    }

    public void setApplicationId(UUID applicationId) {
        this.applicationId = applicationId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate deadline) {
        this.deadline = deadline;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
