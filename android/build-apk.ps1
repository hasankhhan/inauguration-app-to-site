param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^https://')]
    [string]$WebsiteUrl,

    [string]$LaunchApiToken = ""
)

$ErrorActionPreference = "Stop"
$projectDirectory = Split-Path -Parent $MyInvocation.MyCommand.Path
$gradleWrapper = Join-Path $projectDirectory "gradlew.bat"

Push-Location $projectDirectory
try {
    & $gradleWrapper clean assembleDebug `
        "-PLAUNCH_WEBSITE_URL=$WebsiteUrl" `
        "-PLAUNCH_API_TOKEN=$LaunchApiToken"
    if ($LASTEXITCODE -ne 0) {
        throw "The Android build failed with exit code $LASTEXITCODE."
    }

    $apk = Join-Path $projectDirectory "app\build\outputs\apk\debug\app-debug.apk"
    Write-Host "APK ready: $apk"
}
finally {
    Pop-Location
}
