FROM python:3.10-slim

# Install system dependencies
RUN apt-get update && apt-get install -y \
    libgl1-mesa-glx \
    libglib2.0-0 \
    libsm6 \
    libxext6 \
    libxrender-dev \
    libgomp1 \
    poppler-utils \
    && rm -rf /var/lib/apt/lists/*

# Install Python dependencies
RUN pip install --no-cache-dir \
    paddlepaddle==2.5.2 \
    paddleocr==2.7.3 \
    flask==3.0.0 \
    gunicorn==21.2.0 \
    pdf2image==1.16.3

# Pre-download PaddleOCR models
RUN python -c "from paddleocr import PaddleOCR; PaddleOCR(use_angle_cls=True, lang='en', use_gpu=False)"

# Copy server code
COPY paddleocr_server.py /app/paddleocr_server.py

WORKDIR /app

EXPOSE 8866

# Use gunicorn for production
CMD ["gunicorn", "--bind", "0.0.0.0:8866", "--timeout", "300", "--workers", "2", "paddleocr_server:app"]
