# 局域网演示启动脚本
# 建议：右键「以管理员身份运行」PowerShell，再执行本脚本（方便放行防火墙）

$ErrorActionPreference = "Continue"
$backend = Resolve-Path (Join-Path $PSScriptRoot "..")
$root = Resolve-Path (Join-Path $backend "..")
$frontend = Join-Path $root "admin-web"

Write-Host "=== paper-gen LAN start ==="
try {
  netsh advfirewall firewall delete rule name="paper-gen-8080" | Out-Null
  netsh advfirewall firewall delete rule name="paper-gen-5173" | Out-Null
  netsh advfirewall firewall add rule name="paper-gen-8080" dir=in action=allow protocol=TCP localport=8080 | Out-Null
  netsh advfirewall firewall add rule name="paper-gen-5173" dir=in action=allow protocol=TCP localport=5173 | Out-Null
  Write-Host "[OK] firewall 8080/5173"
} catch {
  Write-Host "[WARN] firewall needs admin. If classmates fail, allow ports manually."
}

$ipObj = Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway -ne $null -and $_.NetAdapter.Status -eq 'Up' } | Select-Object -First 1
$ip = $ipObj.IPv4Address.IPAddress
if (-not $ip) { $ip = "10.67.214.29" }

Write-Host ""
Write-Host "你自己:     http://localhost:5173/#/login"
Write-Host "旁边同学:   http://${ip}:5173/#/login"
Write-Host "账号:       admin / admin123"
Write-Host ""

function Stop-Port($port) {
  Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
    ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
}
Stop-Port 8080
Stop-Port 5173
Start-Sleep -Seconds 1

Start-Process powershell -ArgumentList "-NoExit","-Command","cd `"$backend`"; mvn spring-boot:run"
Start-Sleep -Seconds 3
Start-Process powershell -ArgumentList "-NoExit","-Command","cd `"$frontend`"; npm run dev"
