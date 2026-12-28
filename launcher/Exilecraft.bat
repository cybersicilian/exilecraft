@echo off
cd /d "%~dp0"
for %%R in ("%APPDATA%\.minecraft\runtime" "%ProgramFiles(x86)%\Minecraft Launcher\runtime" "%ProgramFiles%\Minecraft Launcher\runtime") do (
  if exist "%%~R\java-runtime-delta\windows-x64\java-runtime-delta\bin\javaw.exe" (
    start "" "%%~R\java-runtime-delta\windows-x64\java-runtime-delta\bin\javaw.exe" -jar Exilecraft.jar %*
    exit /b
  )
)
java -jar Exilecraft.jar %*
if errorlevel 1 pause
