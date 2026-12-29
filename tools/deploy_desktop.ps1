# Pushes a shadow jar into the desktop test instance's mods folder.
# Removes stale skyblocktileman-*.jar copies first: a leftover older version
# causes a duplicate-mod crash on launch (see AGENTS.md).
param(
    [Parameter(Mandatory = $true)][string]$JarPath,
    [string]$ModsDir = "$env:APPDATA\PrismLauncher\instances\Tileman Test\.minecraft\mods"
)

if (-not (Test-Path $JarPath)) {
    throw "jar not found: $JarPath"
}

New-Item -ItemType Directory -Force $ModsDir | Out-Null
Get-ChildItem $ModsDir -Filter 'skyblocktileman-*.jar' -ErrorAction SilentlyContinue |
    Remove-Item -Force
Copy-Item -Force $JarPath $ModsDir

Get-ChildItem $ModsDir -Filter 'skyblocktileman-*.jar' |
    Select-Object Name, Length, LastWriteTime | Format-Table -AutoSize
