"""
PaddleOCR REST API Server

Provides a simple HTTP interface for OCR processing of PDF and image files.
"""

import os
import tempfile
import logging
from flask import Flask, request, jsonify
from paddleocr import PaddleOCR
from pdf2image import convert_from_bytes

# Configure logging
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

app = Flask(__name__)

# Initialize PaddleOCR with English language support
# use_gpu=False for CPU-only mode, set to True if GPU is available
ocr = PaddleOCR(use_angle_cls=True, lang='en', use_gpu=False, show_log=False)


@app.route('/health', methods=['GET'])
def health():
    """Health check endpoint."""
    return jsonify({
        "status": "healthy",
        "service": "paddleocr"
    })


@app.route('/ocr', methods=['POST'])
def perform_ocr():
    """
    Perform OCR on an uploaded file.

    Accepts:
        - file: Multipart file upload (PDF or image)

    Returns:
        - text: Extracted text from the document
        - pages: Number of pages processed
        - confidence: Average confidence score
    """
    if 'file' not in request.files:
        return jsonify({"error": "No file provided"}), 400

    file = request.files['file']
    if file.filename == '':
        return jsonify({"error": "No file selected"}), 400

    try:
        file_bytes = file.read()
        content_type = file.content_type or ''
        filename = file.filename.lower()

        logger.info(f"Processing file: {filename}, content-type: {content_type}")

        # Handle PDF files
        if content_type == 'application/pdf' or filename.endswith('.pdf'):
            text, pages, avg_confidence = process_pdf(file_bytes)
        # Handle image files
        elif content_type.startswith('image/') or any(filename.endswith(ext) for ext in ['.png', '.jpg', '.jpeg', '.tiff', '.bmp']):
            text, avg_confidence = process_image(file_bytes)
            pages = 1
        else:
            return jsonify({"error": f"Unsupported file type: {content_type}"}), 400

        logger.info(f"Extracted {len(text)} characters from {pages} page(s)")

        return jsonify({
            "text": text,
            "pages": pages,
            "confidence": avg_confidence,
            "success": True
        })

    except Exception as e:
        logger.error(f"OCR processing error: {str(e)}")
        return jsonify({
            "error": str(e),
            "success": False
        }), 500


def process_pdf(pdf_bytes):
    """
    Process a PDF file by converting pages to images and running OCR.

    Returns:
        tuple: (extracted_text, page_count, average_confidence)
    """
    # Convert PDF pages to images
    images = convert_from_bytes(pdf_bytes, dpi=200)

    all_text = []
    all_confidences = []

    for i, image in enumerate(images):
        logger.info(f"Processing page {i + 1}/{len(images)}")

        # Save image to temp file (PaddleOCR needs file path or numpy array)
        with tempfile.NamedTemporaryFile(suffix='.png', delete=False) as tmp:
            image.save(tmp.name, 'PNG')
            page_text, page_confidence = extract_text_from_image(tmp.name)
            os.unlink(tmp.name)

        if page_text:
            all_text.append(page_text)
            all_confidences.extend(page_confidence)

    combined_text = '\n\n'.join(all_text)
    avg_confidence = sum(all_confidences) / len(all_confidences) if all_confidences else 0.0

    return combined_text, len(images), avg_confidence


def process_image(image_bytes):
    """
    Process a single image file.

    Returns:
        tuple: (extracted_text, average_confidence)
    """
    with tempfile.NamedTemporaryFile(suffix='.png', delete=False) as tmp:
        tmp.write(image_bytes)
        tmp.flush()
        text, confidences = extract_text_from_image(tmp.name)
        os.unlink(tmp.name)

    avg_confidence = sum(confidences) / len(confidences) if confidences else 0.0
    return text, avg_confidence


def extract_text_from_image(image_path):
    """
    Run PaddleOCR on an image file.

    Returns:
        tuple: (extracted_text, list_of_confidence_scores)
    """
    result = ocr.ocr(image_path, cls=True)

    text_lines = []
    confidences = []

    if result and result[0]:
        for line in result[0]:
            if line and len(line) >= 2:
                text = line[1][0]  # The detected text
                confidence = line[1][1]  # The confidence score
                text_lines.append(text)
                confidences.append(confidence)

    return '\n'.join(text_lines), confidences


@app.route('/ocr/base64', methods=['POST'])
def perform_ocr_base64():
    """
    Perform OCR on a base64-encoded file.

    Accepts JSON:
        - data: Base64-encoded file content
        - content_type: MIME type of the file

    Returns:
        - text: Extracted text from the document
        - pages: Number of pages processed
        - confidence: Average confidence score
    """
    import base64

    data = request.get_json()
    if not data or 'data' not in data:
        return jsonify({"error": "No data provided"}), 400

    try:
        file_bytes = base64.b64decode(data['data'])
        content_type = data.get('content_type', 'application/pdf')

        if content_type == 'application/pdf':
            text, pages, avg_confidence = process_pdf(file_bytes)
        else:
            text, avg_confidence = process_image(file_bytes)
            pages = 1

        return jsonify({
            "text": text,
            "pages": pages,
            "confidence": avg_confidence,
            "success": True
        })

    except Exception as e:
        logger.error(f"OCR processing error: {str(e)}")
        return jsonify({
            "error": str(e),
            "success": False
        }), 500


if __name__ == '__main__':
    app.run(host='0.0.0.0', port=8866, debug=True)
