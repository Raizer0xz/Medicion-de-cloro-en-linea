[CmdletBinding()]
param([switch]$SoloUnitarias)

$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $reporte = if ($SoloUnitarias) { 'jacocoDebugUnitTestReport' } else { 'jacocoAllTestsReport' }
    & .\gradlew.bat '-PQA_APPLICATION_ID_SUFFIX=.qa.originalpc' --console=plain --max-workers=4 `
        ":app:$reporte" :app:jacocoDomainRulesReport :app:jacocoDomainRulesVerification
    if ($LASTEXITCODE -ne 0) { throw 'Gradle no completo las pruebas o la verificacion de dominio.' }

    $directorio = "app/build/reports/jacoco/$reporte"
    $informe = ([xml](Get-Content "$directorio/$reporte.xml" -Raw -Encoding UTF8)).report
    $lineas = $informe.counter | Where-Object type -eq 'LINE'
    $cubiertas = [int]$lineas.covered
    $total = $cubiertas + [int]$lineas.missed
    if (!$total) { throw 'No hay lineas en el informe de JaCoCo.' }
    Write-Host ("{0}: {1}/{2} lineas ({3:P2})" -f $reporte, $cubiertas, $total, ($cubiertas / $total))
    Write-Host "HTML: $directorio/html/index.html"
    if (!$SoloUnitarias) {
        $archivos = Get-ChildItem 'app/build/outputs/code_coverage/debugAndroidTest/connected' -Filter '*.ec' -Recurse
        if (!($archivos | Where-Object Length -gt 0)) { throw 'Sin datos del dispositivo Android.' }
        if ($cubiertas * 100 -lt $total * 80) { throw 'Cobertura global inferior al 80 %.' }
    }
} finally {
    Pop-Location
}
