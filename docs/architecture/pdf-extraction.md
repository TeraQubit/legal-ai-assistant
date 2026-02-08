# PDF Extraction Architecture

**Hybrid OCR + native text extraction** — Apache Tika with OCR fallback for scanned documents.

---

## Extraction Pipeline Overview

```mermaid
flowchart TD
    Start([PDF Upload]) --> Validate[File Validation]
    Validate --> Type{PDF Type?}
    
    Type -->|Native PDF| Tika[Apache Tika Parser]
    Type -->|Scanned/Image PDF| OCR[Tesseract OCR]
    
    Tika --> Quality{Text Quality Check}
    Quality -->|Good Quality| Extract[Extracted Text]
    Quality -->|Low Quality| OCR
    
    OCR --> Language[Language Detection]
    Language --> Process[OCR Processing]
    Process --> Extract
    
    Extract --> Clean[Text Cleaning]
    Clean --> Metadata[Extract Metadata]
    Metadata --> Store[(Storage)]
    
    style Tika fill:#4a90e2,color:#fff
    style OCR fill:#f39c12,color:#fff
    style Store fill:#50c878,color:#fff
```

**Decision Logic**:
1. **Native PDF** → Try Tika first → Check text quality
2. **Low quality** (<50 words) → Fallback to OCR
3. **Scanned PDF** → Direct OCR processing

---

## Strategy Pattern Implementation

### PdfExtractionStrategy Interface

```java
public interface PdfExtractionStrategy {
    String extractText(InputStream pdfStream) throws IOException;
    boolean canHandle(InputStream pdfStream);
    String getStrategyName();
}
```

---

### Strategy 1: Native PDF Extraction (Apache Tika)

**Use Case**: Digital PDFs with embedded text (contracts, agreements, legal documents)

```java
@Component
public class TikaNativePdfStrategy implements PdfExtractionStrategy {
    
    private final Tika tika = new Tika();
    private final BodyContentHandler handler = new BodyContentHandler(-1);  // No limit
    
    @Override
    public String extractText(InputStream pdfStream) throws IOException {
        try {
            Metadata metadata = new Metadata();
            ParseContext context = new ParseContext();
            
            // Use PDFParser for native text extraction
            PDFParser parser = new PDFParser();
            parser.parse(pdfStream, handler, metadata, context);
            
            return handler.toString();
        } catch (SAXException | TikaException e) {
            throw new IOException("Tika extraction failed", e);
        }
    }
    
    @Override
    public boolean canHandle(InputStream pdfStream) {
        try {
            // Check if PDF contains extractable text
            String sample = tika.parseToString(pdfStream).trim();
            return sample.split("\\s+").length > 50;  // At least 50 words
        } catch (Exception e) {
            return false;
        }
    }
    
    @Override
    public String getStrategyName() {
        return "TIKA_NATIVE";
    }
}
```

**Advantages**:
- ✅ Fast (100-500ms per document)
- ✅ Preserves structure (paragraphs, spacing)
- ✅ High accuracy for digital PDFs
- ✅ Low resource usage

**Limitations**:
- ❌ Fails on scanned PDFs
- ❌ Poor results for image-based PDFs

---

### Strategy 2: OCR Extraction (Tesseract)

**Use Case**: Scanned documents, images embedded in PDFs, low-quality native PDFs

```java
@Component
public class TesseractOcrStrategy implements PdfExtractionStrategy {
    
    @Value("${ocr.language:eng}")
    private String ocrLanguage;
    
    @Value("${ocr.dpi:300}")
    private int dpi;
    
    private final Tesseract tesseract;
    
    public TesseractOcrStrategy() {
        tesseract = new Tesseract();
        tesseract.setDatapath("/usr/share/tesseract-ocr/4.00/tessdata");
        tesseract.setLanguage(ocrLanguage);
        tesseract.setPageSegMode(1);  // Automatic page segmentation with OSD
        tesseract.setOcrEngineMode(3); // Default: Neural nets LSTM engine
    }
    
    @Override
    public String extractText(InputStream pdfStream) throws IOException {
        try {
            // 1. Convert PDF pages to images
            List<BufferedImage> images = convertPdfToImages(pdfStream, dpi);
            
            // 2. OCR each page
            StringBuilder fullText = new StringBuilder();
            for (int i = 0; i < images.size(); i++) {
                String pageText = tesseract.doOCR(images.get(i));
                fullText.append(String.format("\n--- Page %d ---\n", i + 1));
                fullText.append(pageText);
            }
            
            return fullText.toString();
            
        } catch (TesseractException e) {
            throw new IOException("OCR extraction failed", e);
        }
    }
    
    private List<BufferedImage> convertPdfToImages(InputStream pdfStream, int dpi) 
            throws IOException {
        PDDocument document = PDDocument.load(pdfStream);
        PDFRenderer renderer = new PDFRenderer(document);
        
        List<BufferedImage> images = new ArrayList<>();
        for (int page = 0; page < document.getNumberOfPages(); page++) {
            BufferedImage image = renderer.renderImageWithDPI(page, dpi, ImageType.RGB);
            images.add(image);
        }
        
        document.close();
        return images;
    }
    
    @Override
    public boolean canHandle(InputStream pdfStream) {
        // OCR can handle any PDF, but is the fallback strategy
        return true;
    }
    
    @Override
    public String getStrategyName() {
        return "TESSERACT_OCR";
    }
}
```

