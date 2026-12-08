# 注册“工作日定时桌面提醒”计划任务
# 用法：以当前用户身份运行即可（一般无需管理员）
#   powershell -ExecutionPolicy Bypass -File register-daily-reminder.ps1
# 可选参数：
#   -Time "09:00"          每天触发时间（默认 09:00）
#   -TaskName "..."        计划任务名称
param(
    [string]$Time = "09:00",
    [string]$TaskName = "StockPicker-DailyReminder"
)

$ErrorActionPreference = "Stop"

$scriptPath = Join-Path $PSScriptRoot "daily-reminder.ps1"
if (-not (Test-Path $scriptPath)) {
    throw "未找到提醒脚本：$scriptPath"
}

# 解析触发时间（当天日期 + 指定时分）
$triggerTime = [datetime]::ParseExact(
    "${Time}",
    "HH:mm",
    [System.Globalization.CultureInfo]::InvariantCulture
)
$at = (Get-Date).Date.AddHours($triggerTime.Hour).AddMinutes($triggerTime.Minute)

$action = New-ScheduledTaskAction -Execute "powershell.exe" `
    -Argument "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$scriptPath`""

# 周一至周五，每个工作日触发一次
$trigger = New-ScheduledTaskTrigger -Weekly `
    -DaysOfWeek Monday, Tuesday, Wednesday, Thursday, Friday `
    -At $at

$settings = New-ScheduledTaskSettingsSet `
    -AllowStartIfOnBatteries `
    -DontStopIfGoingOnBatteries `
    -StartWhenAvailable

Register-ScheduledTask -TaskName $TaskName `
    -Action $action `
    -Trigger $trigger `
    -Settings $settings `
    -Description "周一至周五 $Time 弹出桌面提醒" `
    -Force | Out-Null

Write-Host "已注册计划任务：$TaskName（周一至周五 $Time 触发）"
