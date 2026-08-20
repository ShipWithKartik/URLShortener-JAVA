@REM Maven Wrapper for Windows
@echo off
setlocal

set WRAPPER_JAR="%~dp0.mvn\wrapper\maven-wrapper.jar"

if not exist %WRAPPER_JAR% (
    echo ERROR: Maven wrapper JAR not found at %WRAPPER_JAR%
    exit /b 1
)

java -jar %WRAPPER_JAR% %*
