package com.advansys.legal_ai_assistant.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HybridOCRServiceTest {

    @Mock
    private DocumentParserService tikaParser;

    @Mock
    private PaddleOCRClient paddleOCRClient;

    private HybridOCRService hybridOCRService;

    @BeforeEach
    void setUp() {
        // Default threshold: 50 chars per page
        hybridOCRService = new HybridOCRService(tikaParser, paddleOCRClient, 50);
    }

    @Test
    void extractText_shouldUseTikaWhenTextExtractionIsSufficient() {
        // Arrange
        Resource resource = createTestResource("test.pdf");
        String tikaText = "This is a sufficient amount of text extracted by Tika. ".repeat(10);
        Document tikaDoc = new Document(tikaText);

        when(tikaParser.parseDocument(resource)).thenReturn(List.of(tikaDoc));

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertEquals(tikaText, result.text());
        assertEquals("tika", result.extractionMethod());
        verify(paddleOCRClient, never()).performOCR(any(), any());
    }

    @Test
    void extractText_shouldFallbackToOCRWhenTikaExtractsLittleText() {
        // Arrange
        Resource resource = createTestResource("scanned.pdf");
        String poorTikaText = "abc"; // Very little text
        String ocrText = "This is the text extracted by OCR from a scanned document.";

        Document tikaDoc = new Document(poorTikaText);
        when(tikaParser.parseDocument(resource)).thenReturn(List.of(tikaDoc));
        when(paddleOCRClient.isEnabled()).thenReturn(true);
        when(paddleOCRClient.isAvailable()).thenReturn(true);
        when(paddleOCRClient.performOCR(resource, "application/pdf"))
            .thenReturn(new PaddleOCRClient.OCRResult(true, ocrText, 1, 0.95, null));

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertEquals(ocrText, result.text());
        assertEquals("paddleocr", result.extractionMethod());
    }

    @Test
    void extractText_shouldFallbackToOCRWhenTikaExtractsNoText() {
        // Arrange
        Resource resource = createTestResource("scanned.pdf");
        String ocrText = "Extracted text from OCR";

        Document tikaDoc = new Document("");
        when(tikaParser.parseDocument(resource)).thenReturn(List.of(tikaDoc));
        when(paddleOCRClient.isEnabled()).thenReturn(true);
        when(paddleOCRClient.isAvailable()).thenReturn(true);
        when(paddleOCRClient.performOCR(resource, "application/pdf"))
            .thenReturn(new PaddleOCRClient.OCRResult(true, ocrText, 1, 0.9, null));

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertEquals(ocrText, result.text());
        assertEquals("paddleocr", result.extractionMethod());
    }

    @Test
    void extractText_shouldUseTikaOnlyWhenOCRIsDisabled() {
        // Arrange
        Resource resource = createTestResource("scanned.pdf");
        String poorTikaText = "abc";

        Document tikaDoc = new Document(poorTikaText);
        when(tikaParser.parseDocument(resource)).thenReturn(List.of(tikaDoc));
        when(paddleOCRClient.isEnabled()).thenReturn(false);

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertEquals(poorTikaText, result.text());
        assertEquals("tika", result.extractionMethod());
        verify(paddleOCRClient, never()).performOCR(any(), any());
    }

    @Test
    void extractText_shouldUseTikaOnlyWhenOCRIsUnavailable() {
        // Arrange
        Resource resource = createTestResource("scanned.pdf");
        String poorTikaText = "abc";

        Document tikaDoc = new Document(poorTikaText);
        when(tikaParser.parseDocument(resource)).thenReturn(List.of(tikaDoc));
        when(paddleOCRClient.isEnabled()).thenReturn(true);
        when(paddleOCRClient.isAvailable()).thenReturn(false);

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertEquals(poorTikaText, result.text());
        assertEquals("tika", result.extractionMethod());
        verify(paddleOCRClient, never()).performOCR(any(), any());
    }

    @Test
    void extractText_shouldFallbackToTikaTextWhenOCRFails() {
        // Arrange
        Resource resource = createTestResource("scanned.pdf");
        String poorTikaText = "abc";

        Document tikaDoc = new Document(poorTikaText);
        when(tikaParser.parseDocument(resource)).thenReturn(List.of(tikaDoc));
        when(paddleOCRClient.isEnabled()).thenReturn(true);
        when(paddleOCRClient.isAvailable()).thenReturn(true);
        when(paddleOCRClient.performOCR(resource, "application/pdf"))
            .thenReturn(new PaddleOCRClient.OCRResult(false, null, 0, 0, "OCR failed"));

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertEquals(poorTikaText, result.text());
        assertEquals("tika", result.extractionMethod());
    }

    @Test
    void extractText_shouldHandleTikaParseException() {
        // Arrange
        Resource resource = createTestResource("corrupted.pdf");
        when(tikaParser.parseDocument(resource)).thenThrow(new RuntimeException("Parse error"));
        when(paddleOCRClient.isEnabled()).thenReturn(true);
        when(paddleOCRClient.isAvailable()).thenReturn(true);
        when(paddleOCRClient.performOCR(resource, "application/pdf"))
            .thenReturn(new PaddleOCRClient.OCRResult(true, "OCR text", 1, 0.9, null));

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertEquals("OCR text", result.text());
        assertEquals("paddleocr", result.extractionMethod());
    }

    @Test
    void extractText_shouldReturnErrorWhenBothMethodsFail() {
        // Arrange
        Resource resource = createTestResource("corrupted.pdf");
        when(tikaParser.parseDocument(resource)).thenThrow(new RuntimeException("Parse error"));
        when(paddleOCRClient.isEnabled()).thenReturn(true);
        when(paddleOCRClient.isAvailable()).thenReturn(true);
        when(paddleOCRClient.performOCR(resource, "application/pdf"))
            .thenReturn(new PaddleOCRClient.OCRResult(false, null, 0, 0, "OCR also failed"));

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "application/pdf");

        // Assert
        assertFalse(result.success());
        assertNotNull(result.error());
    }

    @Test
    void extractText_shouldCombineMultipleDocumentsFromTika() {
        // Arrange
        Resource resource = createTestResource("multi-page.pdf");
        String page1 = "First page content with enough text to pass threshold.";
        String page2 = "Second page content with enough text to pass threshold.";

        Document doc1 = new Document(page1);
        Document doc2 = new Document(page2);
        when(tikaParser.parseDocument(resource)).thenReturn(List.of(doc1, doc2));

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertTrue(result.text().contains(page1));
        assertTrue(result.text().contains(page2));
        assertEquals("tika", result.extractionMethod());
    }

    @Test
    void extractText_shouldHandleNonPDFFiles() {
        // Arrange - DOCX file
        Resource resource = createTestResource("document.docx");
        String tikaText = "This is a Word document with sufficient text content.";
        Document tikaDoc = new Document(tikaText);

        when(tikaParser.parseDocument(resource)).thenReturn(List.of(tikaDoc));

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(
            resource, "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

        // Assert
        assertTrue(result.success());
        assertEquals(tikaText, result.text());
        assertEquals("tika", result.extractionMethod());
        // OCR should not be attempted for non-PDF files
        verify(paddleOCRClient, never()).performOCR(any(), any());
    }

    @Test
    void extractText_shouldHandlePlainTextFiles() {
        // Arrange - TXT file
        Resource resource = createTestResource("readme.txt");
        String tikaText = "This is plain text content.";
        Document tikaDoc = new Document(tikaText);

        when(tikaParser.parseDocument(resource)).thenReturn(List.of(tikaDoc));

        // Act
        HybridOCRService.ExtractionResult result = hybridOCRService.extractText(resource, "text/plain");

        // Assert
        assertTrue(result.success());
        assertEquals(tikaText, result.text());
        assertEquals("tika", result.extractionMethod());
    }

    @Test
    void isTextExtractionPoor_shouldConsiderPageCount() {
        // Use a service with higher threshold for testing
        HybridOCRService strictService = new HybridOCRService(tikaParser, paddleOCRClient, 100);

        Resource resource = createTestResource("scanned.pdf");
        // 150 chars for 2 pages = 75 chars/page < 100 threshold
        String text = "A".repeat(150);
        Document tikaDoc = new Document(text);

        when(tikaParser.parseDocument(resource)).thenReturn(List.of(tikaDoc, new Document("")));
        when(paddleOCRClient.isEnabled()).thenReturn(true);
        when(paddleOCRClient.isAvailable()).thenReturn(true);
        when(paddleOCRClient.performOCR(resource, "application/pdf"))
            .thenReturn(new PaddleOCRClient.OCRResult(true, "Better OCR text", 2, 0.9, null));

        // Act
        HybridOCRService.ExtractionResult result = strictService.extractText(resource, "application/pdf");

        // Assert - should trigger OCR because chars per page is below threshold
        assertEquals("paddleocr", result.extractionMethod());
    }

    private Resource createTestResource(String filename) {
        return new ByteArrayResource("test content".getBytes()) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
    }
}
