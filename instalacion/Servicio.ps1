function IniciarApi($app, $datos, $cfg) {
    $ErrorActionPreference = 'Stop'
    $env:DB_URL = $cfg.dbUrl; $env:DB_USERNAME = $cfg.dbUser
    $sec = ConvertTo-SecureString $cfg.dbPassword
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try { $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
    $env:SERVER_ADDRESS = '127.0.0.1'; $env:MCV_DATA_DIR = $datos; $env:MCV_INSTANCE = [guid]::NewGuid().ToString()
    $marca = $env:MCV_INSTANCE
    $logs = Join-Path $datos 'logs'; New-Item -ItemType Directory -Force $logs | Out-Null
    $java = Join-Path $cfg.javaHome 'bin\java.exe'
    $jar = Join-Path $app 'api.jar'
    $p = $null
    try {
        $p = Start-Process -FilePath $java -ArgumentList ('-Xms64m -Xmx384m -jar "'+$jar+'"') -WorkingDirectory $app -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $logs 'api.log') -RedirectStandardError (Join-Path $logs 'api-error.log')
        $limite = (Get-Date).AddSeconds(75)
        do {
            if ($p.HasExited) { throw 'La API no pudo iniciar. Consulte api.log y api-error.log.' }
            try { $salud = Invoke-RestMethod 'http://127.0.0.1:8080/api/salud' -TimeoutSec 2; if ($salud.estado -eq 'ok' -and $salud.instancia -eq $marca) { return $p } } catch { }
            Start-Sleep -Milliseconds 700
        } while ((Get-Date) -lt $limite)
        throw 'La API no respondio. Revise PostgreSQL y los registros.'
    } catch { if ($p -and -not $p.HasExited) { Stop-Process -Id $p.Id -ErrorAction SilentlyContinue }; throw }
    finally { Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue; Remove-Item Env:MCV_INITIAL_ADMIN_PASSWORD -ErrorAction SilentlyContinue }
}
