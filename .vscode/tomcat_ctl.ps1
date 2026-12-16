param(
  [Parameter(Mandatory=$true)]
  [ValidateSet('start','stop','restart','status','logs')]
  [string]$Action
)

$ErrorActionPreference = 'Stop'
$tomcatBase = 'D:\Code\dev\WebBuilder\webbuilder1\apache-tomcat'
$binDir     = Join-Path $tomcatBase 'bin'
$javaExe    = 'D:\Code\dev\WebBuilder\webbuilder1\java-win64\bin\java.exe'
$cp         = "$binDir\bootstrap.jar;$binDir\tomcat-juli.jar"
$logConf    = Join-Path $tomcatBase 'conf\logging.properties'
$tmpDir     = Join-Path $tomcatBase 'temp'

function Get-PortPID {
  $c = Get-NetTCPConnection -LocalPort 8095 -State Listen -ErrorAction SilentlyContinue
  if ($c) { return ($c | Select-Object -First 1).OwningProcess }
  return $null
}

function Start-Tomcat {
  $pid8095 = Get-PortPID
  if ($pid8095) { Write-Host "[Tomcat] already running on 8095 (PID $pid8095)"; return }
  $args = @(
    "-Djava.util.logging.config.file=$logConf",
    '-Djava.util.logging.manager=org.apache.juli.ClassLoaderLogManager',
    '-Dfile.encoding=UTF-8',
    "-Dcatalina.base=$tomcatBase",
    "-Dcatalina.home=$tomcatBase",
    "-Djava.io.tmpdir=$tmpDir",
    '-cp', $cp,
    'org.apache.catalina.startup.Bootstrap', 'start'
  )
  $p = Start-Process -FilePath $javaExe -ArgumentList $args -WorkingDirectory $binDir -PassThru -WindowStyle Hidden
  for ($i=0; $i -lt 40; $i++) {
    Start-Sleep -Milliseconds 500
    $pid8095 = Get-PortPID
    if ($pid8095) { Write-Host "[Tomcat] started (PID $pid8095) -> http://localhost:8095"; return }
  }
  Write-Warning "[Tomcat] started process $($p.Id) but 8095 not listening yet, check logs."
}

function Show-Logs {
  # 实时跟随 catalina 日志；同时把历史最后 80 行先打出来，便于看到之前的报错
  $logDir = Join-Path $tomcatBase 'logs'
  $logFile = Get-ChildItem -Path $logDir -Filter 'catalina.*.log' -File -ErrorAction SilentlyContinue |
             Sort-Object LastWriteTime -Descending | Select-Object -First 1
  if (-not $logFile) { Write-Warning "[Tomcat] no catalina log found in $logDir"; return }
  Write-Host "[Tomcat] tailing $($logFile.FullName)  (Ctrl+C to stop)" -ForegroundColor Cyan
  Get-Content -Path $logFile.FullName -Tail 80
  Get-Content -Path $logFile.FullName -Tail 0 -Wait
}

function Stop-Tomcat {
  $pid8095 = Get-PortPID
  if (-not $pid8095) { Write-Host "[Tomcat] not running on 8095"; return }
  Stop-Process -Id $pid8095 -Force -ErrorAction SilentlyContinue
  Start-Sleep -Seconds 2
  if (Get-PortPID) { Write-Warning "[Tomcat] still listening on 8095" }
  else { Write-Host "[Tomcat] stopped (PID $pid8095)" }
}

switch ($Action) {
  'start'   { Start-Tomcat }
  'stop'    { Stop-Tomcat }
  'restart' { Stop-Tomcat; Start-Tomcat }
  'logs'    { Show-Logs }
  'status'  {
    $pid8095 = Get-PortPID
    if ($pid8095) { Write-Host "[Tomcat] running (PID $pid8095)" }
    else { Write-Host "[Tomcat] NOT running" }
  }
}
