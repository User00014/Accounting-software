@echo off
setlocal

set "RUN_MODE=menu"
set "APP_JAR=%~dp0backend\target\accounting-backend-0.0.1-SNAPSHOT.jar"

if /I "%~1"=="backend" goto backend
if /I "%~1"=="start" goto arg_start
if /I "%~1"=="stop" goto arg_stop
if /I "%~1"=="prepare" goto arg_prepare
goto menu

:arg_start
set "RUN_MODE=command"
goto start

:arg_stop
set "RUN_MODE=command"
goto stop

:arg_prepare
set "RUN_MODE=command"
goto prepare

:menu
cd /d "%~dp0"
cls
echo ==============================
echo        BOOKKEEPING APP
echo ==============================
echo.
echo [1] Start app
echo [2] Stop app
echo [3] Check and prepare
echo [Q] Quit
echo.
choice /C 123Q /N /M "Select an option: "
if errorlevel 4 exit /b
if errorlevel 3 goto prepare
if errorlevel 2 goto stop
if errorlevel 1 goto start
exit /b

:start
cd /d "%~dp0"
if not exist "%~dp0.runtime" mkdir "%~dp0.runtime"

call :check_java
if errorlevel 1 goto finish_error

if not exist "%APP_JAR%" (
  echo.
  echo Runtime jar was not found:
  echo %APP_JAR%
  echo.
  echo Trying to prepare the runtime jar now...
  call :prepare_core
  if errorlevel 1 goto finish_error
)

powershell -NoProfile -Command ^
  "$root = [System.IO.Path]::GetFullPath('%~dp0');" ^
  "$runtime = Join-Path $root '.runtime';" ^
  "$backendPidFile = Join-Path $runtime 'backend.pid';" ^
  "$alreadyRunning = $false;" ^
  "$ready = $false;" ^
  "try { Invoke-RestMethod -Uri 'http://localhost:8080/api/health' -Method Get -TimeoutSec 2 | Out-Null; $ready = $true; $alreadyRunning = $true; Write-Host 'App is already running on port 8080.' } catch {}" ^
  "if (Test-Path $backendPidFile) {" ^
  "  $procId = Get-Content $backendPidFile | Select-Object -First 1;" ^
  "  $proc = if ($procId) { Get-Process -Id ([int]$procId) -ErrorAction SilentlyContinue } else { $null };" ^
  "  $cmd = if ($procId) { (Get-CimInstance Win32_Process -Filter ('ProcessId=' + $procId) -ErrorAction SilentlyContinue).CommandLine } else { $null };" ^
  "  if ($proc -and $cmd -and $cmd.Contains($root.TrimEnd('\'))) { $alreadyRunning = $true; Write-Host ('Backend window already exists. PID ' + $procId) } else { Remove-Item $backendPidFile -Force -ErrorAction SilentlyContinue; Write-Host 'Removed stale PID file.' }" ^
  "}" ^
  "if (-not $alreadyRunning) {" ^
  "  $script = Join-Path $root 'start-app.bat';" ^
  "  $backend = Start-Process -FilePath 'cmd.exe' -ArgumentList '/k', ('""' + $script + '"" backend') -PassThru;" ^
  "  Set-Content -Path $backendPidFile -Value $backend.Id;" ^
  "  Write-Host ('Backend window opened. PID ' + $backend.Id);" ^
  "}" ^
  "Write-Host 'Waiting for the app to become ready...';" ^
  "for ($i = 1; $i -le 90; $i++) {" ^
  "  if ($ready) { break }" ^
  "  try { Invoke-RestMethod -Uri 'http://localhost:8080/api/health' -Method Get -TimeoutSec 2 | Out-Null; $ready = $true; break }" ^
  "  catch { if (($i %% 5) -eq 0) { Write-Host ('Still waiting... ' + $i + 's') }; Start-Sleep -Seconds 1 }" ^
  "}" ^
  "if (-not $ready) { Write-Host 'The app did not become ready in time. Browser was not opened.'; exit 2 }" ^
  "Start-Process 'http://localhost:8080/';" ^
  "Write-Host 'App URL: http://localhost:8080/';" ^
  "Write-Host 'The app is ready. Browser opened.'"

if errorlevel 1 (
  echo.
  echo Start failed. Try option 2 first, then option 1 again.
  goto finish_error
)

echo.
echo Start command finished.
goto finish_ok

:stop
cd /d "%~dp0"
if not exist "%~dp0.runtime" mkdir "%~dp0.runtime"

