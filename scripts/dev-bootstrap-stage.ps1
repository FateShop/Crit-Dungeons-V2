param(
    [Parameter(Mandatory=$true)][int]$GamePid,
    [Parameter(Mandatory=$true)][string]$StagedJar,
    [Parameter(Mandatory=$true)][string]$ActiveJar,
    [Parameter(Mandatory=$true)][string]$ExpectedSha256,
    [Parameter(Mandatory=$true)][string]$LogPath
)
# One-time bootstrap for an older running build whose restart helper lacks staged deployment.
# The old restart helper owns normal shutdown and Prism launch; this worker only installs after exit.
$ErrorActionPreference='Stop'
function File-Sha256([string]$Path) {
    $stream=[IO.File]::OpenRead($Path)
    $sha=[Security.Cryptography.SHA256]::Create()
    try {return [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-','')}
    finally {$sha.Dispose();$stream.Dispose()}
}

try {
    $target=[IO.Path]::GetFullPath($ActiveJar)
    if ([IO.Path]::GetFileName($target) -ne 'Untitled-1.0.jar' -or [IO.Path]::GetFileName([IO.Path]::GetDirectoryName($target)) -ne 'mods') { throw 'Unexpected bootstrap target' }
    if ((File-Sha256 $StagedJar) -ine $ExpectedSha256) { throw 'Staged hash mismatch' }
    $game=Get-Process -Id $GamePid -ErrorAction Stop
    if($game.ProcessName -notin @('java','javaw')) {throw 'Not a Java game process'}
    $null=$game.Handle
    [IO.File]::WriteAllText($LogPath,'READY: waiting for normal process exit')
    if(!$game.WaitForExit(120000)){throw 'Game did not exit; no update applied'}
    $instance=[IO.Directory]::GetParent([IO.Directory]::GetParent([IO.Path]::GetDirectoryName($target)).FullName).FullName
    $backups=Join-Path $instance 'addon-backups'
    New-Item -ItemType Directory -Path $backups -Force | Out-Null
    Copy-Item -LiteralPath $target -Destination (Join-Path $backups ('Untitled-before-bootstrap-'+(Get-Date -Format 'yyyyMMdd-HHmmssfff')+'.jar'))
    Copy-Item -LiteralPath $StagedJar -Destination $target -Force
    if((File-Sha256 $target) -ine $ExpectedSha256){throw 'Installed hash mismatch'}
    Add-Content -LiteralPath $LogPath -Value ('INSTALLED after game exit: '+$ExpectedSha256)
} catch {
    Add-Content -LiteralPath $LogPath -Value ('FAILED: '+$_.Exception.Message)
    exit 1
}
