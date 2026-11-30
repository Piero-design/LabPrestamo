@echo off
chcp 65001 >nul
title LabPrestamo Plus
where java >nul 2>nul
if errorlevel 1 (
  echo ERROR: No se encontro Java. Instala JDK 17 o superior y configura JAVA_HOME/PATH.
  pause
  exit /b 1
)
where mvn >nul 2>nul
if errorlevel 1 (
  echo ERROR: No se encontro Maven. Instala Apache Maven 3.6.3 o superior y configura PATH.
  pause
  exit /b 1
)
echo Iniciando LabPrestamo Plus...
mvn spring-boot:run
pause
