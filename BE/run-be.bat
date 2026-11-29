@echo off
chcp 65001 >nul
cd /d "%~dp0"

set "JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot"

echo ==================================================
echo   D2C F^&B Backend - Che do MOCK (mac dinh)
echo ==================================================
echo   Swagger UI : http://localhost:8000/swagger-ui.html
echo   H2 Console : http://localhost:8000/h2-console
echo   Tat server : Dong cua so nay (hoac nhan Ctrl+C)
echo ==================================================
echo.

call gradlew.bat bootRun
echo.
pause

