package com.bankpilot.loan.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "loan_products")
public class LoanProduct {

    @Id
    private String productId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LoanCategory category;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal minAmount;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal maxAmount;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal interestRateFrom;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal interestRateTo;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal processingFeePercent;

    @Column(nullable = false)
    private String prepaymentTerms;

    @Column(nullable = false)
    private boolean collateralRequired;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal minMonthlyIncome;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "loan_product_required_documents", joinColumns = @JoinColumn(name = "product_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false)
    @OrderColumn(name = "position")
    private List<DocumentType> requiredDocuments = new ArrayList<>();

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LoanCategory getCategory() {
        return category;
    }

    public void setCategory(LoanCategory category) {
        this.category = category;
    }

    public BigDecimal getMinAmount() {
        return minAmount;
    }

    public void setMinAmount(BigDecimal minAmount) {
        this.minAmount = minAmount;
    }

    public BigDecimal getMaxAmount() {
        return maxAmount;
    }

    public void setMaxAmount(BigDecimal maxAmount) {
        this.maxAmount = maxAmount;
    }

    public BigDecimal getInterestRateFrom() {
        return interestRateFrom;
    }

    public void setInterestRateFrom(BigDecimal interestRateFrom) {
        this.interestRateFrom = interestRateFrom;
    }

    public BigDecimal getInterestRateTo() {
        return interestRateTo;
    }

    public void setInterestRateTo(BigDecimal interestRateTo) {
        this.interestRateTo = interestRateTo;
    }

    public BigDecimal getProcessingFeePercent() {
        return processingFeePercent;
    }

    public void setProcessingFeePercent(BigDecimal processingFeePercent) {
        this.processingFeePercent = processingFeePercent;
    }

    public String getPrepaymentTerms() {
        return prepaymentTerms;
    }

    public void setPrepaymentTerms(String prepaymentTerms) {
        this.prepaymentTerms = prepaymentTerms;
    }

    public boolean isCollateralRequired() {
        return collateralRequired;
    }

    public void setCollateralRequired(boolean collateralRequired) {
        this.collateralRequired = collateralRequired;
    }

    public BigDecimal getMinMonthlyIncome() {
        return minMonthlyIncome;
    }

    public void setMinMonthlyIncome(BigDecimal minMonthlyIncome) {
        this.minMonthlyIncome = minMonthlyIncome;
    }

    public List<DocumentType> getRequiredDocuments() {
        return requiredDocuments;
    }

    public void setRequiredDocuments(List<DocumentType> requiredDocuments) {
        this.requiredDocuments = requiredDocuments;
    }
}
