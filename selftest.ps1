# Granny Launcher - onteszt (Windows PowerShell 5.1+ es PowerShell 7).
#   .\selftest.ps1          - unit tesztek
#   .\selftest.ps1 -Apk     - unit tesztek + lint + debug APK
#
# A szamokat a JUnit XML-bol olvassuk, nem a Gradle kimenetebol: up-to-date
# futasnal a Gradle nem ir tesztszamot, es egy elhasalt forditas utan a
# korabbi zold eredmeny latszana. Ezert a regi eredmenyeket elobb toroljuk.
param([switch]$Apk)

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$results = 'app\build\test-results\testDebugUnitTest'
if (Test-Path $results) { Remove-Item -Recurse -Force $results }

$tasks = @(':app:testDebugUnitTest')
if ($Apk) { $tasks += @(':app:lintDebug', ':app:assembleDebug') }

$log = Join-Path $env:TEMP 'granny-launcher-selftest.log'
& .\gradlew.bat @tasks --console=plain *> $log
$rc = $LASTEXITCODE

$files = Get-ChildItem -Path $results -Filter *.xml -ErrorAction SilentlyContinue
if (-not $files) {
    Write-Host 'HIBA: nincs teszteredmeny - a forditas vagy a tesztfuttatas elhasalt.'
    Get-Content $log -Tail 40
    exit 1
}

$total = 0; $failed = 0; $skipped = 0
foreach ($f in $files) {
    [xml]$x = Get-Content $f.FullName -Encoding UTF8
    $s = $x.testsuite
    $n = [int]$s.tests; $fl = [int]$s.failures + [int]$s.errors; $sk = [int]$s.skipped
    $total += $n; $failed += $fl; $skipped += $sk
    $name = ($s.name -split '\.')[-1]
    '{0,-28} {1}/{2}' -f $name, ($n - $fl - $sk), $n
    foreach ($tc in $s.testcase) {
        foreach ($bad in @($tc.failure) + @($tc.error)) {
            if ($bad) { Write-Host ("BUKOTT: {0}.{1}" -f (($tc.classname -split '\.')[-1]), $tc.name) }
        }
    }
}

Write-Host ''
Write-Host ("Granny Launcher onteszt: {0}/{1}" -f ($total - $failed - $skipped), $total)
if ($Apk -and $rc -eq 0) { Write-Host 'APK: app\build\outputs\apk\debug\app-debug.apk' }
if ($failed -gt 0 -or $rc -ne 0) {
    Write-Host "A teljes naplo: $log"
    exit 1
}
