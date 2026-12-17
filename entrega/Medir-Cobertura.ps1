$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $out = Join-Path $PWD 'build/cobertura'
    New-Item -ItemType Directory -Force $out | Out-Null
    function Obtener-Jacoco($modulo, $tipo, $hash) {
        $archivo = "org.jacoco.$modulo-0.8.14-$tipo.jar"
        $destino = Join-Path $out $archivo
        if (!(Test-Path $destino)) {
            Invoke-WebRequest "https://repo.maven.apache.org/maven2/org/jacoco/org.jacoco.$modulo/0.8.14/$archivo" -OutFile $destino
        }
        if ((Get-FileHash $destino).Hash -ne $hash) { throw "Hash incorrecto de $archivo" }
        return $destino.Replace('\','/')
    }
    $agent = Obtener-Jacoco agent runtime 3FB76EEA65F81BD9415202BAB34B6571728841DFF1AB8E6BBE81ADC2E299FACE
    $cli = Obtener-Jacoco cli nodeps 811C7F8C6B358C5D68A8973CFA867F6892BE7A671B697A4B13C4B447E6DAF75C
    $exec = "$out/resultados.exec".Replace('\','/')
    $init = Join-Path $out 'medir.gradle'
    $arg = "-javaagent:${agent}=destfile=$exec,append=false,includes=com.example.medicindecloroenlnea.*"
    $arg = $arg.Replace("'","\'")
    [IO.File]::WriteAllText($init, "allprojects { tasks.withType(org.gradle.api.tasks.testing.Test).configureEach { jvmArgs '$arg'; outputs.upToDateWhen { false } } }")
    & .\gradlew.bat -I $init :app:testDebugUnitTest
    if ($LASTEXITCODE) { throw 'Fallaron las pruebas' }
    $classes = 'app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes'
    & java -jar $cli report $exec --classfiles $classes --sourcefiles app/src/main/java --html "$out/html" --xml "$out/informe.xml"
    if ($LASTEXITCODE) { throw 'Fallo JaCoCo' }
    $report = ([xml](Get-Content "$out/informe.xml" -Raw)).report
    $domain = $report.package | Where-Object name -eq 'com/example/medicindecloroenlnea/domain/model'
    $lines = $domain.counter | Where-Object type -eq LINE
    $total = [int]$lines.covered + [int]$lines.missed
    if (!$total) { throw 'Sin datos de dominio' }
    Write-Host "Dominio: $($lines.covered)/$total. Informe completo: $out/html/index.html"
    if ([int]$lines.covered / $total -lt 0.80) { throw 'Dominio por debajo del 80%' }
} finally { Pop-Location }
