# ============================================================
# WebBuilder Tomcat - 安装为 Windows 服务（一次性）
# 用法：右键本文件 -> 以管理员身份运行
# 服务名：WebBuilderTomcat
# 安装后可在 services.msc 里启动/停止/重启，开机自动启动
# ============================================================

$ErrorActionPreference = 'Stop'

# ---- 管理员权限检查 ----
$principal = New-Object Security.Principal.WindowsPrincipal([Security.Principal.WindowsIdentity]::GetCurrent())
if (-not $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    Write-Host '请以管理员身份运行本脚本（右键 -> 以管理员身份运行）。' -ForegroundColor Red
    Read-Host '按回车退出'
    exit 1
}

$serviceName = 'WebBuilderTomcat'
$base        = 'D:\Code\WebBuilder\webbuilder-win64\apache-tomcat'
$bin         = Join-Path $base 'bin'
$javaExe     = 'D:\Code\WebBuilder\webbuilder-win64\java-win64\bin\java.exe'
$svcExe      = Join-Path $bin 'webbuilder-tomcat-svc.exe'
$monExe      = Join-Path $bin 'webbuilder-tomcat-mon.exe'

# ---- 前置检查 ----
foreach ($f in @($svcExe, $monExe, $javaExe, (Join-Path $base 'conf\logging.properties'))) {
    if (-not (Test-Path $f)) { throw "缺少文件：$f" }
}
if (-not (Test-Path (Join-Path $bin 'bootstrap.jar'))) { throw '缺少 bin\bootstrap.jar' }

# ---- 若服务已存在，先停止并删除，便于重复运行 ----
$existing = Get-Service -Name $serviceName -ErrorAction SilentlyContinue
if ($existing) {
    Write-Host "检测到已存在的服务 $serviceName，先停止并移除..." -ForegroundColor Yellow
    if ($existing.Status -eq 'Running') { Stop-Service -Name $serviceName -Force }
    & $svcExe //DS//$serviceName | Out-Null
    Start-Sleep -Seconds 2
}

# ---- 停止可能占用 8095 的旧 java 进程（计划任务/手动启动的实例）----
$old = Get-NetTCPConnection -LocalPort 8095 -State Listen -ErrorAction SilentlyContinue
if ($old) {
    $oldPid = ($old | Select-Object -First 1).OwningProcess
    $proc = Get-CimInstance Win32_Process -Filter "ProcessId=$oldPid" -ErrorAction SilentlyContinue
    if ($proc -and $proc.Name -eq 'java.exe') {
        Write-Host "停止占用 8095 的旧 java 进程 PID=$oldPid ..." -ForegroundColor Yellow
        Stop-Process -Id $oldPid -Force -ErrorAction SilentlyContinue
        Start-Sleep -Seconds 2
    }
}
# 禁用旧的开机计划任务，避免与服务抢端口
Disable-ScheduledTask -TaskName 'WB_Tomcat_Boot' -ErrorAction SilentlyContinue | Out-Null

# ---- JVM 参数 ----
$jvmOpts = @(
    "-Djava.util.logging.config.file=$base\conf\logging.properties"
    '-Djava.util.logging.manager=org.apache.juli.ClassLoaderLogManager'
    '-Dfile.encoding=UTF-8'
    "-Dcatalina.base=$base"
    "-Dcatalina.home=$base"
    "-Djava.io.tmpdir=$base\temp"
) -join ' '

$classpath = "$bin\bootstrap.jar;$bin\tomcat-juli.jar"

Write-Host '正在安装服务...' -ForegroundColor Cyan

# ---- 安装服务：jvm 模式，由 procrun 直接加载 Bootstrap 类 ----
& $svcExe //IS//$serviceName `
    --DisplayName="WebBuilder Tomcat (8095)" `
    --Description="WebBuilder 低代码平台内置 Tomcat 10.1，端口 8095" `
    --Install="$svcExe" `
    --Startup=auto `
    --Jvm="$javaExe" `
    --Classpath="$classpath" `
    --StartMode=jvm `
    --StartClass=org.apache.catalina.startup.Bootstrap `
    --StartMethod=start `
    --StartParams=start `
    --StopMode=jvm `
    --StopClass=org.apache.catalina.startup.Bootstrap `
    --StopMethod=stop `
    --StopParams=stop `
    ++JvmOptions="$jvmOpts" `
    --LogPath="$base\logs" `
    --StdOutput=auto `
    --StdError=auto `
    --PidFile="$bin\webbuilder-tomcat.pid"

if ($LASTEXITCODE -ne 0) { throw "服务安装失败，procrun 退出码 $LASTEXITCODE" }

# ---- 配置故障自动恢复：失败后自动重启 ----
& $svcExe //ES//$serviceName --FailureActionsOnNonCrashFailures=-- 2>$null | Out-Null
sc.exe failure $serviceName reset= 86400 actions= restart/5000/restart/5000/restart/5000 | Out-Null
sc.exe config $serviceName start= auto | Out-Null

Write-Host '正在启动服务...' -ForegroundColor Cyan
Start-Service -Name $serviceName
Start-Sleep -Seconds 12

# ---- 验证 ----
$svc = Get-Service -Name $serviceName
$proc = Get-CimInstance Win32_Process -Filter "name='java.exe'" | Where-Object { $_.CommandLine -like '*webbuilder-tomcat*' -or $_.CommandLine -like '*catalina.base*webbuilder-win64*' }
try {
    $resp = Invoke-WebRequest -Uri 'http://localhost:8095/' -UseBasicParsing -TimeoutSec 10
    $http = $resp.StatusCode
} catch { $http = 'FAIL' }

Write-Host ''
Write-Host '========== 安装结果 ==========' -ForegroundColor Green
Write-Host "服务名称   : $serviceName"
Write-Host "显示名称   : WebBuilder Tomcat (8095)"
Write-Host "服务状态   : $($svc.Status)"
Write-Host "启动类型   : 自动（开机自启）"
Write-Host "HTTP 检查  : $http"
if ($proc) { $procInfo = 'PID ' + ($proc | Select-Object -First 1).ProcessId } else { $procInfo = '未找到' }
Write-Host "Java 进程  : $procInfo"
Write-Host ''
Write-Host '以后在 services.msc 里可像普通服务一样启动/停止/重启它。' -ForegroundColor Green
Write-Host '（旧的 WB_Tomcat_Boot 计划任务已禁用，避免抢端口）' -ForegroundColor Yellow
Write-Host ''
Read-Host '按回车关闭窗口'