**Configuration**:
| Property | Default | Purpose |
|----------|---------|---------|
| `ocr.language` | `eng` | Tesseract language model (eng, ara, fra, etc.) |
| `ocr.dpi` | `300` | Rendering resolution (higher = better quality, slower) |
| `ocr.page-seg-mode` | `1` | Page segmentation mode (1=auto, 6=single block) |
| `ocr.engine-mode` | `3` | OCR engine (3=default, 2=cube only, 1=LSTM only) |

**Advantages**:
- ✅ Works on scanned documents
- ✅ Handles image-based PDFs
- ✅ Multi-language support (100+ languages)

**Limitations**:
- ❌ Slow (5-10 seconds per page)
- ❌ Lower accuracy (90-95% vs 99%+ for native)
- ❌ High CPU usage
- ❌ Loses formatting

---

### Strategy 3: Hybrid Extraction

**Use Case**: Unknown PDF type, maximize success rate

```java
@Component
public class HybridPdfStrategy implements PdfExtractionStrategy {
    
    private final TikaNativePdfStrategy nativeStrategy;
    private final TesseractOcrStrategy ocrStrategy;
    
    @Override
    public String extractText(InputStream pdfStream) throws IOException {
        // 1. Try native extraction first
        ByteArrayOutputStream buffer = toBuffer(pdfStream);
        
        try {
            if (nativeStrategy.canHandle(bufferToStream(buffer))) {
                String nativeText = nativeStrategy.extractText(bufferToStream(buffer));
                
                // Quality check: At least 100 words
                if (nativeText.split("\\s+").length >= 100) {
                    log.info("Extraction strategy: TIKA_NATIVE (high quality)");
                    return nativeText;
                }
            }
        } catch (IOException e) {
            log.warn("Native extraction failed, falling back to OCR: {}", e.getMessage());
        }
        
        // 2. Fallback to OCR
        log.info("Extraction strategy: TESSERACT_OCR (fallback)");
        return ocrStrategy.extractText(bufferToStream(buffer));
    }
    
    @Override
    public boolean canHandle(InputStream pdfStream) {
        return true;  // Hybrid can always handle
    }
    
    @Override
    public String getStrategyName() {
        return "HYBRID";
    }
}
```

**Decision Tree**:
```
IF native extraction succeeds AND word count >= 100
    THEN return native result (fast path)
ELSE
    Fallback to OCR (slow path)
```

---

## Text Cleaning Pipeline

### PostProcessingService.java

```java
@Service
public class TextPostProcessingService {
    
    public String cleanExtractedText(String rawText) {
        String cleaned = rawText;
        
        // 1. Remove excessive whitespace
        cleaned = cleaned.replaceAll("\\s+", " ");
        
        // 2. Fix common OCR errors
        cleaned = fixCommonOcrErrors(cleaned);
        
        // 3. Remove page headers/footers
        cleaned = removeHeadersFooters(cleaned);
        
        // 4. Normalize unicode characters
        cleaned = Normalizer.normalize(cleaned, Normalizer.Form.NFC);
        
        // 5. Trim
        return cleaned.trim();
    }
    
    private String fixCommonOcrErrors(String text) {
        Map<String, String> corrections = Map.of(
            "\\bl\\b", "I",           // Lowercase L → uppercase I
            "\\b0\\b", "O",           // Zero → letter O (context-dependent)
            "\\brn\\b", "m",          // r+n → m
            "\\bvv\\b", "w",          // v+v → w
            "\\bcl\\b", "d",          // c+l → d
            "(?<=[a-z])I(?=[a-z])", "l"  // I between lowercase → l
        );
        
        for (Map.Entry<String, String> entry : corrections.entrySet()) {
            text = text.replaceAll(entry.getKey(), entry.getValue());
        }
        
        return text;
    }
    
    private String removeHeadersFooters(String text) {
        // Remove repeated headers/footers (appears on multiple pages)
        String[] lines = text.split("\n");
        Map<String, Integer> lineFrequency = new HashMap<>();
        
        // Count line frequency
        for (String line : lines) {
            if (line.trim().length() > 10) {  // Ignore short lines
                lineFrequency.merge(line.trim(), 1, Integer::sum);
            }
        }
        
        // Remove lines that appear more than 50% of pages
        int pageCount = text.split("--- Page \\d+ ---").length;
        int threshold = pageCount / 2;
        
        return Arrays.stream(lines)
            .filter(line -> lineFrequency.getOrDefault(line.trim(), 0) <= threshold)
            .collect(Collectors.joining("\n"));
    }
}
```

