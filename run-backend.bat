@echo off
echo Starting Timeline Backend...
echo.
echo Make sure you have set the following environment variables:
echo   OPENAI_API_KEY
echo   OPENAI_BASE_URL (optional, defaults to https://openrouter.ai/api/v1)
echo   OPENAI_MODEL (optional, defaults to qwen/qvq-72b-preview)
echo.

REM Check if OPENAI_API_KEY is set
if "%OPENAI_API_KEY%"=="" (
    echo WARNING: OPENAI_API_KEY is not set!
    echo Please set it using: set OPENAI_API_KEY=your-api-key
    echo.
    pause
)

mvn spring-boot:run
