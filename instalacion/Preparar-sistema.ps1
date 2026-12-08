param([switch]$Grafico)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$homeApp = Join-Path $env:LOCALAPPDATA 'MujeresCelebranLaVida'
$staging = Join-Path $homeApp 'preparacion'
$service = $null
$lock = $null
$progreso = $null
$rotulo = $null
if ($Grafico) {
    Add-Type -AssemblyName System.Windows.Forms
    Add-Type -AssemblyName System.Drawing
    [System.Windows.Forms.Application]::EnableVisualStyles()
}
function Solicitar([string]$mensaje, [switch]$AsSecureString, [string]$Defecto='') {
    if (-not $Grafico) {
        if ($AsSecureString) { return Read-Host $mensaje -AsSecureString }
        if ($Defecto) { $v=Read-Host "$mensaje [$Defecto]"; if([string]::IsNullOrWhiteSpace($v)){return $Defecto}; return $v }
        return Read-Host $mensaje
    }
    $f = New-Object System.Windows.Forms.Form
    $f.Text='Mujeres Celebran la Vida | Instalación'; $f.StartPosition='CenterScreen'
    $f.ClientSize=New-Object System.Drawing.Size(520,170); $f.FormBorderStyle='FixedDialog'; $f.MaximizeBox=$false; $f.MinimizeBox=$false; $f.TopMost=$true
    $label=New-Object System.Windows.Forms.Label; $label.Text=$mensaje; $label.SetBounds(20,18,480,58)
    $t=New-Object System.Windows.Forms.TextBox; $t.SetBounds(20,78,480,26); $t.Text=$Defecto; $t.UseSystemPasswordChar=[bool]$AsSecureString
    $ok=New-Object System.Windows.Forms.Button; $ok.Text='Continuar'; $ok.SetBounds(294,120,100,30); $ok.DialogResult=[System.Windows.Forms.DialogResult]::OK
    $no=New-Object System.Windows.Forms.Button; $no.Text='Cancelar'; $no.SetBounds(400,120,100,30); $no.DialogResult=[System.Windows.Forms.DialogResult]::Cancel
    $f.Controls.AddRange(@($label,$t,$ok,$no)); $f.AcceptButton=$ok; $f.CancelButton=$no; $f.Add_Shown({$t.Focus(); $t.SelectAll()})
    try { if($f.ShowDialog() -ne [System.Windows.Forms.DialogResult]::OK){throw 'Instalación cancelada.'}; if($AsSecureString){return (ConvertTo-SecureString -String $t.Text -AsPlainText -Force)}; return $t.Text }
    finally { $t.Clear();$f.Dispose() }
}
function Confirmar([string]$mensaje) {
    if($Grafico){return ([System.Windows.Forms.MessageBox]::Show($mensaje,'Mujeres Celebran la Vida',4,32) -eq [System.Windows.Forms.DialogResult]::Yes)}
    return (Read-Host "$mensaje (SI/NO)") -eq 'SI'
}
function Estado([string]$mensaje) {
    Write-Host $mensaje
    if($Grafico){
        if(-not $script:progreso){
            $script:progreso=New-Object System.Windows.Forms.Form; $script:progreso.Text='Mujeres Celebran la Vida | Instalación'; $script:progreso.StartPosition='CenterScreen'; $script:progreso.ClientSize=New-Object System.Drawing.Size(520,145); $script:progreso.ControlBox=$false
            $script:rotulo=New-Object System.Windows.Forms.Label; $script:rotulo.SetBounds(22,18,480,65); $script:progreso.Controls.Add($script:rotulo)
            $barra=New-Object System.Windows.Forms.ProgressBar; $barra.SetBounds(22,97,475,17); $barra.Style='Marquee'; $barra.MarqueeAnimationSpeed=35; $script:progreso.Controls.Add($barra); $script:progreso.Show()
        }
        $script:rotulo.Text=$mensaje; $script:progreso.Refresh(); [System.Windows.Forms.Application]::DoEvents()
    }
}
function EsperarProceso($p) {
    # Retener el identificador nativo antes de esperar: Windows PowerShell puede
    # perder el código de salida de procesos iniciados con Start-Process.
    $null = $p.Handle
    while(-not $p.WaitForExit(250)){if($Grafico){[System.Windows.Forms.Application]::DoEvents()}}
    $p.WaitForExit()
    $codigo = $p.ExitCode
    if ($null -eq $codigo) { throw 'Windows no devolvió el código de salida del proceso. Consulte los registros de instalación.' }
    return [int]$codigo
}
function Preguntar($mensaje, $defecto) {
    $v = Solicitar $mensaje -Defecto $defecto
    if ([string]::IsNullOrWhiteSpace($v)) { return $defecto }
    return $v.Trim()
}
function TextoClave([Security.SecureString]$clave) {
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($clave)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}
function EjecutarMaven($carpeta, [string[]]$argumentos) {
    $nombre=Split-Path $carpeta -Leaf
    $dirLog=Join-Path $homeApp 'logs'; New-Item -ItemType Directory -Force $dirLog | Out-Null
    $cmd='/d /s /c ""'+(Join-Path $carpeta 'mvnw.cmd')+'" '+($argumentos -join ' ')+'"'
    $proc=Start-Process -FilePath $env:ComSpec -ArgumentList $cmd -WorkingDirectory $carpeta -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $dirLog ("compilar-$nombre.log")) -RedirectStandardError (Join-Path $dirLog ("compilar-$nombre-error.log"))
    $codigo = EsperarProceso $proc
    if($codigo -ne 0){throw "No se pudo compilar $nombre (código $codigo). Consulte el registro compilar-$nombre.log."}
    $archivo = if($nombre -eq 'api') {'target\mujeres-celebran-la-vida-api-1.0.0.jar'} else {'target\inventario-desktop-1.0-SNAPSHOT.jar'}
    $jar = Join-Path $carpeta $archivo
    if(-not (Test-Path $jar -PathType Leaf) -or (Get-Item $jar).Length -eq 0){throw "La compilación de $nombre no generó el archivo esperado."}
}
try {
    Write-Host 'Mujeres Celebran la Vida - Preparacion de Windows' -ForegroundColor Magenta
    New-Item -ItemType Directory -Force $homeApp | Out-Null
    $lock = [IO.File]::Open((Join-Path $homeApp 'sistema.lock'), 'OpenOrCreate','ReadWrite','None')
    if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { throw 'El puerto 8080 esta ocupado. Cierre la API anterior antes de preparar el sistema.' }
    $guardada=$null
    $cfgAnterior=Join-Path $homeApp 'programa\config.local.json'
    if(Test-Path $cfgAnterior){
        try { $guardada=Get-Content $cfgAnterior -Raw | ConvertFrom-Json; $null=ConvertTo-SecureString $guardada.dbPassword } catch { $guardada=$null }
    }
    $candidatos = @($env:JAVA_HOME)
    if($guardada){$candidatos+= $guardada.javaHome}
    $javac = Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($javac) { $candidatos += (Split-Path (Split-Path $javac.Source -Parent) -Parent) }
    foreach ($dir in @('C:\Program Files\Java','C:\Program Files\Eclipse Adoptium','D:\Java','C:\Java')) {
        if (Test-Path $dir) { $candidatos += @(Get-ChildItem $dir -Directory | Select-Object -ExpandProperty FullName) }
    }
    $jdk = $null
    foreach ($c in $candidatos) {
        if ($c -and (Test-Path (Join-Path $c 'bin\javac.exe')) -and (Test-Path (Join-Path $c 'release'))) {
            $rel = Get-Content (Join-Path $c 'release') -Raw
            if ($rel -match 'JAVA_VERSION="21(?:\.|"|\+)' -and $rel -match 'OS_ARCH="(?:amd64|x86_64)"') { $jdk = $c; break }
        }
    }
    if (-not $jdk) { $jdk = (Solicitar 'Ruta de la carpeta JDK 21 de 64 bits').Trim('"') }
    if (-not (Test-Path (Join-Path $jdk 'bin\javac.exe'))) { throw 'No se encontro el JDK 21. Instale Java 21 de 64 bits e indique la carpeta del JDK.' }
    $rel=Get-Content (Join-Path $jdk 'release') -Raw
    if ($rel -notmatch 'JAVA_VERSION="21(?:\.|"|\+)' -or $rel -notmatch 'OS_ARCH="(?:amd64|x86_64)"') { throw 'Se requiere JDK 21 de 64 bits.' }
    $env:JAVA_HOME = $jdk; $env:Path = "$jdk\bin;$env:Path"
    $psql = (Get-Command psql.exe -ErrorAction SilentlyContinue | Select-Object -First 1).Source
    if (-not $psql) {
        $pgRoot = Join-Path $env:ProgramFiles 'PostgreSQL'
        if (Test-Path $pgRoot) { $psql = Get-ChildItem $pgRoot -Filter psql.exe -Recurse -File -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName }
    }
    if (-not $psql) { $psql = (Solicitar 'Ruta completa de psql.exe de PostgreSQL').Trim('"') }
    if (-not (Test-Path $psql)) { throw 'Instale PostgreSQL y compruebe que el servicio este iniciado.' }
    $reusar=$false
    if($guardada -and $guardada.dbUrl -match '^jdbc:postgresql://127\.0\.0\.1:(\d{1,5})/([A-Za-z_][A-Za-z0-9_]*)$') {
        $puertoGuardado=$Matches[1]; $baseGuardada=$Matches[2]
        $reusar=Confirmar "Se encontró la instalación anterior. ¿Actualizar el programa conservando la base $baseGuardada y su conexión local?"
        if($reusar){$db=$baseGuardada; $port=$puertoGuardado; $user=$guardada.dbUser; $clave=ConvertTo-SecureString $guardada.dbPassword}
    }
    if(-not $reusar){
        $db = Preguntar 'Nombre de la base local' 'mujeres_celebran_la_vida'
        $port = Preguntar 'Puerto PostgreSQL' '5432'
        $user = Preguntar 'Usuario PostgreSQL' 'postgres'
        $clave = Solicitar 'Contraseña de PostgreSQL (no la del sistema)' -AsSecureString
    }
    if ($db -notmatch '^[A-Za-z_][A-Za-z0-9_]*$' -or $user -notmatch '^[A-Za-z_][A-Za-z0-9_]*$' -or $port -notmatch '^\d{1,5}$' -or [int]$port -lt 1 -or [int]$port -gt 65535) { throw 'Nombre, usuario o puerto no validos.' }
    $env:PGPASSWORD = TextoClave $clave
    $pg = @('-X','-w','-h','127.0.0.1','-p',$port,'-U',$user,'-v','ON_ERROR_STOP=1')
    $existe = & $psql @pg -d postgres -At -c "SELECT 1 FROM pg_database WHERE datname='$db'"
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo conectar a PostgreSQL. Revise el servicio, puerto, usuario y contrasena.' }
    if (($existe | Out-String).Trim() -ne '1') {
        if (-not (Confirmar "La base $db no existe. ¿Crear una base nueva y vacía?")) { throw 'Preparacion cancelada.' }
        & $psql @pg -d postgres -c "CREATE DATABASE `"$db`""
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear la base de datos.' }
    }
    $tablas = & $psql @pg -d $db -At -c "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE'"
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo inspeccionar la base.' }
    if (($tablas | Out-String).Trim() -eq '0') {
        if (-not (Confirmar "La base $db está vacía. ¿Cargar el esquema inicial?")) { throw 'Preparacion cancelada.' }
        & $psql @pg -d $db --single-transaction -f (Join-Path $root 'database\esquema.sql')
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo cargar el esquema; no continue sin revisar PostgreSQL.' }
    } else {
        # Copia de seguridad previa a cualquier migración. No exportar datos al repositorio.
        $dump=Join-Path (Split-Path $psql -Parent) 'pg_dump.exe'
        if(-not (Test-Path $dump)){throw 'No se encontró pg_dump.exe. No se realizará ninguna actualización sin respaldo.'}
        $copias=Join-Path $homeApp 'respaldos'; New-Item -ItemType Directory -Force $copias | Out-Null
        $copia=Join-Path $copias ("$db-"+(Get-Date -Format 'yyyyMMdd-HHmmss')+'-'+([guid]::NewGuid().ToString('N').Substring(0,6))+'.backup')
        Estado 'Guardando una copia de seguridad de la base existente…'
        & $dump -h 127.0.0.1 -p $port -U $user -w -Fc -f $copia $db
        if($LASTEXITCODE -ne 0 -or -not (Test-Path $copia) -or (Get-Item $copia).Length -eq 0){throw 'No se pudo completar el respaldo. La actualización fue detenida.'}
        $fotos=Join-Path $homeApp 'uploads'; if(Test-Path $fotos){Copy-Item $fotos ($copia+'.fotos') -Recurse -Force}
    }
    $required = "'articulo','categoria','ubicacion','stock','tercero','usuario','rol','usuario_rol','donacion','detalle_donacion','prestamo','detalle_prestamo','devolucion','detalle_devolucion','entrega','detalle_entrega','reserva','detalle_reserva','movimiento','fotografia'"
    $n = & $psql @pg -d $db -At -c "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='public' AND table_name IN ($required)"
    if ($LASTEXITCODE -ne 0 -or ($n | Out-String).Trim() -ne '20') { throw 'El esquema existente no coincide con las 20 tablas esperadas. No se modifico su contenido.' }
    $cuentas = & $psql @pg -d $db -At -c 'SELECT COUNT(*) FROM public.usuario'
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo consultar usuarios.' }
    $adminClave = $null
    if (($cuentas | Out-String).Trim() -eq '0') {
        $adminClave = Solicitar 'Nueva contraseña de la cuenta admin (mínimo 10 caracteres)' -AsSecureString
        if ($adminClave.Length -lt 10) { throw 'La contrasena de admin debe tener por lo menos 10 caracteres.' }
        $confirmar = Solicitar 'Repita la contraseña de admin' -AsSecureString
        if ((TextoClave $adminClave) -cne (TextoClave $confirmar)) { throw 'Las contrasenas no coinciden.' }
    }
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    if (Test-Path $staging) { Remove-Item $staging -Recurse -Force }
    New-Item -ItemType Directory -Force (Join-Path $staging 'desktop') | Out-Null
    Estado 'Preparando el servidor. No hace falta realizar ninguna acción mientras se instala.'
    EjecutarMaven (Join-Path $root 'api') @('-B','-DskipTests','clean','package')
    Estado 'Preparando la aplicación de escritorio…'
    EjecutarMaven (Join-Path $root 'desktop') @('-B','-DskipTests','clean','package','org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies','-DincludeScope=runtime')
    Copy-Item (Join-Path $root 'api\target\mujeres-celebran-la-vida-api-1.0.0.jar') (Join-Path $staging 'api.jar')
    Copy-Item (Join-Path $root 'desktop\target\inventario-desktop-1.0-SNAPSHOT.jar') (Join-Path $staging 'desktop\')
    Copy-Item (Join-Path $root 'desktop\target\dependency\*.jar') (Join-Path $staging 'desktop\')
    if (-not (Get-ChildItem (Join-Path $staging 'desktop') -Filter '*-win.jar')) { throw 'No se encontraron las bibliotecas nativas JavaFX para Windows.' }
    $cfg = [ordered]@{ javaHome=$jdk; dbUrl="jdbc:postgresql://127.0.0.1:$port/$db"; dbUser=$user; dbPassword=($clave | ConvertFrom-SecureString) }
    # DPAPI: solo el mismo usuario de Windows puede descifrar la contrasena.
    $cfg | ConvertTo-Json | Set-Content (Join-Path $staging 'config.local.json') -Encoding UTF8
    Copy-Item (Join-Path $PSScriptRoot 'Abrir-sistema.ps1'),(Join-Path $PSScriptRoot 'Mujeres Celebran la Vida.vbs'),(Join-Path $PSScriptRoot 'sistema.ico'),(Join-Path $PSScriptRoot 'Servicio.ps1') $staging
    . (Join-Path $staging 'Servicio.ps1')
    . (Join-Path $PSScriptRoot 'Verificar-sistema.ps1')
    Estado 'Verificando inventario, préstamos, devoluciones, reportes y permisos en una base temporal…'
    VerificarSistema $staging $homeApp $cfg $psql $pg $root $clave
    Estado 'Comprobando la base de trabajo…'
    if ($adminClave) { $env:MCV_INITIAL_ADMIN_PASSWORD = TextoClave $adminClave }
    $service = IniciarApi $staging $homeApp $cfg
    Remove-Item Env:MCV_INITIAL_ADMIN_PASSWORD -ErrorAction SilentlyContinue
    if ($adminClave) {
        $login=Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/auth/login' -Method Post -ContentType 'application/json' -Body (@{usuario='admin';password=(TextoClave $adminClave)} | ConvertTo-Json -Compress) -TimeoutSec 10
        if ($login.rol -ne 'ADMINISTRADOR' -or -not $login.token) { throw 'No se pudo verificar el administrador inicial.' }
    }
    if ($adminClave) { $identificador='admin'; $claveUsuario=$adminClave }
    else {
        if($progreso){$progreso.Hide()}
        $identificador=Solicitar 'Usuario del sistema para verificar el acceso (no el usuario de PostgreSQL)' -Defecto 'admin'
        $claveUsuario=Solicitar 'Contraseña de ese usuario del sistema' -AsSecureString
        if($progreso){$progreso.Show()}
    }
    $env:MCV_VALIDATION_USER=$identificador; $env:MCV_VALIDATION_PASSWORD=TextoClave $claveUsuario
    $env:ONG_API_URL='http://127.0.0.1:8080/api'
    $logdir=Join-Path $homeApp 'logs'; $javaExe=Join-Path $jdk 'bin\java.exe'; $cp=Join-Path $staging 'desktop\*'
    try {
        $pValidar=Start-Process -FilePath $javaExe -ArgumentList ('-Xmx384m -cp "'+$cp+'" com.ong.desktop.servicios.VerificacionInstalacion --lectura') -WorkingDirectory $staging -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $logdir 'verificacion-base.log') -RedirectStandardError (Join-Path $logdir 'verificacion-base-error.log')
        if((EsperarProceso $pValidar) -ne 0){throw 'No se pudo verificar el inicio de sesión o los datos existentes. Consulte verificacion-base-error.log. Se conserva el programa anterior.'}
    } finally { Remove-Item Env:MCV_VALIDATION_USER,Env:MCV_VALIDATION_PASSWORD -ErrorAction SilentlyContinue }
    Stop-Process -Id $service.Id -ErrorAction SilentlyContinue; $service.WaitForExit(10000) | Out-Null; $service=$null
    $app = Join-Path $homeApp 'programa'
    $anterior = Join-Path $homeApp 'programa-anterior'
    if (Test-Path $anterior) { Remove-Item $anterior -Recurse -Force }
    if (Test-Path $app) { Move-Item $app $anterior }
    try { Move-Item $staging $app } catch { if ((Test-Path $anterior) -and -not (Test-Path $app)) { Move-Item $anterior $app }; throw }
    $shell = New-Object -ComObject WScript.Shell
    $escritorio = [Environment]::GetFolderPath('DesktopDirectory')
    $lnk = $shell.CreateShortcut((Join-Path $escritorio 'Mujeres Celebran la Vida.lnk'))
    $lnk.TargetPath = Join-Path $env:WINDIR 'System32\wscript.exe'
    $lnk.Arguments = '"' + (Join-Path $app 'Mujeres Celebran la Vida.vbs') + '"'
    $lnk.WorkingDirectory = $app; $lnk.IconLocation = (Join-Path $app 'sistema.ico') + ',0'; $lnk.Description = 'Sistema de inventario de Mujeres Celebran la Vida'; $lnk.Save()
    if($progreso){$progreso.Close();$progreso.Dispose();$progreso=$null}
    if($Grafico){[System.Windows.Forms.MessageBox]::Show('Instalación terminada. Abrí Mujeres Celebran la Vida desde el Escritorio. Se conservaron los datos de trabajo.','Mujeres Celebran la Vida',0,64) | Out-Null}
    Write-Host 'Preparación terminada. Abra Mujeres Celebran la Vida desde el Escritorio.' -ForegroundColor Green
    exit 0
} catch {
    $mensaje=$_.Exception.Message
    try { $dir=Join-Path $homeApp 'logs'; New-Item -ItemType Directory -Force $dir | Out-Null; Add-Content (Join-Path $dir 'instalacion-error.log') ((Get-Date).ToString('s')+' '+$mensaje) -Encoding UTF8 } catch {}
    if($progreso){$progreso.Close();$progreso.Dispose();$progreso=$null}
    if($Grafico){[System.Windows.Forms.MessageBox]::Show("No se pudo completar la instalación.`n$mensaje`n`nRegistros: $homeApp\logs",'Mujeres Celebran la Vida',0,16) | Out-Null}
    Write-Host "No se pudo preparar el sistema: $mensaje" -ForegroundColor Red; exit 1
}
finally {
    if ($service -and -not $service.HasExited) { Stop-Process -Id $service.Id -ErrorAction SilentlyContinue }
    foreach ($v in @('PGPASSWORD','DB_PASSWORD','MCV_INITIAL_ADMIN_PASSWORD','MCV_INSTANCE','MCV_DATA_DIR','MCV_TEST_PASSWORD','MCV_TEST_INSTANCE','MCV_VALIDATION_USER','MCV_VALIDATION_PASSWORD')) { Remove-Item "Env:$v" -ErrorAction SilentlyContinue }
    if ($lock) { $lock.Dispose() }
    if($progreso){$progreso.Dispose()}
}
