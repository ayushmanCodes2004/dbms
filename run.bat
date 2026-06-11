@echo off
echo ======================================
echo   Alpha-01 DB Cluster - Build & Run   
echo ======================================

where java >nul 2>&1
if %errorlevel% neq 0 (
    echo ERROR: Java not found. Please install Java 17+
    pause
    exit /b 1
)

where mvn >nul 2>&1
if %errorlevel% neq 0 (
    echo ERROR: Maven not found.
    echo Download from: https://maven.apache.org/download.cgi
    pause
    exit /b 1
)

echo Building project...
call mvn clean package -q

if %errorlevel% neq 0 (
    echo ERROR: Build failed!
    pause
    exit /b 1
)

echo.
echo Build successful!
echo.
echo Starting cluster server...
echo Dashboard: http://localhost:8080
echo.
echo Press Ctrl+C to stop
echo --------------------------------------
java -jar target\db-cluster-1.0-SNAPSHOT.jar
pause
