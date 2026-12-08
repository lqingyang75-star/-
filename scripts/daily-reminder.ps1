# 工作日定时桌面提醒：弹出 Windows 系统通知
# 由“计划任务”在周一至周五固定时间调用（见 register-daily-reminder.ps1）
param(
    [string]$Title = "个人投资记账 · 每日提醒",
    [string]$Message = "新的一天开始啦，别忘了看看自选股行情和持仓盈亏～"
)

$ErrorActionPreference = "Stop"

function Show-Toast {
    # 优先使用 Windows 10/11 原生 Toast 通知
    [Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null
    [Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime] | Out-Null

    $template = @"
<toast>
  <visual>
    <binding template="ToastGeneric">
      <text>$Title</text>
      <text>$Message</text>
    </binding>
  </visual>
</toast>
"@

    $xml = New-Object Windows.Data.Xml.Dom.XmlDocument
    $xml.LoadXml($template)
    $toast = New-Object Windows.UI.Notifications.ToastNotification $xml
    # 使用 Windows PowerShell 已注册的 AppID，保证通知能正常显示
    $appId = '{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\WindowsPowerShell\v1.0\powershell.exe'
    [Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier($appId).Show($toast)
}

function Show-Balloon {
    # 回退方案：任务栏气泡提示（老系统或 WinRT 不可用时）
    Add-Type -AssemblyName System.Windows.Forms
    Add-Type -AssemblyName System.Drawing
    $balloon = New-Object System.Windows.Forms.NotifyIcon
    $balloon.Icon = [System.Drawing.SystemIcons]::Information
    $balloon.BalloonTipTitle = $Title
    $balloon.BalloonTipText = $Message
    $balloon.Visible = $true
    $balloon.ShowBalloonTip(10000)
    Start-Sleep -Seconds 6
    $balloon.Dispose()
}

try {
    Show-Toast
}
catch {
    Show-Balloon
}
