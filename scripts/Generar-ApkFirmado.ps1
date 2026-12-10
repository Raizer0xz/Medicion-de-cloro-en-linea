[CmdletBinding()]
param(
    [uri] $ApiUrl,
    [string] $SdkPath
)

$ErrorActionPreference = 'Stop'
$proyecto = Split-Path -Parent $PSScriptRoot
if ($ApiUrl -and (!$ApiUrl.IsAbsoluteUri -or $ApiUrl.Scheme -ne 'https' -or
    $ApiUrl.UserInfo -or $ApiUrl.Query -or $ApiUrl.Fragment)) {
    throw 'La URL del backend debe ser absoluta, HTTPS y sin credenciales, consulta ni fragmento.'
}

if (!$SdkPath) {
    $SdkPath = $env:ANDROID_HOME
    if (!$SdkPath) { $SdkPath = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
}
$apksigner = Get-ChildItem -LiteralPath (Join-Path $SdkPath 'build-tools') -Directory |
    Where-Object { $_.Name -match '^\d+\.\d+\.\d+$' } |
    Sort-Object { [version] $_.Name } -Descending |
    ForEach-Object { Join-Path $_.FullName 'apksigner.bat' } |
    Where-Object { Test-Path -LiteralPath $_ } |
    Select-Object -First 1
if (!$apksigner) { throw 'Android SDK Build-Tools con apksigner.bat es necesario.' }

function Find-Keytool {
    $comando = Get-Command keytool.exe -ErrorAction SilentlyContinue
    if ($comando) { return $comando.Source }
    $rutas = @()
    if ($env:JAVA_HOME) { $rutas += Join-Path $env:JAVA_HOME 'bin\keytool.exe' }
    $directorios = Get-ChildItem -Path (Join-Path $env:ProgramFiles 'Java\jdk-*') -Directory -ErrorAction SilentlyContinue
    $rutas += $directorios | ForEach-Object { Join-Path $_.FullName 'bin\keytool.exe' }
    $rutas += Join-Path $env:ProgramFiles 'Android\Android Studio\jbr\bin\keytool.exe'
    $rutas | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
}

$rutaFirma = Join-Path $proyecto '.signing'
$almacen = Join-Path $rutaFirma 'cloro-eft.jks'
$archivoClave = Join-Path $rutaFirma 'clave.dpapi'
$hayAlmacen = Test-Path -LiteralPath $almacen
$hayClave = Test-Path -LiteralPath $archivoClave
if ($hayAlmacen -ne $hayClave) {
    throw 'La firma local está incompleta. Restaura juntos cloro-eft.jks y clave.dpapi.'
}

$anterior = @{
    CLORO_SIGNING_STORE_FILE = $env:CLORO_SIGNING_STORE_FILE
    CLORO_SIGNING_PASSWORD = $env:CLORO_SIGNING_PASSWORD
    CLORO_SIGNING_ALIAS = $env:CLORO_SIGNING_ALIAS
}

Push-Location -LiteralPath $proyecto
try {
    $env:CLORO_SIGNING_STORE_FILE = $almacen
    $env:CLORO_SIGNING_ALIAS = 'cloro-eft'
    if ($hayAlmacen) {
        $claveSegura = Get-Content -LiteralPath $archivoClave -Raw | ConvertTo-SecureString
        $env:CLORO_SIGNING_PASSWORD = [System.Net.NetworkCredential]::new('', $claveSegura).Password
    } else {
        $keytool = Find-Keytool
        if (!$keytool) { throw 'No se encontró keytool.exe. Instala un JDK o configura JAVA_HOME.' }
        $bytes = [byte[]]::new(32)
        $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        $env:CLORO_SIGNING_PASSWORD = [Convert]::ToBase64String($bytes)
        $claveCifrada = ConvertTo-SecureString $env:CLORO_SIGNING_PASSWORD -AsPlainText -Force |
            ConvertFrom-SecureString
        New-Item -Path $rutaFirma -ItemType Directory -Force | Out-Null
        & $keytool -genkeypair -storetype JKS -keystore $almacen -alias $env:CLORO_SIGNING_ALIAS `
            -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Medicion de cloro, OU=DSY1105' `
            -storepass:env CLORO_SIGNING_PASSWORD -keypass:env CLORO_SIGNING_PASSWORD
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo generar la clave de firma.' }
        Set-Content -LiteralPath $archivoClave -Value $claveCifrada -NoNewline -Encoding Ascii
    }

    $argumentos = @('--no-configuration-cache', '-PCLORO_DEMO_LOCAL=false')
    if ($ApiUrl) {
        $argumentos += ':app:assembleRelease', "-PCLORO_API_URL=$($ApiUrl.AbsoluteUri)"
        $variante = 'release'
        $nombre = 'MedicionCloro.apk'
    } else {
        $argumentos += ':app:assembleEntregaUsb'
        $variante = 'entregaUsb'
        $nombre = 'MedicionCloro-USB.apk'
    }
    & .\gradlew.bat @argumentos
    if ($LASTEXITCODE -ne 0) { throw 'Gradle no pudo generar el APK firmado.' }

    $salidaGradle = Join-Path $proyecto "app\build\outputs\apk\$variante"
    $metadata = Get-Content -LiteralPath (Join-Path $salidaGradle 'output-metadata.json') -Raw | ConvertFrom-Json
    if ($metadata.elements.Count -ne 1) { throw 'Se esperaba un único APK de entrega.' }
    $apk = Join-Path $salidaGradle $metadata.elements[0].outputFile
    & $apksigner verify --verbose --print-certs $apk
    if ($LASTEXITCODE -ne 0) { throw 'La firma del APK no pasó la verificación.' }

    $destino = Join-Path $proyecto 'build\entrega'
    New-Item -Path $destino -ItemType Directory -Force | Out-Null
    $archivoFinal = Join-Path $destino $nombre
    Copy-Item -LiteralPath $apk -Destination $archivoFinal -Force
    $hash = (Get-FileHash -LiteralPath $archivoFinal -Algorithm SHA256).Hash.ToLowerInvariant()
    Set-Content -LiteralPath "$archivoFinal.sha256" -Value "$hash *$nombre" -Encoding Ascii
    Write-Output "APK firmado: $archivoFinal"
} finally {
    foreach ($nombreVariable in $anterior.Keys) {
        [Environment]::SetEnvironmentVariable($nombreVariable, $anterior[$nombreVariable], 'Process')
    }
    Pop-Location
}