---

## Metadata Extraction

### DocumentMetadata.java

```java
@Entity
public class DocumentMetadata {
    @Id
    private Long id;
    
    private String filename;
    private String mimeType;
    private Long fileSizeBytes;
    
    // PDF-specific metadata
    private String title;
    private String author;
    private String subject;
    private String keywords;
    private LocalDateTime createdDate;
    private LocalDateTime modifiedDate;
    
    private Integer pageCount;
    private String pdfVersion;
    private Boolean encrypted;
    
    // Extraction metadata
    private String extractionStrategy;  // TIKA_NATIVE, TESSERACT_OCR, HYBRID
    private Integer extractedWordCount;
    private Long extractionTimeMs;
}
```

### Metadata Extraction Implementation

```java
@Service
public class MetadataExtractionService {
    
    public DocumentMetadata extractMetadata(InputStream pdfStream, String filename) 
            throws IOException {
        Metadata tikaMetadata = new Metadata();
        ParseContext context = new ParseContext();
        
        try {
            AutoDetectParser parser = new AutoDetectParser();
            ContentHandler handler = new BodyContentHandler(-1);
            parser.parse(pdfStream, handler, tikaMetadata, context);
            
            DocumentMetadata metadata = new DocumentMetadata();
            metadata.setFilename(filename);
            metadata.setMimeType(tikaMetadata.get("Content-Type"));
            metadata.setTitle(tikaMetadata.get("dc:title"));
            metadata.setAuthor(tikaMetadata.get("Author"));
            metadata.setSubject(tikaMetadata.get("subject"));
            metadata.setKeywords(tikaMetadata.get("Keywords"));
            
            // Parse dates
            String created = tikaMetadata.get("Creation-Date");
            if (created != null) {
                metadata.setCreatedDate(LocalDateTime.parse(created, ISO_DATE_TIME));
            }
            
            // Parse page count
            String pages = tikaMetadata.get("xmpTPg:NPages");
            if (pages != null) {
                metadata.setPageCount(Integer.parseInt(pages));
            }
            
            return metadata;
            
        } catch (SAXException | TikaException e) {
            throw new IOException("Metadata extraction failed", e);
        }
    }
}
```

---

## Performance Characteristics

### Extraction Times (50-page contract)

| Strategy | Time | CPU Usage | Accuracy |
|----------|------|-----------|----------|
| **Tika Native** | 500ms | Low (5%) | 99%+ |
| **Tesseract OCR (300 DPI)** | 45s | High (80-100%) | 92-95% |
| **Tesseract OCR (150 DPI)** | 20s | High (80-100%) | 88-90% |
| **Hybrid (native success)** | 500ms | Low (5%) | 99%+ |
| **Hybrid (OCR fallback)** | 46s | High (80-100%) | 92-95% |

### Memory Usage

| Operation | Memory |
|-----------|--------|
| PDF load (Apache PDFBox) | ~50 MB per document |
| Image rendering (300 DPI) | ~5 MB per page |
| Tesseract OCR | ~100 MB (model loading) |
| **Total for OCR** | ~300-500 MB |

**Recommendation**: Native extraction preferred, OCR only when necessary

---

## Error Handling

### Common Errors & Solutions

#### 1. Encrypted PDF

**Error**: `PDDocument.load() throws IOException: Password required`

**Solution**:
```java
if (document.isEncrypted()) {
    try {
        // Try empty password first
        document.setAllSecurityToBeRemoved(true);
    } catch (Exception e) {
        throw new SecurityException("PDF is password-protected. Please provide password.");
    }
}
```

#### 2. Corrupted PDF

**Error**: `TikaException: Unable to parse PDF`

**Solution**:
```java
try {
    return tikaNativeStrategy.extractText(pdfStream);
} catch (IOException e) {
    log.warn("Corrupted PDF detected: {}", e.getMessage());
    
    // Attempt repair with PDFBox
    PDDocument repaired = repairPdf(pdfStream);
    return extractFromDocument(repaired);
}
```

