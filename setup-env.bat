@echo off
echo Timeline Environment Setup
echo ==========================
echo.
echo This script will help you set up environment variables for the Timeline application.
echo.

set /p API_KEY="Enter your OpenRouter/LLM API Key: "
set /p BASE_URL="Enter LLM Base URL (press Enter for https://openrouter.ai/api/v1): "
set /p MODEL="Enter Model Name (press Enter for qwen/qvq-72b-preview): "

if "%BASE_URL%"=="" set BASE_URL=https://openrouter.ai/api/v1
if "%MODEL%"=="" set MODEL=qwen/qvq-72b-preview

echo.
echo Setting environment variables...
setx OPENAI_API_KEY "%API_KEY%"
setx OPENAI_BASE_URL "%BASE_URL%"
setx OPENAI_MODEL "%MODEL%"

echo.
echo Environment variables set successfully!
echo.
echo For current session:
set OPENAI_API_KEY=%API_KEY%
set OPENAI_BASE_URL=%BASE_URL%
set OPENAI_MODEL=%MODEL%

echo.
echo Configuration:
echo   API Key: %API_KEY%
echo   Base URL: %BASE_URL%
echo   Model: %MODEL%
echo.
echo You may need to restart your terminal for the changes to take effect.
pause
