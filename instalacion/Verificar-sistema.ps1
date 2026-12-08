function VerificarSistema($app,$datos,$cfg,$psql,$pg,$root,[Security.SecureString]$clave) {
    $ErrorActionPreference='Stop'
    $prueba='mcv_prueba_'+[guid]::NewGuid().ToString('N').Substring(0,12)
    $dir=Join-Path $datos 'verificacion-temporal'; New-Item -ItemType Directory -Force $dir | Out-Null
    $logs=Join-Path $datos 'logs'; New-Item -ItemType Directory -Force $logs | Out-Null
    $creada=$false; $servidor=$null
    try {
        $env:PGPASSWORD=TextoClave $clave
        & $psql @pg -d postgres -c "CREATE DATABASE `"$prueba`" TEMPLATE template0"
        if($LASTEXITCODE -ne 0){throw 'La cuenta PostgreSQL necesita permiso para crear una base temporal de verificación.'}
        $creada=$true
        & $psql @pg -d $prueba --single-transaction -f (Join-Path $root 'database\esquema.sql')
        if($LASTEXITCODE -ne 0){throw 'No se pudo cargar el esquema en la base de prueba.'}
        Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
        $cfgTest=[pscustomobject]@{javaHome=$cfg.javaHome;dbUrl=($cfg.dbUrl -replace '/[^/]+$',('/'+$prueba));dbUser=$cfg.dbUser;dbPassword=$cfg.dbPassword}
        $env:MCV_TEST_PASSWORD=[guid]::NewGuid().ToString('N')
        $env:MCV_INITIAL_ADMIN_PASSWORD=$env:MCV_TEST_PASSWORD
        $servidor=IniciarApi $app $dir $cfgTest
        $env:MCV_TEST_INSTANCE=$env:MCV_INSTANCE
        $env:ONG_API_URL='http://127.0.0.1:8080/api'
        $java=Join-Path $cfg.javaHome 'bin\java.exe'; $cp=Join-Path $app 'desktop\*'
        $p=Start-Process -FilePath $java -ArgumentList ('-Xmx384m -cp "'+$cp+'" com.ong.desktop.servicios.VerificacionInstalacion') -WorkingDirectory $app -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $logs 'verificacion-operaciones.log') -RedirectStandardError (Join-Path $logs 'verificacion-operaciones-error.log')
        if((EsperarProceso $p) -ne 0){throw 'Una prueba de operaciones falló. No se instalará la nueva versión. Consulte verificacion-operaciones.log y verificacion-operaciones-error.log.'}
    } finally {
        if($servidor -and -not $servidor.HasExited){Stop-Process -Id $servidor.Id -ErrorAction SilentlyContinue; $servidor.WaitForExit(10000)|Out-Null}
        if($creada){
            $env:PGPASSWORD=TextoClave $clave
            # Solo puede eliminarse la base temporal creada por esta ejecución.
            if($prueba -match '^mcv_prueba_[a-f0-9]{12}$'){ & $psql @pg -d postgres -c "DROP DATABASE `"$prueba`" WITH (FORCE)"; if($LASTEXITCODE -ne 0){Write-Warning "No se pudo limpiar la base temporal $prueba."} }
        }
        Remove-Item Env:PGPASSWORD,Env:MCV_TEST_PASSWORD,Env:MCV_TEST_INSTANCE,Env:MCV_INITIAL_ADMIN_PASSWORD -ErrorAction SilentlyContinue
        if(Test-Path (Join-Path $dir 'logs\api.log')){Copy-Item (Join-Path $dir 'logs\api.log') (Join-Path $logs 'verificacion-api.log') -Force}
        if(Test-Path (Join-Path $dir 'logs\api-error.log')){Copy-Item (Join-Path $dir 'logs\api-error.log') (Join-Path $logs 'verificacion-api-error.log') -Force}
        if(Test-Path (Join-Path $dir 'uploads')){Remove-Item (Join-Path $dir 'uploads') -Recurse -Force}
    }
}
