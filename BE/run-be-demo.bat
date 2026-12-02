@echo off
cd /d "%~dp0"

if not exist ".venv\Scripts\python.exe" python -m venv .venv
if not exist ".venv\Scripts\uvicorn.exe" call .venv\Scripts\pip.exe install -r requirements.txt

echo ==================================================
echo   D2C Coffee Shop - BE_demo (Python + SQLite)
echo ==================================================
echo   1. Chay thuong - khong dung ngrok
echo   2. Chay voi ngrok - tu mo ngrok va hien link Webhook
echo ==================================================
set /p mode="Chon che do [1 hoac 2, Enter = 1]: "

if "%mode%"=="2" goto :webhook

set "USE_REAL_WEBHOOK=false"
echo.
echo [Che do 1] Khoi dong BE_demo - Gia lap tai xe local
echo   Swagger UI : http://localhost:8000/docs
echo   Health     : http://localhost:8000/health
echo   Tat server : Nhan Ctrl+C hoac dong cua so nay
echo.
goto :run

:webhook
set "SHIPPING_MODE=lalamove"
set "USE_REAL_WEBHOOK=true"
echo.
echo [Che do 2] Khoi dong BE_demo - LALAMOVE + WEBHOOK
".venv\Scripts\python.exe" -m app.ngrok_helper
echo   Swagger UI  : http://localhost:8000/docs
echo   Tat server  : Nhan Ctrl+C hoac dong cua so nay
echo.

:run
".venv\Scripts\python.exe" -m uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
echo.
pause
