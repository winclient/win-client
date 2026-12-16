@echo off
rem Buduje WIN Client dla Minecrafta 1.21.4 i 1.21.11. Wymaga Javy 21 i internetu.
cd /d "%~dp0"
if not exist dist mkdir dist
for %%V in (v1_21_4 v1_21_11) do (
  echo === Budowanie %%V ===
  pushd %%V
  call gradlew.bat build --no-daemon
  if errorlevel 1 ( echo BLAD budowania %%V & popd & pause & exit /b 1 )
  popd
  copy /y %%V\build\libs\win-client-*.jar dist\ >nul
)
del /q dist\*-sources.jar 2>nul
echo.
echo Gotowe! Pliki jar sa w folderze dist\
dir /b dist
pause
