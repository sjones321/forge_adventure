@echo off
setlocal
cd /d "%~dp0"

set "JAR="
for %%F in (forge-gui-desktop\target\forge-gui-desktop-*-jar-with-dependencies.jar) do set "JAR=%%F"
if not defined JAR (
  echo Building forge-gui-desktop fat jar...
  call mvn -pl forge-gui-desktop -am package -DskipTests -q
  for %%F in (forge-gui-desktop\target\forge-gui-desktop-*-jar-with-dependencies.jar) do set "JAR=%%F"
)
if not defined JAR (
  echo Could not find forge-gui-desktop fat jar.
  exit /b 1
)

if not defined FORGE_USE_DELTA_SYNC set "FORGE_USE_DELTA_SYNC=false"
if not defined FORGE_BIND set "FORGE_BIND=0.0.0.0"
if not defined FORGE_PORT set "FORGE_PORT=36743"
if not defined FORGE_FORMAT set "FORGE_FORMAT=Commander"
if not defined FORGE_SEATS set "FORGE_SEATS=human,human"

java -Xmx2048m -Djava.awt.headless=true -Dforge.useDeltaSync=%FORGE_USE_DELTA_SYNC% -Dfile.encoding=UTF-8 -jar "%JAR%" server --bind %FORGE_BIND% --port %FORGE_PORT% --format %FORGE_FORMAT% --seats %FORGE_SEATS% --auto-start %*
exit /b %ERRORLEVEL%
