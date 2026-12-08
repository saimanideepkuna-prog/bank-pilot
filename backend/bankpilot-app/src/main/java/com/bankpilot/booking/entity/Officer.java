package com.bankpilot.booking.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/** A relationship manager or loan officer who works from a branch and offers bookable slots. */
@Entity
@Table(name = "officers")
public class Officer {

    @Id
    @Column(name = "officer_id")
    private String officerId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "officer_role", nullable = false)
    private OfficerRole role;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "officer_specializations", joinColumns = @JoinColumn(name = "officer_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "product_category", nullable = false)
    private List<ProductCategory> specializations = new ArrayList<>();

    @Column(name = "branch_id", nullable = false)
    private String branchId;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String phone;

    public String getOfficerId() {
        return officerId;
    }

    public void setOfficerId(String officerId) {
        this.officerId = officerId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public OfficerRole getRole() {
        return role;
    }

    public void setRole(OfficerRole role) {
        this.role = role;
    }

    public List<ProductCategory> getSpecializations() {
        return specializations;
    }

    public void setSpecializations(List<ProductCategory> specializations) {
        this.specializations = specializations;
    }

    public String getBranchId() {
        return branchId;
    }

    public void setBranchId(String branchId) {
        this.branchId = branchId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
