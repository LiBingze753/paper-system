# 请「以管理员身份」运行本脚本，把 MySQL root 密码重置为 paper123 并启动服务
# 用法：右键 PowerShell → 以管理员身份运行 → 执行：
#   Set-ExecutionPolicy -Scope Process Bypass -Force
#   & "....\backend\scripts\reset-mysql-root.ps1"

$ErrorActionPreference = "Stop"
$mysqld = "C:\Program Files\MySQL\MySQL Server 9.2\bin\mysqld.exe"
$defaults = "C:\ProgramData\MySQL\MySQL Server 9.2\my.ini"
$initFile = "C:\mysql-init-reset.txt"
$newPass = "paper123"

@"
ALTER USER 'root'@'localhost' IDENTIFIED BY '$newPass';
FLUSH PRIVILEGES;
"@ | Set-Content -Path $initFile -Encoding ASCII

Write-Host "Stopping MySQL92..."
Stop-Service MySQL92 -Force
Start-Sleep -Seconds 2

Write-Host "Applying password reset (about 15s)..."
$p = Start-Process -FilePath $mysqld -ArgumentList @(
  "--defaults-file=$defaults",
  "--init-file=$initFile",
  "--console"
) -PassThru -WindowStyle Minimized

Start-Sleep -Seconds 15
if (-not $p.HasExited) {
  Stop-Process -Id $p.Id -Force
}
Start-Sleep -Seconds 2

Write-Host "Starting MySQL92 service..."
Start-Service MySQL92
Start-Sleep -Seconds 3
Remove-Item $initFile -Force -ErrorAction SilentlyContinue

Write-Host "Done. root password is now: $newPass"
Write-Host "Then run: cd backend; mvn spring-boot:run"
