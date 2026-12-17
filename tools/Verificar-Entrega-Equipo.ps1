[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$Backend,
    [switch]$Instrumentadas
)
$ErrorActionPreference = 'Stop'
$android = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$api = (Resolve-Path $Backend).Path
$expected = 'refs/heads/entrega/final-equipo-eft'
function Confirmar-Copia([string]$path) {
    $head = & git -C $path rev-parse HEAD
    if ($LASTEXITCODE -ne 0) { throw "No se pudo leer HEAD en $path" }
    $remote = & git -C $path ls-remote origin $expected
    if ($LASTEXITCODE -ne 0 -or !$remote -or ($remote -split '\s+')[0] -ne $head) {
        throw "La copia no coincide con la rama final remota: $path"
    }
    $dirty = & git -C $path status --porcelain --untracked-files=no
    if ($LASTEXITCODE -ne 0 -or $dirty) { throw "Hay cambios locales tracked: $path" }
    Write-Host "VERSION VERIFICADA: $head"
}
function Ejecutar([string]$path,[string]$programa,[string[]]$argumentos) {
    Push-Location $path
    try {
        & $programa @argumentos
        if ($LASTEXITCODE -ne 0) { throw "Fallo de $programa ($LASTEXITCODE)" }
    } finally { Pop-Location }
}
Confirmar-Copia $android
Confirmar-Copia $api

if (!(Test-Path "$env:ANDROID_HOME\platform-tools\adb.exe")) {
    $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
}
if (!(Test-Path "$env:ANDROID_HOME\platform-tools\adb.exe")) {
    throw "No se encontro el SDK Android. Configura ANDROID_HOME."
}
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
if (!(Get-Command java.exe -ErrorAction SilentlyContinue) -and
    (Test-Path "$env:ProgramFiles\Android\Android Studio\jbr\bin\java.exe")) {
    $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"
    $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
}

# Fuerza H2 en memoria aun si la terminal tenia una URL MySQL configurada.
# Restaura las variables del proceso sin mostrarlas.
$aislamiento = @{
    SPRING_PROFILES_ACTIVE = 'test'
    SPRING_DATASOURCE_URL = 'jdbc:h2:mem:medicioncloro;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE'
    SPRING_DATASOURCE_DRIVER_CLASS_NAME = 'org.h2.Driver'
    SPRING_DATASOURCE_USERNAME = 'sa'
    SPRING_DATASOURCE_PASSWORD = ''
    SPRING_JPA_HIBERNATE_DDL_AUTO = 'create-drop'
    SPRING_APPLICATION_JSON = $null
    DB_URL = 'jdbc:h2:mem:medicioncloro;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE'
    DB_USERNAME = 'sa'
    DB_PASSWORD = ''
}
$previas = @{}
try {
    foreach ($nombre in $aislamiento.Keys) {
        $previas[$nombre] = [Environment]::GetEnvironmentVariable($nombre, 'Process')
        [Environment]::SetEnvironmentVariable($nombre, $aislamiento[$nombre], 'Process')
    }
    Ejecutar $api '.\mvnw.cmd' @('-B','verify')
} finally {
    foreach ($nombre in $previas.Keys) {
        [Environment]::SetEnvironmentVariable($nombre, $previas[$nombre], 'Process')
    }
}
Ejecutar $api 'node.exe' @('--test','tools/ensayo-historial.test.mjs')
Ejecutar $android '.\gradlew.bat' @('--no-daemon','--console=plain','-PQA_APPLICATION_ID_SUFFIX=.qa.equipo',':app:testDebugUnitTest',':app:lintDebug',':app:jacocoDomainRulesVerification',':app:jacocoDomainRulesReport',':app:assembleDebug')

$pwa = Join-Path $android 'pwa'
Ejecutar $pwa 'npm.cmd' @('ci')
Ejecutar $pwa 'npm.cmd' @('test')
$urlPrevia = $env:VITE_API_BASE_URL
try {
    # Compilacion de QA reproducible; no certifica conectividad LAN.
    $env:VITE_API_BASE_URL = 'https://127.0.0.1:28443'
    Ejecutar $pwa 'npm.cmd' @('run','build')
} finally { $env:VITE_API_BASE_URL = $urlPrevia }
Ejecutar $android 'node.exe' @('--test','infra/eft/LocalWifiMdns.test.cjs')

if ($Instrumentadas) {
    $adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
    $devices = @(& $adb devices | Where-Object { $_ -match '^\S+\s+device\s*$' })
    if ($LASTEXITCODE -ne 0 -or $devices.Count -ne 1 -or $devices[0] -notmatch '^emulator-') {
        throw 'Deja un solo emulador autorizado, sin telefonos conectados.'
    }
    Ejecutar $android '.\gradlew.bat' @('--no-daemon','--console=plain','-PQA_APPLICATION_ID_SUFFIX=.qa.equipo',':app:connectedDebugAndroidTest',':app:jacocoAllTestsReport')
} else {
    Write-Warning 'Instrumentadas no ejecutadas: repetir con -Instrumentadas y un emulador activo.'
}
Write-Host 'VERIFICACION AUTOMATIZADA TERMINADA. Revisar XML, JaCoCo y Lint.' -ForegroundColor Green
Write-Host 'Pendientes aparte: MySQL aislado, APK firmado, Wi-Fi fisico y defensa.'
