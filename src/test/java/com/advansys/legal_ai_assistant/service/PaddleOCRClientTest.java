package com.advansys.legal_ai_assistant.service;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.*;

class PaddleOCRClientTest {

    private WireMockServer wireMockServer;
    private PaddleOCRClient paddleOCRClient;

    @BeforeEach
    void setUp() {
        wireMockServer = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMockServer.start();
        WireMock.configureFor("localhost", wireMockServer.port());

        String paddleOcrUrl = "http://localhost:" + wireMockServer.port();
        paddleOCRClient = new PaddleOCRClient(paddleOcrUrl, 60000, true);
    }

    @AfterEach
    void tearDown() {
        wireMockServer.stop();
    }

    @Test
    void performOCR_shouldReturnExtractedText() {
        // Arrange
        String expectedText = "This is extracted text from the document.";
        stubFor(post(urlEqualTo("/ocr"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "text": "%s",
                        "pages": 1,
                        "confidence": 0.95,
                        "success": true
                    }
                    """.formatted(expectedText))));

        Resource resource = new ByteArrayResource("fake pdf content".getBytes()) {
            @Override
            public String getFilename() {
                return "test.pdf";
            }
        };

        // Act
        PaddleOCRClient.OCRResult result = paddleOCRClient.performOCR(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertEquals(expectedText, result.text());
        assertEquals(1, result.pages());
        assertEquals(0.95, result.confidence(), 0.01);
    }

    @Test
    void performOCR_shouldHandleMultiPagePDF() {
        // Arrange
        String expectedText = "Page 1 content\n\nPage 2 content";
        stubFor(post(urlEqualTo("/ocr"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "text": "%s",
                        "pages": 2,
                        "confidence": 0.92,
                        "success": true
                    }
                    """.formatted(expectedText.replace("\n", "\\n")))));

        Resource resource = new ByteArrayResource("fake pdf content".getBytes()) {
            @Override
            public String getFilename() {
                return "multi-page.pdf";
            }
        };

        // Act
        PaddleOCRClient.OCRResult result = paddleOCRClient.performOCR(resource, "application/pdf");

        // Assert
        assertTrue(result.success());
        assertEquals(2, result.pages());
    }

    @Test
    void performOCR_shouldHandleServerError() {
        // Arrange
        stubFor(post(urlEqualTo("/ocr"))
            .willReturn(aResponse()
                .withStatus(500)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "error": "Internal server error",
                        "success": false
                    }
                    """)));

        Resource resource = new ByteArrayResource("fake pdf content".getBytes()) {
            @Override
            public String getFilename() {
                return "test.pdf";
            }
        };

        // Act
        PaddleOCRClient.OCRResult result = paddleOCRClient.performOCR(resource, "application/pdf");

        // Assert
        assertFalse(result.success());
        assertNotNull(result.error());
    }

    @Test
    void performOCR_shouldHandleOCRError() {
        // Arrange
        stubFor(post(urlEqualTo("/ocr"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "error": "Failed to process file",
                        "success": false
                    }
                    """)));

        Resource resource = new ByteArrayResource("corrupted content".getBytes()) {
            @Override
            public String getFilename() {
                return "corrupted.pdf";
            }
        };

        // Act
        PaddleOCRClient.OCRResult result = paddleOCRClient.performOCR(resource, "application/pdf");

        // Assert
        assertFalse(result.success());
        assertEquals("Failed to process file", result.error());
    }

    @Test
    void isAvailable_shouldReturnTrueWhenHealthy() {
        // Arrange
        stubFor(get(urlEqualTo("/health"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "status": "healthy",
                        "service": "paddleocr"
                    }
                    """)));

        // Act
        boolean available = paddleOCRClient.isAvailable();

        // Assert
        assertTrue(available);
    }

    @Test
    void isAvailable_shouldReturnFalseWhenUnhealthy() {
        // Arrange
        stubFor(get(urlEqualTo("/health"))
            .willReturn(aResponse()
                .withStatus(503)
                .withBody("Service unavailable")));

        // Act
        boolean available = paddleOCRClient.isAvailable();

        // Assert
        assertFalse(available);
    }

    @Test
    void isAvailable_shouldReturnFalseWhenConnectionFails() {
        // Stop the server to simulate connection failure
        wireMockServer.stop();

        // Act
        boolean available = paddleOCRClient.isAvailable();

        // Assert
        assertFalse(available);

        // Restart for cleanup
        wireMockServer.start();
    }

    @Test
    void performOCR_shouldHandleTimeout() {
        // Create client with very short timeout
        PaddleOCRClient shortTimeoutClient = new PaddleOCRClient(
            "http://localhost:" + wireMockServer.port(), 100, true);

        // Arrange - simulate slow response
        stubFor(post(urlEqualTo("/ocr"))
            .willReturn(aResponse()
                .withStatus(200)
                .withFixedDelay(5000) // 5 second delay
                .withBody("""
                    {"text": "delayed", "success": true}
                    """)));

        Resource resource = new ByteArrayResource("content".getBytes()) {
            @Override
            public String getFilename() {
                return "test.pdf";
            }
        };

        // Act
        PaddleOCRClient.OCRResult result = shortTimeoutClient.performOCR(resource, "application/pdf");

        // Assert
        assertFalse(result.success());
        assertNotNull(result.error());
    }

    @Test
    void isEnabled_shouldReturnConfiguredValue() {
        assertTrue(paddleOCRClient.isEnabled());

        PaddleOCRClient disabledClient = new PaddleOCRClient(
            "http://localhost:" + wireMockServer.port(), 60000, false);
        assertFalse(disabledClient.isEnabled());
    }

    @Test
    void performOCR_whenDisabled_shouldReturnError() {
        PaddleOCRClient disabledClient = new PaddleOCRClient(
            "http://localhost:" + wireMockServer.port(), 60000, false);

        Resource resource = new ByteArrayResource("content".getBytes()) {
            @Override
            public String getFilename() {
                return "test.pdf";
            }
        };

        // Act
        PaddleOCRClient.OCRResult result = disabledClient.performOCR(resource, "application/pdf");

        // Assert
        assertFalse(result.success());
        assertEquals("PaddleOCR is disabled", result.error());
    }
}
