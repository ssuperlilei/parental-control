@rem Gradle startup script for Windows
@rem Calls the locally cached Gradle distribution

@echo off
setlocal

set GRADLE_HOME=C:\Users\Administrator\.gradle\wrapper\dists\gradle-8.10.2-all\ezxzryhqdbf6stsda8vkgso9x\gradle-8.10.2
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.16.8-hotspot

"%GRADLE_HOME%\bin\gradle.bat" %*
