@echo off
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\maven-bootstrap.ps1" %*
exit /b %ERRORLEVEL%
