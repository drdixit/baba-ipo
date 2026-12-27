# Publishes the version in app/build.gradle.kts to GitHub. Phones then update themselves.
# Before running: raise versionCode and versionName, commit and push.
#   .\release.ps1 -Check   builds and checks everything, publishes nothing
#   .\release.ps1          publishes
param([switch]$Check)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Assert-That($ok, $message) { if (-not $ok) { Write-Host "Stopped: $message" -ForegroundColor Red; exit 1 } }

$version = [regex]::Match((Get-Content app/build.gradle.kts -Raw), 'versionName = "([\d.]+)"').Groups[1].Value
Assert-That $version 'no versionName in app/build.gradle.kts'
Assert-That (-not (git ls-files | Select-String 'google-services|\.jks|signing\.properties')) 'a secret file is in git'
Assert-That (Test-Path app/google-services.json) 'app/google-services.json is missing, so the app could not load IPOs'
if (-not $Check) {
    git fetch -q origin main --tags
    Assert-That (-not (git status --porcelain --untracked-files=no)) 'commit your changes first'
    Assert-That ((git rev-parse HEAD) -eq (git rev-parse origin/main)) 'push main first'
    Assert-That (-not (git tag -l "v$version")) "v$version is already released. Raise versionCode and versionName"
}

.\gradlew.bat testDebugUnitTest assembleRelease --console=plain -q
Assert-That ($LASTEXITCODE -eq 0) 'the build or a test failed'

# Phones refuse an update signed with any other key.
$sdk = [regex]::Match((Get-Content local.properties -Raw), 'sdk\.dir=(.+)').Groups[1].Value.Trim().Replace('\:', ':').Replace('\\', '\')
$signer = Get-ChildItem "$sdk/build-tools" | Sort-Object { [version]($_.Name -replace '[^\d.].*') } | Select-Object -Last 1
$cert = & "$($signer.FullName)/apksigner.bat" verify --print-certs app/build/outputs/apk/release/app-release.apk
Assert-That ($cert -match '3d1e367f0f0bebd020268d1ba3d65724a9a6b5f42c1fd22383e35cad9de0f553') 'the app is not signed with the BABA IPO key'

$apk = 'app/build/outputs/baba-ipo.apk'
Copy-Item app/build/outputs/apk/release/app-release.apk $apk -Force
Write-Host "BABA IPO $version is ready: $apk"
if ($Check) { exit 0 }
gh release create "v$version" $apk --target main --title "BABA IPO $version" --generate-notes
Assert-That ($LASTEXITCODE -eq 0) 'GitHub did not accept the release'
