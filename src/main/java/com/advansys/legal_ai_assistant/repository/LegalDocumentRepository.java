package com.advansys.legal_ai_assistant.repository;

import com.advansys.legal_ai_assistant.model.DocumentType;
import com.advansys.legal_ai_assistant.model.LegalDocument;
import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LegalDocumentRepository extends JpaRepository<LegalDocument, String> {

    List<LegalDocument> findAllByOrderByUploadedAtDesc();

    List<LegalDocument> findByStatus(ProcessingStatus status);

    List<LegalDocument> findByDocumentType(DocumentType documentType);

    Optional<LegalDocument> findByFileName(String fileName);

    boolean existsByOriginalFileName(String originalFileName);
}
