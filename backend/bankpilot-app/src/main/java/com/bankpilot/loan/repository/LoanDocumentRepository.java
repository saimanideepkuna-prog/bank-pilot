package com.bankpilot.loan.repository;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanDocument;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanDocumentRepository extends JpaRepository<LoanDocument, UUID> {

    List<LoanDocument> findByApplicationIdOrderByUploadedAtAsc(UUID applicationId);

    boolean existsByApplicationIdAndDocumentType(UUID applicationId, DocumentType documentType);

    @Query("select distinct d.documentType from LoanDocument d where d.applicationId = :applicationId")
    List<DocumentType> findDistinctDocumentTypesByApplicationId(@Param("applicationId") UUID applicationId);
}
