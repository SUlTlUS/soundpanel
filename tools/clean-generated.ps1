<#
.SYNOPSIS
Remove reproducible build and tool scratch files without touching evidence.
.EXAMPLE
pwsh -File tools/clean-generated.ps1 -WhatIf
.EXAMPLE
pwsh -File tools/clean-generated.ps1
#>
[CmdletBinding(SupportsShouldProcess = $true)]
param([switch]$IncludeGradleCaches)

$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$rootPrefix = $root.TrimEnd([IO.Path]::DirectorySeparatorChar) + [IO.Path]::DirectorySeparatorChar
$targets = @(
    '.tmp', 'build', 'app/build', '.kotlin', '.playwright-cli',
    'systemui-switcher/build', 'systemui-switcher/app/build', 'systemui-switcher/.kotlin',
    'tools/__pycache__', 'nul'
)
if ($IncludeGradleCaches) {
    $targets += '.gradle', 'systemui-switcher/.gradle'
}
$targets += @(Get-ChildItem -LiteralPath (Join-Path $root 'tools') -Filter '*.class' -File |
    ForEach-Object { 'tools/' + $_.Name })

$removedFiles = 0
$removedBytes = 0L
foreach ($relative in $targets) {
    $candidate = if ($IsWindows -and $relative -eq 'nul') {
        # GetFullPath normalizes this reserved name to the device \\.\nul.
        [IO.Path]::Combine($root, 'nul')
    } else { [IO.Path]::GetFullPath([IO.Path]::Combine($root, $relative)) }
    if (-not $candidate.StartsWith($rootPrefix, [StringComparison]::OrdinalIgnoreCase)) {
        throw "Cleanup target escapes repository: $candidate"
    }
    # Windows reserves NUL even when a shell has created a real file with that name.
    $literal = if ($IsWindows -and $relative -eq 'nul') { '\\?\' + $candidate } else { $candidate }
    if (-not (Test-Path -LiteralPath $literal)) { continue }
    $item = Get-Item -LiteralPath $literal -Force
    $ancestors = $item
    while ($null -ne $ancestors -and $ancestors.FullName -ne $root) {
        if ($ancestors.Attributes -band [IO.FileAttributes]::ReparsePoint) {
            throw "Refusing to clean through a link: $($ancestors.FullName)"
        }
        $ancestors = if ($ancestors.PSIsContainer) { $ancestors.Parent } else { $ancestors.Directory }
    }
    $entries = if ($item.PSIsContainer) {
        @(Get-ChildItem -LiteralPath $literal -Recurse -Force)
    } else { @($item) }
    if (@($entries | Where-Object { $_.Attributes -band [IO.FileAttributes]::ReparsePoint }).Count) {
        throw "Refusing to clean a directory containing links: $candidate"
    }
    $tracked = @(& git -C $root ls-files -- $relative)
    if ($LASTEXITCODE -ne 0) { throw 'Cannot check tracked files; cleanup stopped.' }
    if ($tracked.Count) { throw "Cleanup target contains tracked files: $candidate" }
    if ($PSCmdlet.ShouldProcess($candidate, 'Remove generated files')) {
        $files = @($entries | Where-Object { -not $_.PSIsContainer })
        $bytes = ($files | Measure-Object Length -Sum).Sum
        Remove-Item -LiteralPath $literal -Recurse -Force
        $removedFiles += $files.Count
        $removedBytes += $bytes
    }
}
Write-Output ('Removed {0} files ({1:N2} MiB).' -f $removedFiles, ($removedBytes / 1MB))
