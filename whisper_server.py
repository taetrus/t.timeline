"""
Minimal Whisper Server - OpenAI API compatible
Runs on http://localhost:8000

Usage:
    pip install faster-whisper fastapi uvicorn python-multipart
    python whisper_server.py

First run downloads the model (~244MB for 'small').
"""

import os
import tempfile
from pathlib import Path

from fastapi import FastAPI, UploadFile, File, Form, HTTPException
from fastapi.responses import JSONResponse
import uvicorn

# Lazy load to show startup message first
whisper_model = None

app = FastAPI(title="Whisper Server")


def get_model():
    """Lazy load the Whisper model."""
    global whisper_model
    if whisper_model is None:
        print("Loading Whisper model (downloading if needed)...")
        from faster_whisper import WhisperModel
        # Use 'small' model - good for multilingual (Turkish, English, etc.)
        # Options: tiny, base, small, medium, large-v3
        # device: 'cuda' for GPU, 'cpu' for CPU
        # compute_type: 'float16' for GPU, 'int8' for CPU
        device = "cuda" if os.environ.get("WHISPER_DEVICE", "cpu") == "cuda" else "cpu"
        compute_type = "float16" if device == "cuda" else "int8"
        whisper_model = WhisperModel(
            "small",
            device=device,
            compute_type=compute_type,
        )
        print(f"Model loaded! (device={device}, compute_type={compute_type})")
    return whisper_model


@app.get("/health")
async def health():
    """Health check endpoint."""
    return {"status": "ok"}


@app.get("/v1/models")
async def list_models():
    """List available models (OpenAI API compatible)."""
    return {
        "object": "list",
        "data": [
            {"id": "whisper-1", "object": "model", "owned_by": "local"},
            {"id": "base", "object": "model", "owned_by": "local"},
        ]
    }


@app.post("/v1/audio/transcriptions")
async def transcribe(
    file: UploadFile = File(...),
    model: str = Form(default="whisper-1"),
    language: str = Form(default=None),
    response_format: str = Form(default="json"),
):
    """
    Transcribe audio file (OpenAI API compatible).

    Accepts: mp3, mp4, mpeg, mpga, m4a, wav, webm, ogg, flac
    """
    try:
        # Save uploaded file to temp location
        suffix = Path(file.filename).suffix if file.filename else ".webm"
        with tempfile.NamedTemporaryFile(delete=False, suffix=suffix) as tmp:
            content = await file.read()
            tmp.write(content)
            tmp_path = tmp.name

        try:
            # Transcribe
            model_instance = get_model()
            segments, info = model_instance.transcribe(
                tmp_path,
                language=language,
                beam_size=5,
            )

            # Collect all segments
            text = " ".join(segment.text.strip() for segment in segments)

            print(f"Transcribed: {len(text)} chars, language={info.language}")

            if response_format == "text":
                return text

            return {
                "text": text,
                "language": info.language,
                "duration": info.duration,
            }

        finally:
            # Clean up temp file
            os.unlink(tmp_path)

    except Exception as e:
        print(f"Transcription error: {e}")
        raise HTTPException(status_code=500, detail=str(e))


if __name__ == "__main__":
    print("=" * 50)
    print("Whisper Server starting...")
    print("=" * 50)
    print()
    print("Endpoints:")
    print("  GET  http://localhost:8000/health")
    print("  GET  http://localhost:8000/v1/models")
    print("  POST http://localhost:8000/v1/audio/transcriptions")
    print()
    print("First transcription request will download the model (~150MB)")
    print()
    print("For GPU support, set: $env:WHISPER_DEVICE='cuda'")
    print("=" * 50)

    uvicorn.run(app, host="0.0.0.0", port=8000)
