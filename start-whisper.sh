#!/bin/bash
# Start Whisper Server (Speaches) with model auto-download
# Usage: ./start-whisper.sh

CONTAINER_NAME="speaches"
MODEL_ID="Systran/faster-whisper-small"
PORT=8000

# Stop existing container if running
EXISTING=$(docker ps -aq --filter "name=$CONTAINER_NAME")
if [ -n "$EXISTING" ]; then
    echo "Stopping existing container..."
    docker stop "$CONTAINER_NAME" 2>/dev/null
    docker rm "$CONTAINER_NAME" 2>/dev/null
fi

# Start container
echo "Starting Speaches container..."
docker run -d \
    --name "$CONTAINER_NAME" \
    -p "${PORT}:8000" \
    -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub \
    ghcr.io/speaches-ai/speaches:latest-cpu

# Wait for server to be ready
echo "Waiting for server to start..."
MAX_RETRIES=30
RETRIES=0
while [ $RETRIES -lt $MAX_RETRIES ]; do
    if curl -s "http://localhost:$PORT/health" > /dev/null 2>&1; then
        echo "Server is ready!"
        break
    fi
    RETRIES=$((RETRIES + 1))
    sleep 1
done

if [ $RETRIES -eq $MAX_RETRIES ]; then
    echo "Server failed to start. Check: docker logs $CONTAINER_NAME"
    exit 1
fi

# Check if model is already downloaded
echo "Checking for model..."
MODEL_EXISTS=$(curl -s "http://localhost:$PORT/v1/models" | grep -o "\"$MODEL_ID\"")

if [ -z "$MODEL_EXISTS" ]; then
    echo "Downloading model: $MODEL_ID (this may take a few minutes)..."
    if curl -s -X POST "http://localhost:$PORT/v1/models/$MODEL_ID" --max-time 600 > /dev/null; then
        echo "Model downloaded successfully!"
    else
        echo "Failed to download model"
        exit 1
    fi
else
    echo "Model already available!"
fi

# Verify
echo ""
echo "=== Whisper Server Ready ==="
echo "Health: http://localhost:$PORT/health"
echo "Models: http://localhost:$PORT/v1/models"
echo "Transcribe: POST http://localhost:$PORT/v1/audio/transcriptions"
echo ""
echo "To stop: docker stop $CONTAINER_NAME"
