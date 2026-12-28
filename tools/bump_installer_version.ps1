param(
    [Parameter(Mandatory = $true)]
    [string]$RootDir,
    [switch]$CommitState,
    [string]$BuiltVersion = ""
)

$ErrorActionPreference = "Stop"
$gradlePropsPath = Join-Path $RootDir "gradle.properties"
$statePath = Join-Path $RootDir "tools\installer_version.state"
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

if ($CommitState) {
    if ([string]::IsNullOrWhiteSpace($BuiltVersion)) {
        throw "BuiltVersion is required when using -CommitState."
    }
    [System.IO.File]::WriteAllText($statePath, "$BuiltVersion`r`n", $utf8NoBom)
    Write-Output $BuiltVersion
    exit 0
}

# Read current app.version from gradle.properties
if (-not (Test-Path $gradlePropsPath)) {
    throw "gradle.properties not found at $gradlePropsPath"
}

$propsContent = [System.IO.File]::ReadAllText($gradlePropsPath)
$match = [regex]::Match($propsContent, '(?m)^app\.version\s*=\s*([0-9]+)\.([0-9]+)\.([0-9]+)')
if (-not $match.Success) {
    throw "Valid app.version=X.Y.Z not found in gradle.properties"
}

$major = [int]$match.Groups[1].Value
$minor = [int]$match.Groups[2].Value
$patch = [int]$match.Groups[3].Value

# Initial baseline is 2.0.0 if state file does not exist yet
if (-not (Test-Path $statePath)) {
    $newVersion = "2.0.0"
} else {
    $lastBuilt = ([System.IO.File]::ReadAllText($statePath)).Trim()
    $stateMatch = [regex]::Match($lastBuilt, '^([0-9]+)\.([0-9]+)\.([0-9]+)$')
    if ($stateMatch.Success) {
        $major = [int]$stateMatch.Groups[1].Value
        $minor = [int]$stateMatch.Groups[2].Value
        $patch = [int]$stateMatch.Groups[3].Value
    }

    # Increment by +0.2 per installer build; if minor >= 9 (reached/passed 0.9), roll over to (major+1).0.0
    if ($minor -ge 9) {
        $major += 1
        $minor = 0
        $patch = 0
    } else {
        $nextMinor = $minor + 2
        if ($nextMinor -ge 9) {
            $major += 1
            $minor = 0
            $patch = 0
        } else {
            $minor = $nextMinor
            $patch = 0
        }
    }
    $newVersion = "$major.$minor.$patch"
}

# Sync gradle.properties (single source of truth for Gradle, app.properties, Window Title, About Dialog, EXE, Installer)
$updatedProps = [regex]::Replace($propsContent, '(?m)^app\.version\s*=.*$', "app.version=$newVersion")
[System.IO.File]::WriteAllText($gradlePropsPath, $updatedProps, $utf8NoBom)

Write-Output $newVersion
