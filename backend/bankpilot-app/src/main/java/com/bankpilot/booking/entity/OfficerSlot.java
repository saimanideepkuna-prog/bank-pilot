package com.bankpilot.booking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

/** One bookable time slot offered by an officer. It is available while no booking exists for it. */
@Entity
@Table(name = "officer_slots",
        uniqueConstraints = @UniqueConstraint(name = "uk_officer_slot", columnNames = {"officer_id", "slot_start"}))
public class OfficerSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID slotId;

    @Column(name = "officer_id", nullable = false)
    private String officerId;

    @Column(name = "slot_start", nullable = false)
    private Instant slotStart;

    public OfficerSlot() {
    }

    public OfficerSlot(String officerId, Instant slotStart) {
        this.officerId = officerId;
        this.slotStart = slotStart;
    }

    public UUID getSlotId() {
        return slotId;
    }

    public String getOfficerId() {
        return officerId;
    }

    public void setOfficerId(String officerId) {
        this.officerId = officerId;
    }

    public Instant getSlotStart() {
        return slotStart;
    }

    public void setSlotStart(Instant slotStart) {
        this.slotStart = slotStart;
    }
}
