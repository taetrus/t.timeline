# Start Whisper Server (Speaches) with model auto-download
# Usage: .\start-whisper.ps1

$containerName = "speaches"
$modelId = "Systran/faster-whisper-small"
$port = 8000

# Stop existing container if running
$existing = docker ps -aq --filter "name=$containerName"
if ($existing) {
    Write-Host "Stopping existing container..." -ForegroundColor Yellow
    docker stop $containerName 2>$null
    docker rm $containerName 2>$null
}

# Start container
Write-Host "Starting Speaches container..." -ForegroundColor Cyan
docker run -d `
    --name $containerName `
    -p ${port}:8000 `
    -v hf-hub-cache:/home/ubuntu/.cache/huggingface/hub `
    ghcr.io/speaches-ai/speaches:latest-cpu

# Wait for server to be ready
Write-Host "Waiting for server to start..." -ForegroundColor Cyan
$maxRetries = 30
$retries = 0
while ($retries -lt $maxRetries) {
    try {
        $health = Invoke-RestMethod -Uri "http://localhost:$port/health" -Method GET -ErrorAction Stop
        Write-Host "Server is ready!" -ForegroundColor Green
        break
    } catch {
        $retries++
        Start-Sleep -Seconds 1
    }
}

if ($retries -eq $maxRetries) {
    Write-Host "Server failed to start. Check: docker logs $containerName" -ForegroundColor Red
    exit 1
}

# Check if model is already downloaded
Write-Host "Checking for model..." -ForegroundColor Cyan
$models = Invoke-RestMethod -Uri "http://localhost:$port/v1/models" -Method GET
$modelExists = $models.data | Where-Object { $_.id -eq $modelId }

if (-not $modelExists) {
    Write-Host "Downloading model: $modelId (this may take a few minutes)..." -ForegroundColor Yellow
    try {
        Invoke-RestMethod -Uri "http://localhost:$port/v1/models/$modelId" -Method POST -TimeoutSec 600
        Write-Host "Model downloaded successfully!" -ForegroundColor Green
    } catch {
        Write-Host "Failed to download model: $_" -ForegroundColor Red
        exit 1
    }
} else {
    Write-Host "Model already available!" -ForegroundColor Green
}

# Verify
Write-Host "`n=== Whisper Server Ready ===" -ForegroundColor Green
Write-Host "Health: http://localhost:$port/health"
Write-Host "Models: http://localhost:$port/v1/models"
Write-Host "Transcribe: POST http://localhost:$port/v1/audio/transcriptions"
Write-Host "`nTo stop: docker stop $containerName"
