param(
    [Parameter(Mandatory=$true)][int]$GamePid,
    [Parameter(Mandatory=$true)][string]$PrismPath,
    [Parameter(Mandatory=$true)][string]$DataRoot,
    [Parameter(Mandatory=$true)][string]$InstanceId,
    [Parameter(Mandatory=$true)][string]$LogPath,
    [Parameter(Mandatory=$true)][string]$ReadyPath,
    [Parameter(Mandatory=$true)][string]$GoPath,
    [string]$StagedJar,
    [string]$ActiveJar,
    [string]$ExpectedSha256,
    [switch]$Hypixel,
    [switch]$RestartLauncher,
    [switch]$ValidateOnly
)
$ErrorActionPreference = 'Stop'
function File-Sha256([string]$Path) {
    $stream=[IO.File]::OpenRead($Path)
    $sha=[Security.Cryptography.SHA256]::Create()
    try {return [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-','')}
    finally {$sha.Dispose();$stream.Dispose()}
}

function Log([string]$Message) { Add-Content -LiteralPath $LogPath -Value ((Get-Date -Format o) + ' ' + $Message) }
try {
    if ($GamePid -le 0 -or $InstanceId -notmatch '^[A-Za-z0-9._-]+$') { throw 'Invalid restart identity' }
    if ([IO.Path]::GetFileName($PrismPath) -ine 'prismlauncher.exe' -or !(Test-Path -LiteralPath $PrismPath -PathType Leaf)) { throw 'Prism executable missing' }
    $root = [IO.Path]::GetFullPath($DataRoot)
    $instance = Join-Path (Join-Path $root 'instances') $InstanceId
    if (!(Test-Path -LiteralPath (Join-Path $instance 'instance.cfg') -PathType Leaf)) { throw 'Prism instance.cfg missing' }
    if (Test-Path -LiteralPath $GoPath) { throw 'Restart handshake is not fresh' }
    if ($StagedJar) {
        if (!$ActiveJar -or $ExpectedSha256 -notmatch '^[a-fA-F0-9]{64}$') { throw 'Incomplete staged update identity' }
        $mods = [IO.Path]::GetFullPath((Join-Path (Join-Path $instance 'minecraft') 'mods'))
        $active = [IO.Path]::GetFullPath($ActiveJar)
        if ([IO.Path]::GetDirectoryName($active) -ine $mods -or [IO.Path]::GetExtension($active) -ine '.jar') { throw 'Update target is outside this instance mods folder' }
        if ((File-Sha256 $StagedJar) -ine $ExpectedSha256) { throw 'Staged JAR checksum mismatch' }
    }
    Log "Validated Prism instance $InstanceId; game PID $GamePid; join Hypixel=$Hypixel"
    if ($ValidateOnly) { Log 'VALIDATION_OK (no shutdown or launch performed)'; exit 0 }
    $game = Get-Process -Id $GamePid -ErrorAction Stop
    if ($game.ProcessName -notin @('java','javaw')) { throw 'Target process is not Minecraft Java' }
    # Hold this process object so PID reuse cannot turn it into a different target.
    $null = $game.Handle
    if ($RestartLauncher) {
        $ancestorId = $GamePid
        $oldLauncher = $null
        for ($depth = 0; $depth -lt 8; $depth++) {
            $ancestor = Get-CimInstance Win32_Process -Filter "ProcessId=$ancestorId"
            if (!$ancestor -or !$ancestor.ParentProcessId) { break }
            $ancestorId = $ancestor.ParentProcessId
            $candidate = Get-Process -Id $ancestorId -ErrorAction SilentlyContinue
            if ($candidate -and $candidate.Path -ieq $PrismPath) {
                $null = $candidate.Handle
                $oldLauncher = $candidate
                break
            }
        }
        if (!$oldLauncher -and (Get-Process prismlauncher -ErrorAction SilentlyContinue | Where-Object Path -eq $PrismPath)) {
            throw 'Cannot identify the Prism process that launched this game'
        }
    }
    [IO.File]::WriteAllText($ReadyPath, 'READY')
    $deadline = [DateTime]::UtcNow.AddSeconds(30)
    while (!(Test-Path -LiteralPath $GoPath)) {
        if ([DateTime]::UtcNow -ge $deadline) { throw 'No shutdown authorization from the mod; restart canceled' }
        Start-Sleep -Milliseconds 100
    }
    Log 'Waiting for normal Minecraft shutdown; no force kill'
    if (!$game.WaitForExit(120000)) { throw 'Minecraft did not exit within 120 seconds; no second instance launched' }
    if ($RestartLauncher -and $oldLauncher -and !$oldLauncher.HasExited) {
        $oldLauncher.Refresh()
        $null = $oldLauncher.CloseMainWindow()
        if (!$oldLauncher.WaitForExit(10000)) {
            $oldLauncher.Kill()
            if (!$oldLauncher.WaitForExit(10000)) { throw 'Prism did not exit' }
        }
        Log "PRISM_EXITED pid=$($oldLauncher.Id)"
    }
    if ($StagedJar) {
        $backupDirectory = Join-Path $instance 'addon-backups'
        New-Item -ItemType Directory -Path $backupDirectory -Force | Out-Null
        if (Test-Path -LiteralPath $active) {
            Copy-Item -LiteralPath $active -Destination (Join-Path $backupDirectory ('Untitled-before-dev-update-' + (Get-Date -Format 'yyyyMMdd-HHmmssfff') + '.jar'))
        }
        Copy-Item -LiteralPath $StagedJar -Destination $active -Force
        if ((File-Sha256 $active) -ine $ExpectedSha256) { throw 'Installed JAR checksum mismatch; launcher not started' }
        Log ('STAGED_UPDATE_INSTALLED sha256=' + $ExpectedSha256)
    }
    Start-Sleep -Milliseconds 1500
    # ProcessStartInfo avoids a shell; quote the data path, including any trailing backslashes.
    $quotedRoot = '"' + ($root -replace '(\\+)$', '$1$1') + '"'
    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = $PrismPath
    $start.Arguments = '--dir ' + $quotedRoot + ' --launch ' + $InstanceId
    if ($Hypixel) { $start.Arguments += ' --server mc.hypixel.net' }
    $start.WorkingDirectory = Split-Path -LiteralPath $PrismPath
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    $launcher = [Diagnostics.Process]::Start($start)
    Log "LAUNCH_SUBMITTED instance=$InstanceId launcherPID=$($launcher.Id) (not proof of game startup or server connection)"
} catch {
    Log ('FAILED: ' + $_.Exception.Message)
    exit 1
}
