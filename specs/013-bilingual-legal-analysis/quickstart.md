# Quickstart: Bilingual Legal Document Analysis

**Feature**: `013-bilingual-legal-analysis`
**Branch**: `013-bilingual-legal-analysis`

A ~10-minute walkthrough to validate the feature end-to-end once implementation lands. Uses the existing Docker Compose stack. You'll ingest an English NDA, an Arabic investment agreement, and an employment contract (out-of-scope type), then exercise summary, risk, and Q&A in both languages.

---

## Prerequisites

- Repository checked out on branch `013-bilingual-legal-analysis`.
- `.env` at the repo root contains `OPENAI_API_KEY` and `GOOGLE_AI_GEMINI_API_KEY` (same as feature 012).
- Docker + Docker Compose available.
- Three sample documents at hand (filenames are suggestions; use whatever you have):
  - `sample-nda-en.pdf` — an NDA written in English
  - `sample-investment-ar.pdf` — an investment agreement written in Arabic
  - `sample-employment-en.pdf` — an employment contract in English (to exercise the `OTHER` best-effort path)

## 1. Start the stack

```bash
docker compose up -d
```

Wait for `/actuator/health` to report `UP`:

```bash
curl -sf http://localhost:8080/actuator/health | jq '.status'
# expect: "UP"
```

## 2. Log in and capture a session cookie

```bash
curl -s -c /tmp/cookies.txt -X POST http://localhost:8080/login \
  -d "username=<YOUR_USER>&password=<YOUR_PASSWORD>"
```

All subsequent requests reuse `-b /tmp/cookies.txt`.

Create a new chat session:

```bash
SESSION_ID="qa-$(date +%s)"
echo "Using session: $SESSION_ID"
```

## 3. Upload an English NDA — expect auto-classification

```bash
curl -s -b /tmp/cookies.txt \
  -X POST http://localhost:8080/api/session/documents/upload \
  -F "file=@sample-nda-en.pdf" \
  -F "sessionId=$SESSION_ID" | tee /tmp/nda-upload.json | jq '.classification'
```

Expected (abbreviated):
```json
{
  "detectedLanguage": "EN",
  "detectedType": "NDA",
  "confidence": 0.9 ,
  "userOverridable": true,
  "banner": null
}
```

Capture the document id:

```bash
NDA_ID=$(jq -r '.documentId' /tmp/nda-upload.json)
```

## 4. Generate summaries in both languages

**English summary**:
```bash
curl -s -b /tmp/cookies.txt -X POST \
  "http://localhost:8080/api/session/documents/$NDA_ID/summary?outputLanguage=EN" \
  | jq '{documentType, parties, effectiveDate, governingLaw}'
```

**Arabic summary** (same document, different language):
```bash
curl -s -b /tmp/cookies.txt -X POST \
  "http://localhost:8080/api/session/documents/$NDA_ID/summary?outputLanguage=AR" \
  | jq '{documentType, parties, effectiveDate, governingLaw, markdown}'
```

### What to verify

- `parties` list, `effectiveDate`, and numeric fields are **identical byte-for-byte** between the two responses (SC-010).
- The Arabic `markdown` string contains Arabic-script characters and uses `<bdi>` tags around any quoted English passages.
- `disclaimer` is non-empty in both responses (FR-013).
- The second call is noticeably faster than the first — cache hit (R7).

## 5. Generate a risk report — verify severity ordering and citations

```bash
curl -s -b /tmp/cookies.txt -X POST \
  "http://localhost:8080/api/session/documents/$NDA_ID/risks?outputLanguage=EN" \
  | jq '{summaryCounts, overallAssessment, findings: [.findings[] | {severity, title, sourceLocation}]}'
```

### What to verify

- `summaryCounts.total == findings.length`, and `high + medium + low == total`.
- `overallAssessment` follows the derivation rule (any HIGH → `HIGH_RISK`, etc.).
- Every `finding.quotedSourcePassage` is verbatim text from the PDF (not translated, not paraphrased).
- Repeat the call with `outputLanguage=AR` and confirm the `severity`, `category`, and `quotedSourcePassage` fields are **unchanged** across languages; only `title`, `explanation`, `mitigation`, and `markdown` change.

## 6. Upload an Arabic investment agreement

```bash
curl -s -b /tmp/cookies.txt -X POST http://localhost:8080/api/session/documents/upload \
  -F "file=@sample-investment-ar.pdf" \
  -F "sessionId=$SESSION_ID" | tee /tmp/inv-upload.json | jq '.classification'
```

Expect `detectedLanguage: "AR"`, `detectedType: "INVESTMENT"`. Capture the id:

```bash
INV_ID=$(jq -r '.documentId' /tmp/inv-upload.json)
```

Request an English summary of the Arabic document:

