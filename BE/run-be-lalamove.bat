@echo off
chcp 65001 >nul
cd /d "%~dp0"

set "JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot"

if "%LALAMOVE_API_KEY%"=="" goto :missing_env
if "%LALAMOVE_API_SECRET%"=="" goto :missing_env

echo ==================================================
echo   D2C F^&B Backend - Che do LALAMOVE SANDBOX
echo ==================================================
echo   Swagger UI : http://localhost:8000/swagger-ui.html
echo   H2 Console : http://localhost:8000/h2-console
echo   Tat server : Dong cua so nay (hoac nhan Ctrl+C)
echo ==================================================
echo.

call gradlew.bat bootRun --args="--spring.profiles.active=lalamove"
echo.
pause
exit /b 0

:missing_env
echo [CANH BAO] Chua thiet lap bien moi truong LALAMOVE_API_KEY hoac LALAMOVE_API_SECRET!
echo.
echo Hay mo PowerShell / CMD va chay 2 lenh sau (thay bang key cua ban):
echo   setx LALAMOVE_API_KEY "pk_test_cua_ban"
echo   setx LALAMOVE_API_SECRET "sk_test_cua_ban"
echo.
echo Sau khi chay setx, hay dong cua so nay va nhap dup lai run-be-lalamove.bat.
echo.
pause
exit /b 1

