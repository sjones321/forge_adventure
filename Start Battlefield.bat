@echo off
cd /d A:\forge_adventure
set "LOG=A:\forge_adventure\battlefield-prototype.log"
set "JAVA=C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspot\bin\javaw.exe"
if not exist "%JAVA%" (
  >>"%LOG%" echo [%date% %time%] javaw failed to start: not found at %JAVA%
  exit /b 1
)
powershell -NoProfile -WindowStyle Hidden -Command "try { $null = Start-Process -FilePath $env:JAVA -WorkingDirectory 'A:\forge_adventure' -PassThru -RedirectStandardError $env:LOG -ArgumentList '-Xmx1024m','-Dforge.test.userDir=A:\forge_adventure\forge-gui-mobile-dev\target\battlefield-user','--add-opens','java.base/java.lang=ALL-UNNAMED','--add-opens','java.base/java.util=ALL-UNNAMED','--add-opens','java.desktop/java.awt=ALL-UNNAMED','-Dfile.encoding=UTF-8','-cp','forge-gui-mobile-dev\target\battlefield-prototype-jar-with-dependencies.jar','forge.app.BattlefieldPrototype'; if (-not $?) { throw 'javaw did not start' } } catch { Add-Content -LiteralPath $env:LOG -Value ('[' + (Get-Date) + '] javaw failed to start: ' + $_.Exception.Message); exit 1 }"
exit /b %ERRORLEVEL%
