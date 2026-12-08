$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms
$datos = Split-Path $PSScriptRoot -Parent
$api = $null; $lock = $null
try {
    try { $lock = [IO.File]::Open((Join-Path $datos 'sistema.lock'),'OpenOrCreate','ReadWrite','None') } catch { [System.Windows.Forms.MessageBox]::Show('El sistema ya se esta abriendo o esta en uso.','Mujeres Celebran la Vida') | Out-Null; return }
    if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { throw 'Hay otro programa usando el puerto 8080. Solicite ayuda al responsable tecnico.' }
    $cfg = Get-Content (Join-Path $PSScriptRoot 'config.local.json') -Raw | ConvertFrom-Json
    . (Join-Path $PSScriptRoot 'Servicio.ps1')
    $api = IniciarApi $PSScriptRoot $datos $cfg
    $env:ONG_API_URL = 'http://127.0.0.1:8080/api'
    $java = Join-Path $cfg.javaHome 'bin\javaw.exe'; $cp = Join-Path $PSScriptRoot 'desktop\*'
    $logs = Join-Path $datos 'logs'
    $desktop = Start-Process -FilePath $java -ArgumentList ('-Xms64m -Xmx512m -cp "'+$cp+'" com.ong.desktop.Lanzador') -WorkingDirectory $PSScriptRoot -WindowStyle Normal -PassThru -RedirectStandardOutput (Join-Path $logs 'escritorio.log') -RedirectStandardError (Join-Path $logs 'escritorio-error.log')
    $null = $desktop.Handle
    while (-not $desktop.WaitForExit(1000)) {
        if ($api.HasExited) {
            [System.Windows.Forms.MessageBox]::Show('Se detuvo la conexión con el sistema. Cerrá la aplicación y volvé a abrirla. Si el problema continúa, avisá al responsable técnico.','Mujeres Celebran la Vida',0,16) | Out-Null
            $desktop.WaitForExit()
            break
        }
    }
    $desktop.WaitForExit()
    if ($desktop.ExitCode -ne 0) { throw 'La aplicacion se cerro de forma inesperada. Solicite ayuda al responsable tecnico.' }
} catch {
    try { Add-Content (Join-Path $datos 'logs\inicio.log') ((Get-Date).ToString('s')+' '+$_.ToString()) -Encoding UTF8 } catch {}
    [System.Windows.Forms.MessageBox]::Show("No se pudo abrir el sistema.`n$($_.Exception.Message)`n`nRegistros: $datos\logs",'Mujeres Celebran la Vida',0,16) | Out-Null
} finally {
    if ($api -and -not $api.HasExited) { Stop-Process -Id $api.Id -ErrorAction SilentlyContinue }
    if ($lock) { $lock.Dispose() }
}
