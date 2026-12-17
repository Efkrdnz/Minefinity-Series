@echo off
rem Builds every mod in this folder and collects the jars in "CurseForge Jars".
rem A mod is any subfolder with its own gradlew.bat, so new mods are picked up automatically.
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0"

set "OUT=%~dp0CurseForge Jars"
set "FAILED="
if not exist "%OUT%" mkdir "%OUT%"

rem Remove jars from earlier runs, so a failed build never leaves an old jar behind.
del /q "%OUT%\minefinity*.jar" 2>nul
if exist "%OUT%\minefinity*.jar" (
    echo Could not clear "%OUT%". Close any program using the jars and try again.
    set "FAILED=1"
    goto end
)

for /d %%M in (*) do if exist "%%M\gradlew.bat" call :build "%%M"

echo.
echo ============================================================
if defined FAILED (
    echo FAILED:%FAILED%
) else (
    echo All mods built.
)
echo Jars in "%OUT%":
dir /b "%OUT%\*.jar" 2>nul

:end
echo.
pause
if defined FAILED exit /b 1
exit /b 0

:build
echo.
echo === %~1 ===
pushd "%~1"
rem Old versions would otherwise stay in build\libs and be copied too.
del /q "build\libs\*.jar" 2>nul
call ".\gradlew.bat" build --console=plain
if errorlevel 1 goto build_failed
copy /y "build\libs\*.jar" "%OUT%\" >nul
if errorlevel 1 goto build_failed
popd
exit /b 0

:build_failed
popd
set "FAILED=%FAILED% [%~1]"
exit /b 0