```bash
curl -s -b /tmp/cookies.txt -X POST \
  "http://localhost:8080/api/session/documents/$INV_ID/summary?outputLanguage=EN" \
  | jq '{parties, monetaryAmounts, termDescription}'
```

### What to verify

- Party names and monetary amounts appear correctly — numeric values are preserved, not transliterated.
- Investment-specific fields (vesting / lock-up / anti-dilution) surface under `notableClauses`.

## 7. Upload an employment contract — expect best-effort banner

```bash
curl -s -b /tmp/cookies.txt -X POST http://localhost:8080/api/session/documents/upload \
  -F "file=@sample-employment-en.pdf" \
  -F "sessionId=$SESSION_ID" | tee /tmp/emp-upload.json | jq '.classification'
```

Expected:
```json
{
  "detectedLanguage": "EN",
  "detectedType": "OTHER",
  "confidence": 0.x,
  "userOverridable": true,
  "banner": "Unsupported document type — best-effort analysis applied"
}
```

```bash
EMP_ID=$(jq -r '.documentId' /tmp/emp-upload.json)
```

Request a summary and verify the banner appears in the `markdown`:

```bash
curl -s -b /tmp/cookies.txt -X POST \
  "http://localhost:8080/api/session/documents/$EMP_ID/summary?outputLanguage=EN" \
  | jq -r '.bannerMessage, (.markdown | split("\n")[0:3] | join("\n"))'
```

Optional: override the type to `CONTRACT` and confirm the banner disappears on the next summary call:

```bash
curl -s -b /tmp/cookies.txt -X PATCH \
  "http://localhost:8080/api/session/documents/$EMP_ID/classification" \
  -H "Content-Type: application/json" \
  -d '{"documentType":"CONTRACT"}'
```

## 8. Bilingual Q&A — question in Arabic, answer in English (and vice versa)

```bash
curl -N -s -b /tmp/cookies.txt \
  -X POST "http://localhost:8080/api/chat/stream?outputLanguage=EN" \
  -H "Content-Type: application/json" \
  -d "{\"sessionId\":\"$SESSION_ID\",\"message\":\"متى تنتهي اتفاقية عدم الإفشاء؟\"}"
```

Expect the streamed answer to be in English and to cite a specific clause from the NDA (SC-007). Then ask an English question and request Arabic output:

```bash
curl -N -s -b /tmp/cookies.txt \
  -X POST "http://localhost:8080/api/chat/stream?outputLanguage=AR" \
  -H "Content-Type: application/json" \
  -d "{\"sessionId\":\"$SESSION_ID\",\"message\":\"What is the confidentiality duration?\"}"
```

Ask a question whose answer is not in the document:

```bash
curl -N -s -b /tmp/cookies.txt \
  -X POST "http://localhost:8080/api/chat/stream?outputLanguage=EN" \
  -H "Content-Type: application/json" \
  -d "{\"sessionId\":\"$SESSION_ID\",\"message\":\"What is the CEO's salary?\"}"
```

Expect the assistant to state the document does not contain that information (FR-012, SC-008) rather than inventing one.

## 9. UI smoke test in the browser

1. Open `http://localhost:8080/` and log in.
2. Toggle the **Output language** control in the chat header between English and Arabic.
3. Upload `sample-investment-ar.pdf`; confirm the classification banner renders and the detected language/type appear in the document pill.
4. Click **Summary** and **Risks** buttons; verify both render correctly RTL when Arabic is selected and LTR when English is selected.
5. Ask a question in Arabic; confirm the answer renders right-to-left with English citations embedded in left-to-right `<bdi>` runs.

## 10. Clean up

```bash
docker compose down
```

(Session cookies and uploaded documents are ephemeral — no persistence between restarts given the current Redis/volumes setup.)

---

## Troubleshooting

| Symptom                                                          | Likely cause                                        | Fix                                                                   |
|------------------------------------------------------------------|-----------------------------------------------------|-----------------------------------------------------------------------|
| Upload returns `Unexpected token '<', "<!DOCTYPE"...`            | Session cookie missing or expired                   | Re-run step 2 to log in and save a fresh cookie.                      |
| Summary call returns 409                                         | Document still in CLASSIFYING / EMBEDDING state     | Poll `GET /api/session/documents/{id}` until status is `READY`.        |
| Arabic output renders left-to-right                              | `.rtl` class not applied to message container       | Verify `outputLanguage=AR` in request and check `chat.js` RTL toggle. |
| Numeric parity test fails between EN and AR summaries            | Prompt failing to constrain numeric fields verbatim | Inspect `BilingualSummaryPrompt`; add few-shot covering the failing shape. |
| OCR-quality warning on a native-text PDF                         | Tika extraction fell below char-density threshold   | Check `ExtractionStrategy` and reprocess with `?extractionStrategy=tika`. |
