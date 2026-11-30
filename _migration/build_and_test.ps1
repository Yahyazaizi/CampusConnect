# Windows PowerShell 5.1+ / PowerShell 7 : lance les vérifications Gradle + Functions et écrit _migration\build_report.txt
# Usage (depuis n'importe quel dossier) :
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\_migration\build_and_test.ps1
# ETAT : NON TESTE sur Windows par l'auteur (aucune machine Windows/Android SDK disponible). Un build_report.txt réel fait foi.
# Prérequis : JDK 17+, Android SDK (local.properties : sdk.dir=C:\\Users\\...\\Android\\Sdk, ou variable ANDROID_HOME), Node 22 pour functions.
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$report  = Join-Path $root '_migration\build_report.txt'
$logDir  = Join-Path $root '_migration\logs'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$utf8 = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($report, "Rapport généré le $(Get-Date -Format s) sur $env:COMPUTERNAME`r`n", $utf8)
function Log([string]$text) { [System.IO.File]::AppendAllText($report, $text + "`r`n", $utf8); Write-Host $text }
$summary = New-Object System.Collections.ArrayList

# Exécute un programme natif ; stdout+stderr -> journal complet par étape ; code de sortie réel conservé.
function Step([string]$name, [string]$exe, [string[]]$arguments, [string]$workDir = $root, [int]$tail = 60) {
    Log "`r`n### $name"
    $safe = ($name -replace '[^A-Za-z0-9_.-]', '_')
    $logFile = Join-Path $logDir "$safe.log"
    Push-Location $workDir
    $code = -1
    try {
        if (-not (Get-Command $exe -ErrorAction SilentlyContinue) -and -not (Test-Path $exe)) {
            "Commande introuvable : $exe" | Out-File -FilePath $logFile -Encoding utf8
        } else {
            & $exe @arguments *>&1 | ForEach-Object { "$_" } | Out-File -FilePath $logFile -Encoding utf8
            $code = $LASTEXITCODE
        }
    } catch { "EXCEPTION: $_" | Out-File -FilePath $logFile -Append -Encoding utf8 }
    Pop-Location
    Get-Content $logFile -Tail $tail | ForEach-Object { Log $_ }
    Log "EXIT=$code  (journal complet : $logFile)"
    [void]$summary.Add([pscustomobject]@{ Etape = $name; Code = $code; Resultat = $(if ($code -eq 0) { 'OK' } else { 'ECHEC' }) })
}

Step 'java -version' 'java' @('-version')
# Détection SDK (information seulement)
$sdk = $env:ANDROID_HOME; if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
$lp = Join-Path $root 'local.properties'
if (Test-Path $lp) { Log "local.properties : $((Get-Content $lp) -join ' | ')" }
Log "ANDROID_HOME/ANDROID_SDK_ROOT = $sdk"
if (-not $sdk -and -not (Test-Path $lp)) { Log "ATTENTION : aucun SDK Android déclaré (ANDROID_HOME ou local.properties). Gradle échouera." }
if (-not (Test-Path (Join-Path $root 'app\google-services.json'))) { Log "ATTENTION : app\google-services.json absent -> le plugin google-services échouera (fichier à fournir, jamais versionné)." }

$gradlew = Join-Path $root 'gradlew.bat'
Step 'gradlew --version'      $gradlew @('--version')
Step 'assembleDebug'          $gradlew @('assembleDebug', '--stacktrace')
Step 'testDebugUnitTest'      $gradlew @('testDebugUnitTest', '--stacktrace')
Step 'lintDebug'              $gradlew @('lintDebug')
Step 'assembleRelease (R8)'   $gradlew @('assembleRelease')   # sans keystore.properties l'APK release est produit NON SIGNÉ (voir app\build.gradle.kts)

# npm.cmd (et non npm.ps1) : évite le blocage de la politique d'exécution PowerShell
Step 'functions: npm install' 'npm.cmd' @('install', '--no-audit', '--no-fund') (Join-Path $root 'functions') 30
Step 'functions: npm test'    'npm.cmd' @('test')                                  (Join-Path $root 'functions') 40

Log "`r`n### RÉSUMÉ"
Log (($summary | Format-Table -AutoSize | Out-String).TrimEnd())
Log "APK debug : app\build\outputs\apk\debug\app-debug.apk"
Log "Rapports : app\build\reports\tests\testDebugUnitTest\index.html ; app\build\reports\lint-results-debug.html"
if (($summary | Where-Object { $_.Code -ne 0 }).Count -gt 0) { exit 1 } else { exit 0 }