#### 3. OCR Language Not Found

**Error**: `TesseractException: Tesseract data not found`

**Solution**:
```bash
# Install missing language packs
sudo apt-get install tesseract-ocr-eng tesseract-ocr-ara

# Or download from GitHub
wget https://github.com/tesseract-ocr/tessdata/raw/main/eng.traineddata
sudo mv eng.traineddata /usr/share/tesseract-ocr/4.00/tessdata/
```

#### 4. Out of Memory (Large PDFs)

**Error**: `OutOfMemoryError: Java heap space`

**Solution**:
```yaml
# application.yml
spring:
  servlet:
    multipart:
      max-file-size: 10MB      # Limit file size
      max-request-size: 10MB

# JVM options
-Xms512m -Xmx2048m
```

Or process pages incrementally:
```java
for (int page = 0; page < document.getNumberOfPages(); page++) {
    String pageText = extractPage(document, page);
    processChunk(pageText);  // Process immediately, don't accumulate
}
```

---

## Configuration Reference

### application.yml

```yaml
pdf:
  extraction:
    default-strategy: HYBRID  # TIKA_NATIVE, TESSERACT_OCR, HYBRID
    
    tika:
      max-string-length: -1   # No limit (use -1)
      handler-type: BODY      # BODY, METADATA, SAX
    
    ocr:
      enabled: true
      language: eng           # Tesseract language
      dpi: 300                # Image rendering DPI
      page-seg-mode: 1        # Automatic segmentation
      engine-mode: 3          # Neural nets LSTM
      timeout-seconds: 300    # 5 minutes per document
    
    hybrid:
      quality-threshold: 100  # Minimum word count for native
      fallback-enabled: true  # Enable OCR fallback
  
  cleanup:
    remove-headers: true      # Remove repeated headers/footers
    fix-ocr-errors: true      # Apply OCR error corrections
    normalize-unicode: true   # Normalize unicode characters
```

---

## Monitoring & Metrics

### Custom Metrics

```java
@Component
public class PdfExtractionMetrics {
    private final MeterRegistry meterRegistry;
    
    public void recordExtraction(String strategy, long durationMs, boolean success) {
        Timer.builder("pdf.extraction.duration")
            .tag("strategy", strategy)
            .tag("success", String.valueOf(success))
            .register(meterRegistry)
            .record(Duration.ofMillis(durationMs));
        
        Counter.builder("pdf.extraction.total")
            .tag("strategy", strategy)
            .tag("success", String.valueOf(success))
            .register(meterRegistry)
            .increment();
    }
}
```

**Prometheus Queries**:
```promql
# Average extraction time by strategy
avg by (strategy) (pdf_extraction_duration_seconds)

# Success rate
sum by (strategy) (pdf_extraction_total{success="true"})
/
sum by (strategy) (pdf_extraction_total)

# OCR usage percentage
sum(pdf_extraction_total{strategy="TESSERACT_OCR"})
/
sum(pdf_extraction_total)
```

---

## Future Enhancements

### Potential Improvements

1. **Parallel Page Processing**: OCR multiple pages concurrently
   ```java
   List<CompletableFuture<String>> futures = pages.stream()
       .map(page -> CompletableFuture.supplyAsync(() -> tesseract.doOCR(page)))
       .collect(Collectors.toList());
   ```

2. **Layout Preservation**: Use `pdftohtml` to preserve structure
   ```bash
   pdftohtml -noframes -xml document.pdf output.xml
   ```

3. **Table Extraction**: Use Tabula or Camelot for table detection
   ```python
   import tabula
   tables = tabula.read_pdf("contract.pdf", pages="all")
   ```

4. **Neural PDF Parsing**: Use LayoutLM or similar models for better structure understanding

5. **Cloud OCR Integration**: Google Vision API, AWS Textract for better accuracy
   ```java
   TextractClient textract = TextractClient.create();
   DetectDocumentTextRequest request = ...;
   DetectDocumentTextResponse response = textract.detectDocumentText(request);
   ```

---

## Related Documentation

- [System Overview](./overview.md) — PDF extraction in overall architecture
- [RAG Pipeline](./rag-pipeline.md) — Document chunking after extraction
- [Monitoring > Custom Metrics](../monitoring/custom-metrics.md) — PDF extraction metrics
- [Configuration Reference](../configuration/reference.md) — PDF extraction configuration
- [Troubleshooting](../troubleshooting.md) — Common PDF extraction issues
