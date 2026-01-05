package com.advansys.legal_ai_assistant.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * HTTP client for PaddleOCR Docker container REST API.
 * Provides OCR capabilities for PDF and image files.
 */
@Service
public class PaddleOCRClient {

    private static final Logger log = LoggerFactory.getLogger(PaddleOCRClient.class);

    private final String paddleOcrUrl;
    private final int timeout;
    private final boolean enabled;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public PaddleOCRClient(
            @Value("${paddleocr.url:http://localhost:8866}") String paddleOcrUrl,
            @Value("${paddleocr.timeout:60000}") int timeout,
            @Value("${paddleocr.enabled:true}") boolean enabled) {
        this.paddleOcrUrl = paddleOcrUrl;
        this.timeout = timeout;
        this.enabled = enabled;
        this.restTemplate = createRestTemplate(timeout);
        this.objectMapper = new ObjectMapper();
    }

    private RestTemplate createRestTemplate(int timeout) {
        RestTemplate template = new RestTemplate();
        // Configure timeouts using SimpleClientHttpRequestFactory
        org.springframework.http.client.SimpleClientHttpRequestFactory factory =
            new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(timeout));
        factory.setReadTimeout(Duration.ofMillis(timeout));
        template.setRequestFactory(factory);
        return template;
    }

    /**
     * Performs OCR on the given resource (PDF or image file).
     *
     * @param resource The file resource to process
     * @param contentType The MIME type of the file
     * @return OCRResult containing extracted text or error information
     */
    public OCRResult performOCR(Resource resource, String contentType) {
        if (!enabled) {
            return new OCRResult(false, null, 0, 0.0, "PaddleOCR is disabled");
        }

        try {
            log.info("Sending file to PaddleOCR for processing: {}", resource.getFilename());

            // Prepare multipart request
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", resource);

            HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

            // Send request
            ResponseEntity<String> response = restTemplate.postForEntity(
                paddleOcrUrl + "/ocr",
                requestEntity,
                String.class
            );

            // Parse response
            return parseOCRResponse(response);

        } catch (RestClientException e) {
            log.error("Failed to connect to PaddleOCR service: {}", e.getMessage());
            return new OCRResult(false, null, 0, 0.0, "Failed to connect to OCR service: " + e.getMessage());
        } catch (Exception e) {
            log.error("Error during OCR processing: {}", e.getMessage(), e);
            return new OCRResult(false, null, 0, 0.0, "OCR processing error: " + e.getMessage());
        }
    }

    private OCRResult parseOCRResponse(ResponseEntity<String> response) {
        try {
            JsonNode json = objectMapper.readTree(response.getBody());

            boolean success = json.has("success") && json.get("success").asBoolean();

            if (!success || response.getStatusCode().isError()) {
                String error = json.has("error") ? json.get("error").asText() : "Unknown error";
                return new OCRResult(false, null, 0, 0.0, error);
            }

            String text = json.has("text") ? json.get("text").asText() : "";
            int pages = json.has("pages") ? json.get("pages").asInt() : 1;
            double confidence = json.has("confidence") ? json.get("confidence").asDouble() : 0.0;

            log.info("OCR completed: {} pages, {} characters extracted, confidence: {}",
                pages, text.length(), confidence);

            return new OCRResult(true, text, pages, confidence, null);

        } catch (Exception e) {
            log.error("Failed to parse OCR response: {}", e.getMessage());
            return new OCRResult(false, null, 0, 0.0, "Failed to parse OCR response: " + e.getMessage());
        }
    }

    /**
     * Checks if the PaddleOCR service is available.
     *
     * @return true if the service is healthy and responding
     */
    public boolean isAvailable() {
        if (!enabled) {
            return false;
        }

        try {
            ResponseEntity<String> response = restTemplate.getForEntity(
                paddleOcrUrl + "/health",
                String.class
            );
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.debug("PaddleOCR health check failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Returns whether PaddleOCR is enabled in configuration.
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Returns the configured PaddleOCR URL.
     */
    public String getPaddleOcrUrl() {
        return paddleOcrUrl;
    }

    /**
     * Result of an OCR operation.
     */
    public record OCRResult(
        boolean success,
        String text,
        int pages,
        double confidence,
        String error
    ) {
        public boolean hasText() {
            return text != null && !text.isBlank();
        }

        public int getTextLength() {
            return text != null ? text.length() : 0;
        }
    }
}
