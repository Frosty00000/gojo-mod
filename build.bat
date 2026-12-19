@echo off
where java >nul 2>nul || (echo Install JDK 21 first. & pause & exit /b 1)
where gradle >nul 2>nul || (echo Install Gradle 8.14.3 or use GitHub Actions. & pause & exit /b 1)
call gradle build --no-daemon
if errorlevel 1 (pause & exit /b 1)
echo JAR is in build\libs
pause
