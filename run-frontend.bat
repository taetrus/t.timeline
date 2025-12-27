@echo off
echo Starting Timeline Frontend...
echo.

cd frontend

REM Check if node_modules exists
if not exist "node_modules\" (
    echo Installing dependencies...
    npm install
    echo.
)

echo Starting development server on http://localhost:3000
npm run dev
