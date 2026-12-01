param(
    [Parameter(Mandatory=$true)][ValidatePattern('^[A-Za-z0-9_-]+$')][string]$InstanceName
)
$ErrorActionPreference = 'Stop'
try {
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent()
    $principal = New-Object Security.Principal.WindowsPrincipal($identity)
    if (-not $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
        throw 'Can quyen Administrator de chuan bi ket noi SQL Server.'
    }
    $roots = @('HKLM:\SOFTWARE\Microsoft\Microsoft SQL Server','HKLM:\SOFTWARE\WOW6432Node\Microsoft\Microsoft SQL Server')
    $base = $null
    foreach ($root in $roots) {
        $instances = Get-ItemProperty -LiteralPath ($root+'\Instance Names\SQL') -ErrorAction SilentlyContinue
        if ($null -ne $instances) {
            $property = $instances.PSObject.Properties[$InstanceName]
            if ($null -ne $property -and $property.Value -like 'MSSQL*') {
                $base = $root+'\'+$property.Value+'\MSSQLServer\SuperSocketNetLib\Tcp'
                break
            }
        }
    }
    if (-not $base) { throw ('Khong tim thay SQL Server instance '+$InstanceName+'. Khong thay doi cau hinh nao.') }
    $tcp = Get-ItemProperty -LiteralPath $base
    $serviceName = if ($InstanceName -eq 'MSSQLSERVER') { 'MSSQLSERVER' } else { 'MSSQL$'+$InstanceName }
    $service = Get-Service -Name $serviceName
    $changed = $false
    if ($tcp.Enabled -ne 1) {
        # TCP was disabled: enable only loopback, without opening a LAN listener or changing authentication.
        $loopbacks = @(Get-ChildItem -LiteralPath $base | Where-Object { $_.PSChildName -ne 'IPAll' } | Where-Object {
            $p=Get-ItemProperty -LiteralPath $_.PSPath
            $p.IpAddress -eq '127.0.0.1' -or $p.IpAddress -eq '::1'
        })
        if ($loopbacks.Count -eq 0) { throw 'Khong tim thay dia chi loopback trong cau hinh SQL. Khong thay doi cau hinh.' }
        $chosen = 0
        foreach ($port in (@(1433) + (14330..14350))) {
            $listener=$null
            try {
                $listener=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,$port)
                $listener.Start();$listener.Stop();$chosen=$port;break
            } catch { if ($listener) {$listener.Stop()} }
        }
        if ($chosen -eq 0) { throw 'Khong tim thay cong TCP trong cho ket noi cuc bo.' }
        foreach ($key in @(Get-ChildItem -LiteralPath $base | Where-Object { $_.PSChildName -ne 'IPAll' })) {
            $p=Get-ItemProperty -LiteralPath $key.PSPath
            $local=$p.IpAddress -eq '127.0.0.1' -or $p.IpAddress -eq '::1'
            Set-ItemProperty -LiteralPath $key.PSPath -Name Enabled -Value ([int]$local)
            if ($local) {
                Set-ItemProperty -LiteralPath $key.PSPath -Name TcpDynamicPorts -Value ''
                Set-ItemProperty -LiteralPath $key.PSPath -Name TcpPort -Value ([string]$chosen)
            }
        }
        Set-ItemProperty -LiteralPath $base -Name ListenOnAllIPs -Value 0
        Set-ItemProperty -LiteralPath $base -Name Enabled -Value 1
        $changed=$true
    }
    if ($service.Status -ne 'Running') {
        Start-Service -Name $serviceName
    } elseif ($changed) {
        # Do not force-stop dependent services. Windows will reject the restart if dependencies block it.
        Restart-Service -Name $serviceName
    }
    $service=Get-Service -Name $serviceName
    $service.WaitForStatus([ServiceProcess.ServiceControllerStatus]::Running,[TimeSpan]::FromSeconds(30))
    exit 0
} catch {
    Add-Type -AssemblyName System.Windows.Forms
    [Windows.Forms.MessageBox]::Show($_.Exception.Message,'TechStore - SQL Server') | Out-Null
    exit 1
}
