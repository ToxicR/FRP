# 部署 frps 到 jywz 同机服务器，独立目录 /opt/frp，不影响 jywz (80/3000/PM2)
# Usage: powershell -ExecutionPolicy Bypass -File deploy-frps.ps1
Set-PSDebug -Off -ErrorAction SilentlyContinue
chcp 65001 | Out-Null

$SERVER_IP = "111.228.42.224"
$SERVER_USER = "root"
$REMOTE_PATH = "/opt/frp"
$FRP_VERSION = "0.69.1"
$LOCAL_PATH = $PSScriptRoot
$TARBALL = "$env:TEMP\frp_${FRP_VERSION}_linux_amd64.tar.gz"
$TAR_URL = "https://github.com/fatedier/frp/releases/download/v${FRP_VERSION}/frp_${FRP_VERSION}_linux_amd64.tar.gz"
$SSH_FIRST = @("-o", "StrictHostKeyChecking=accept-new")

function Run-Remote {
    param([string]$Command)
    $Command = ($Command -replace "`r", "" -replace "`n", " ").Trim()
    $tmp = [System.IO.Path]::GetTempFileName()
    [System.IO.File]::WriteAllBytes($tmp, [System.Text.Encoding]::ASCII.GetBytes($Command))
    $sshArgs = $SSH_FIRST + @("${SERVER_USER}@${SERVER_IP}", "bash -s")
    $p = Start-Process -FilePath "ssh" -ArgumentList $sshArgs -RedirectStandardInput $tmp -NoNewWindow -Wait -PassThru
    Remove-Item $tmp -Force -ErrorAction SilentlyContinue
    if ($null -ne $p.ExitCode -and $p.ExitCode -ne 0) { $global:LASTEXITCODE = $p.ExitCode } else { $global:LASTEXITCODE = 0 }
}

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Deploy frps -> $SERVER_IP" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan

Write-Host "[1/5] Download frp $FRP_VERSION locally..." -ForegroundColor Yellow
if (-not (Test-Path $TARBALL) -or (Get-Item $TARBALL).Length -lt 14000000) {
    Invoke-WebRequest -Uri $TAR_URL -OutFile $TARBALL -UseBasicParsing
}
if (-not (Test-Path $TARBALL)) { Write-Host "Download failed" -ForegroundColor Red; exit 1 }
Write-Host "  Done" -ForegroundColor Green

Write-Host "[2/5] Upload config + binary..." -ForegroundColor Yellow
scp @SSH_FIRST "$LOCAL_PATH\frps.toml" "${SERVER_USER}@${SERVER_IP}:/tmp/frps.toml"
if ($LASTEXITCODE -ne 0) { Write-Host "scp frps.toml failed" -ForegroundColor Red; exit 1 }
scp @SSH_FIRST "$LOCAL_PATH\frps.service" "${SERVER_USER}@${SERVER_IP}:/tmp/frps.service"
if ($LASTEXITCODE -ne 0) { Write-Host "scp frps.service failed" -ForegroundColor Red; exit 1 }
scp @SSH_FIRST $TARBALL "${SERVER_USER}@${SERVER_IP}:/tmp/frp.tar.gz"
if ($LASTEXITCODE -ne 0) { Write-Host "scp tarball failed" -ForegroundColor Red; exit 1 }
Write-Host "  Done" -ForegroundColor Green

Write-Host "[3/5] Install to $REMOTE_PATH ..." -ForegroundColor Yellow
$install = "set -e; mkdir -p $REMOTE_PATH; cd /tmp; tar -xzf frp.tar.gz; " +
  "cp -f frp_${FRP_VERSION}_linux_amd64/frps $REMOTE_PATH/frps; chmod +x $REMOTE_PATH/frps; " +
  "cp -f /tmp/frps.toml $REMOTE_PATH/frps.toml; cp -f /tmp/frps.service /etc/systemd/system/frps.service; " +
  "systemctl daemon-reload"
Run-Remote -Command $install
if ($LASTEXITCODE -ne 0) { Write-Host "Install failed" -ForegroundColor Red; exit 1 }
Write-Host "  Done" -ForegroundColor Green

Write-Host "[4/5] Start frps service..." -ForegroundColor Yellow
Run-Remote -Command "systemctl enable frps; systemctl restart frps; sleep 1; systemctl is-active frps"
if ($LASTEXITCODE -ne 0) { Write-Host "frps start failed. Check: journalctl -u frps -n 30" -ForegroundColor Red; exit 1 }
Write-Host "  Done" -ForegroundColor Green

Write-Host "[5/5] Verify ports + jywz..." -ForegroundColor Yellow
Run-Remote -Command "ss -tlnp | grep -E ':7000|:7500' || true; curl -s -o /dev/null -w 'jywz:%{http_code}' http://127.0.0.1:3000/"
Write-Host "  Done" -ForegroundColor Green

Write-Host ""
Write-Host "========================================" -ForegroundColor Green
Write-Host "  frps deploy OK" -ForegroundColor Green
Write-Host "  bind:   $SERVER_IP:7000" -ForegroundColor Green
Write-Host "  dash:   http://${SERVER_IP}:7500" -ForegroundColor Green
Write-Host "  adb:    adb connect ${SERVER_IP}:18001" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Green
