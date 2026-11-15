param(
    [ValidateSet('loadout-observation', 'map-selection', 'popup-escape', 'gui-escape')][string]$Purpose = 'loadout-observation',
    [string]$JdkHome = "$env:APPDATA\PrismLauncher\java\java-runtime-epsilon",
    [string]$DependencyPath = "$env:APPDATA\PrismLauncher\instances\26.2\minecraft\mods\NoammAddons-1.3.5-26.2-cheat.jar"
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$previousJava = $env:JAVA_HOME
Push-Location $repo
try {
    $javaVersion = (& (Join-Path $JdkHome 'bin\java.exe') --version | Out-String)
    if ($LASTEXITCODE -ne 0 -or $javaVersion -notmatch '(?m)^(openjdk|java) 25[.\s]') { throw 'JDK 25 is required.' }
    $expectedDependency = '6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD'
    if ((Get-FileHash -LiteralPath $DependencyPath -Algorithm SHA256).Hash -ne $expectedDependency) { throw 'Exact Noamm 1.3.5 cheat dependency mismatch.' }
    # A development artifact must be attributable to committed executable source.
    $sourceChanges = @(git status --porcelain -- src build.gradle.kts settings.gradle.kts stonecutter.gradle.kts gradle.properties versions gradle scripts docs/phase2-loadout-test-instructions.md docs/phase2-map-selection-retest.md docs/phase2-popup-escape-retest.md docs/phase2-gui-escape-retest.md)
    if ($LASTEXITCODE -ne 0 -or $sourceChanges.Count -gt 0) { throw 'Commit executable source/build scripts before packaging; planning-only edits may remain.' }
    $sourceCommit = (git rev-parse HEAD).Trim()
    if ($LASTEXITCODE -ne 0) { throw 'Cannot identify source commit.' }
    $shortCommit = $sourceCommit.Substring(0, 12)
    $testVersion = "0.1.1-dev.$Purpose+g$shortCommit"
    $env:JAVA_HOME = $JdkHome
    & .\gradlew.bat :26.2:controlTest --args=input "-Pmod_version=$testVersion"
    if ($LASTEXITCODE -ne 0) { throw 'Native-input source/stop regression verification failed.' }
    & .\gradlew.bat :26.2:controlTest --args=map-layout "-Pmod_version=$testVersion"
    if ($LASTEXITCODE -ne 0) { throw 'Map layout/selection verification failed.' }
    & .\gradlew.bat :26.2:controlTest --args=travel-loadout "-Pmod_version=$testVersion"
    if ($LASTEXITCODE -ne 0) { throw 'Loadout collector verification failed.' }
    & .\gradlew.bat :26.2:controlTest --args=travel-request "-Pmod_version=$testVersion"
    if ($LASTEXITCODE -ne 0) { throw 'Travel-request verification failed.' }
    & .\gradlew.bat :26.2:controlTest :26.2:build :26.2:verifyControlFixtureIsolation "-Pmod_version=$testVersion"
    if ($LASTEXITCODE -ne 0) { throw '26.2 build/regression/isolation verification failed.' }
    $artifact = Join-Path $repo "build\libs\Crit Addons-$testVersion-26.2-cheat.jar"
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [IO.Compression.ZipFile]::OpenRead($artifact)
    try {
        $reader = [IO.StreamReader]::new($archive.GetEntry('fabric.mod.json').Open())
        try { $metadata = $reader.ReadToEnd() | ConvertFrom-Json } finally { $reader.Dispose() }
        if ($metadata.version -ne $testVersion -or $metadata.depends.minecraft -ne '26.2' -or $metadata.depends.noammaddons -ne '1.3.5') { throw 'Artifact metadata mismatch.' }
        if (@($archive.Entries | Where-Object { $_.FullName -match '/dev/|Fixture' }).Count -gt 0) { throw 'Development fixture leaked into observation artifact.' }
    } finally { $archive.Dispose() }
    $bundle = Join-Path $repo "build\$Purpose\$shortCommit"
    New-Item -ItemType Directory -Force -Path $bundle | Out-Null
    $packagedJar = Join-Path $bundle (Split-Path $artifact -Leaf)
    Copy-Item -LiteralPath $artifact -Destination $packagedJar
    $manualGuide = switch ($Purpose) {
        'gui-escape' { 'docs\phase2-gui-escape-retest.md' }
        'popup-escape' { 'docs\phase2-popup-escape-retest.md' }
        'map-selection' { 'docs\phase2-map-selection-retest.md' }
        default { 'docs\phase2-loadout-test-instructions.md' }
    }
    Copy-Item -LiteralPath (Join-Path $repo $manualGuide) -Destination (Join-Path $bundle 'MANUAL-TEST.md')
    & git archive --format=zip "--output=$bundle\source.zip" HEAD
    if ($LASTEXITCODE -ne 0) { throw 'Source archive failed.' }
    $manifest = [ordered]@{
        purpose = "$Purpose development acceptance candidate; incomplete Phase 2, not a release or live PASS"
        sourceCommit = $sourceCommit
        version = $testVersion
        minecraft = '26.2'
        noamm = '1.3.5 cheat'
        dependencySha256 = $expectedDependency
        artifact = Split-Path $packagedJar -Leaf
        artifactSha256 = (Get-FileHash -LiteralPath $packagedJar -Algorithm SHA256).Hash
        sourceArchiveSha256 = (Get-FileHash -LiteralPath (Join-Path $bundle 'source.zip') -Algorithm SHA256).Hash
        instructionsSha256 = (Get-FileHash -LiteralPath (Join-Path $bundle 'MANUAL-TEST.md') -Algorithm SHA256).Hash
        builtUtc = [DateTime]::UtcNow.ToString('o')
        checks = @('input', 'map-layout', 'travel-loadout', 'travel-request', 'Phase 1 all regression', '26.2 build', 'control fixture isolation', 'Fabric metadata')
        liveTests = 'Not performed; no installation or game launch performed by this script'
    }
    $manifest | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $bundle 'manifest.json') -Encoding UTF8
    Write-Host "Observation bundle: $bundle"
    Write-Host "JAR SHA256: $($manifest.artifactSha256)"
} finally {
    $env:JAVA_HOME = $previousJava
    Pop-Location
}