powershell -NoProfile -Command ^
  "$root = [System.IO.Path]::GetFullPath('%~dp0');" ^
  "$runtime = Join-Path $root '.runtime';" ^
  "$stopped = $false;" ^
  "function Stop-Tree([int]$processId) {" ^
  "  try { Get-CimInstance Win32_Process -Filter ('ParentProcessId=' + $processId) -ErrorAction Stop | ForEach-Object { Stop-Tree ([int]$_.ProcessId) } } catch {};" ^
  "  try { Stop-Process -Id $processId -Force -ErrorAction Stop; Write-Host ('Stopped PID ' + $processId); $script:stopped = $true } catch { cmd /c taskkill /PID $processId /T /F 2>$null | Out-Null; if ($LASTEXITCODE -eq 0) { Write-Host ('Stopped PID ' + $processId); $script:stopped = $true } else { Write-Host ('PID ' + $processId + ' is not running') } }" ^
  "}" ^
  "$path = Join-Path $runtime 'backend.pid';" ^
  "if (Test-Path $path) {" ^
  "  $procId = Get-Content $path | Select-Object -First 1;" ^
  "  $cmd = if ($procId) { (Get-CimInstance Win32_Process -Filter ('ProcessId=' + $procId) -ErrorAction SilentlyContinue).CommandLine } else { $null };" ^
  "  if ($procId -and $cmd -and $cmd.Contains($root.TrimEnd('\'))) { Stop-Tree ([int]$procId) } else { Write-Host 'Stale PID file ignored.' }" ^
  "  Remove-Item $path -Force -ErrorAction SilentlyContinue;" ^
  "}" ^
  "$listeners = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue;" ^
  "foreach ($listener in $listeners) {" ^
  "  $pid = [int]$listener.OwningProcess;" ^
  "  $proc = Get-Process -Id $pid -ErrorAction SilentlyContinue;" ^
  "  $cmd = (Get-CimInstance Win32_Process -Filter ('ProcessId=' + $pid) -ErrorAction SilentlyContinue).CommandLine;" ^
  "  if (($cmd -and $cmd.Contains($root.TrimEnd('\'))) -or ($proc -and $proc.ProcessName -eq 'java')) { Stop-Tree $pid }" ^
  "}" ^
  "if (-not $stopped) { Write-Host 'No running app processes were found from PID files.' }"

echo.
echo Stop command finished.
goto finish_ok

:prepare
cd /d "%~dp0"
call :prepare_core
if errorlevel 1 goto finish_error
goto finish_ok

:prepare_core
if not exist "%~dp0.runtime" mkdir "%~dp0.runtime"

echo.
echo Checking runtime environment...
call :check_java
if errorlevel 1 exit /b 1

if exist "%APP_JAR%" (
  echo Runtime jar exists:
  echo %APP_JAR%
  echo.
  echo This app does not need npm packages to run. Keep the whole folder structure when zipping it.
  exit /b 0
)

echo.
echo Runtime jar was not found. Trying to rebuild it with Maven.
echo This requires Maven. Maven may download Java dependencies into .runtime\m2-repository.
echo No system environment variables or system config files are changed by this script.
echo.

where mvn >nul 2>&1
if errorlevel 1 (
  echo Maven was not found. Cannot rebuild the jar automatically.
  echo Please build the jar on the original computer, or install Maven manually.
  exit /b 1
)

cd /d "%~dp0backend"
call mvn -s maven-settings.xml -DskipTests package
if errorlevel 1 (
  echo.
  echo Maven build failed. Please check the output above.
  exit /b 1
)

if not exist "%APP_JAR%" (
  echo.
  echo Maven finished, but the jar is still missing.
  exit /b 1
)

echo.
echo Runtime jar is ready:
echo %APP_JAR%
exit /b 0

:check_java
where java >nul 2>&1
if errorlevel 1 (
  echo.
  echo Java was not found. The app cannot start.
  echo Please install Java 21 or newer, then run this file again.
  exit /b 1
)

echo.
echo Java was found. Version output:
java -version 2>&1
echo.
echo If the version is lower than 21, please install Java 21 or newer.
exit /b 0

:finish_ok
echo.
if /I "%RUN_MODE%"=="menu" pause
if /I "%RUN_MODE%"=="menu" goto menu
exit /b 0

:finish_error
echo.
if /I "%RUN_MODE%"=="menu" pause
if /I "%RUN_MODE%"=="menu" goto menu
exit /b 1

:backend
cd /d "%~dp0backend"
echo [Backend] Starting Bookkeeping App...
echo [Backend] App URL: http://localhost:8080/
echo [Backend] Keep this window open while using the app.
echo.

if not exist "%APP_JAR%" (
  echo [Backend] Runtime jar was not found:
  echo %APP_JAR%
  echo.
  pause
  exit /b 1
)

java -jar "%APP_JAR%"
echo.
echo [Backend] Backend process has stopped.
pause
exit /b
