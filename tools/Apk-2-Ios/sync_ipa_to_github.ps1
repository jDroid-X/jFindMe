<#
.SYNOPSIS
  jDroid-X-Apk2Ios — Automated IPA Artifact Downloader & GitHub Release Sync
  1. Fetches latest successful `ios-build.yml` artifact from https://github.com/jDroid-X/jFindMe
  2. Extracts the `.ipa` into: C:\Users\jiten\jAnitGravity\jFindMe\apk\GitHub\jButterFly_iOS\jButterFly.ipa
  3. Optionally commits & pushes to https://github.com/jDroid-X/jButterfly.git (main)

.USAGE
  .\sync_ipa_to_github.ps1            # Download & extract locally only
  .\sync_ipa_to_github.ps1 -Push      # Download, extract, commit & push to jButterfly (main)
  Optional: set $env:GITHUB_TOKEN if your repo requires authentication for artifact download.
#>
param(
  [string]$SourceRepo = "jDroid-X/jFindMe",
  [string]$WorkflowFile = "ios-build.yml",
  [string]$TargetDir = "C:\Users\jiten\jAnitGravity\jFindMe\apk\GitHub\jButterFly_iOS",
  [string]$TargetIpaName = "jButterFly.ipa",
  [switch]$StageOnly,
  [switch]$TriggerCI,
  [switch]$Push
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")

function Get-GitHubToken {
  if (-not [string]::IsNullOrWhiteSpace($env:GITHUB_TOKEN)) {
    return $env:GITHUB_TOKEN.Trim()
  }
  try {
    $credInput = "protocol=https`nhost=github.com`n`n"
    $credOut = $credInput | git credential fill 2>$null
    $pwLine = $credOut | Where-Object { $_ -like "password=*" } | Select-Object -First 1
    if ($pwLine) {
      return $pwLine.Substring("password=".Length).Trim()
    }
  } catch { }
  return $null
}

$token = Get-GitHubToken
$headers = @{
  "Accept" = "application/vnd.github+json"
  "User-Agent" = "jDroid-X-Apk2Ios-Sync"
  "X-GitHub-Api-Version" = "2022-11-28"
}
if ($token) {
  $headers["Authorization"] = "Bearer $token"
} else {
  Write-Warning "No GITHUB_TOKEN found (and git credential manager returned none). GitHub requires auth to download Actions artifacts."
}

if ($TriggerCI) {
  if (-not $token) { throw "Cannot trigger CI workflow_dispatch without GITHUB_TOKEN or git credential." }
  Write-Host "[0/5] Triggering $WorkflowFile on $SourceRepo (main)..." -ForegroundColor Cyan
  $dispatchUrl = "https://api.github.com/repos/$SourceRepo/actions/workflows/$WorkflowFile/dispatches"
  Invoke-RestMethod -Uri $dispatchUrl -Headers $headers -Method Post -Body '{"ref":"main"}' -ContentType "application/json" | Out-Null
  Start-Sleep -Seconds 6
  for ($attempt = 1; $attempt -le 24; $attempt++) {
    $pollUrl = "https://api.github.com/repos/$SourceRepo/actions/workflows/$WorkflowFile/runs?event=workflow_dispatch&per_page=1"
    $pollResp = Invoke-RestMethod -Uri $pollUrl -Headers $headers -Method Get
    $r = $pollResp.workflow_runs | Select-Object -First 1
    if ($r -and $r.status -eq "completed") {
      if ($r.conclusion -ne "success") { throw "CI Run #$($r.run_number) finished with conclusion: $($r.conclusion)" }
      Write-Host "      CI Run #$($r.run_number) completed successfully." -ForegroundColor Green
      break
    }
    Write-Host "      Waiting for macOS CI Run... ($attempt/24)" -ForegroundColor Yellow
    Start-Sleep -Seconds 5
  }
}

Write-Host "[1/5] Querying latest successful run of $WorkflowFile in $SourceRepo..." -ForegroundColor Cyan
$runsUrl = "https://api.github.com/repos/$SourceRepo/actions/workflows/$WorkflowFile/runs?status=success&per_page=1"
$runsResp = Invoke-RestMethod -Uri $runsUrl -Headers $headers -Method Get
if (-not $runsResp.workflow_runs -or $runsResp.workflow_runs.Count -eq 0) {
  throw "No successful workflow runs found for $WorkflowFile in $SourceRepo."
}
$latestRun = $runsResp.workflow_runs[0]
Write-Host "      Found Run #$($latestRun.run_number) (commit $($latestRun.head_sha.Substring(0,7)), $($latestRun.updated_at))" -ForegroundColor Green

Write-Host "[2/5] Listing artifacts for Run #$($latestRun.run_number)..." -ForegroundColor Cyan
$artsResp = Invoke-RestMethod -Uri $latestRun.artifacts_url -Headers $headers -Method Get
$artifact = $artsResp.artifacts | Where-Object { -not $_.expired -and $_.name -like "*ios*" } | Select-Object -First 1
if (-not $artifact) {
  throw "No unexpired iOS artifact found on Run #$($latestRun.run_number)."
}
Write-Host "      Artifact: $($artifact.name) ($([math]::Round($artifact.size_in_bytes / 1KB, 1)) KB)" -ForegroundColor Green

Write-Host "[3/5] Downloading artifact ZIP..." -ForegroundColor Cyan
$tmpZip = Join-Path $env:TEMP "$($artifact.name)-$($latestRun.run_number).zip"
$tmpExtract = Join-Path $env:TEMP "jbf-ipa-extract-$($latestRun.run_number)"
if (Test-Path $tmpZip) { Remove-Item $tmpZip -Force }
if (Test-Path $tmpExtract) { Remove-Item $tmpExtract -Recurse -Force }
Invoke-WebRequest -Uri $artifact.archive_download_url -Headers $headers -OutFile $tmpZip -MaximumRedirection 5

Write-Host "[4/5] Extracting .ipa to $TargetDir\$TargetIpaName..." -ForegroundColor Cyan
Expand-Archive -Path $tmpZip -DestinationPath $tmpExtract -Force
$ipaFile = Get-ChildItem -Path $tmpExtract -Recurse -Filter "*.ipa" | Select-Object -First 1
if (-not $ipaFile) {
  throw "No .ipa file found inside downloaded artifact archive ($tmpZip)."
}
New-Item -ItemType Directory -Force -Path $TargetDir | Out-Null
$destPath = Join-Path $TargetDir $TargetIpaName
Copy-Item -Path $ipaFile.FullName -Destination $destPath -Force
$localReleaseIpaDir = Join-Path $RepoRoot "jButterFly_iOS\release"
New-Item -ItemType Directory -Force -Path $localReleaseIpaDir | Out-Null
Copy-Item -Path $ipaFile.FullName -Destination (Join-Path $localReleaseIpaDir $TargetIpaName) -Force
$sizeMb = [math]::Round((Get-Item $destPath).Length / 1MB, 2)
Write-Host "      Saved: $destPath ($sizeMb MB, from $($ipaFile.Name))" -ForegroundColor Green

# Cleanup temp files
Remove-Item $tmpZip -Force -ErrorAction SilentlyContinue
Remove-Item $tmpExtract -Recurse -Force -ErrorAction SilentlyContinue

if ($StageOnly) {
  Write-Host "[5/5] Staged refreshed .ipa to $destPath for sync_service.py incremental pipeline." -ForegroundColor Green
} elseif ($Push) {
  Write-Host "[5/5] Pushing jButterFly_iOS to jDroid-X/jButterfly (main)..." -ForegroundColor Cyan
  $verProps = Join-Path $RepoRoot "version.properties"
  $vCode = if (Test-Path $verProps) { (Select-String -Path $verProps -Pattern "^VERSION_CODE=(\d+)" | ForEach-Object { $_.Matches.Groups[1].Value }) } else { $null }
  $vMaj = if (Test-Path $verProps) { (Select-String -Path $verProps -Pattern "^VERSION_MAJOR=(\d+)" | ForEach-Object { $_.Matches.Groups[1].Value }) } else { "1" }
  $vMin = if (Test-Path $verProps) { (Select-String -Path $verProps -Pattern "^VERSION_MINOR=(\d+)" | ForEach-Object { $_.Matches.Groups[1].Value }) } else { "0" }
  $vPat = if (Test-Path $verProps) { (Select-String -Path $verProps -Pattern "^VERSION_PATCH=(\d+)" | ForEach-Object { $_.Matches.Groups[1].Value }) } else { "0" }
  $vStr = "$vMaj.$vMin.$vPat"
  if ($vCode) {
    $verIpaName = "jButterFly_V$vCode.ipa"
    Get-ChildItem -Path $TargetDir -Filter "jButterFly_V*.ipa" -ErrorAction SilentlyContinue | Where-Object { $_.Name -ne $verIpaName } | Remove-Item -Force -ErrorAction SilentlyContinue
    Copy-Item -Path $destPath -Destination (Join-Path $TargetDir $verIpaName) -Force
    $plistPath = Join-Path $TargetDir "manifest.plist"
    if (Test-Path $plistPath) {
      $plistRaw = Get-Content -Path $plistPath -Raw
      $plistRaw = [regex]::Replace($plistRaw, "(<key>bundle-version</key>\s*<string>)[^<]*(</string>)", "`${1}$vStr`${2}")
      $plistRaw = [regex]::Replace($plistRaw, "(<key>title</key>\s*<string>)[^<]*(</string>)", "`${1}jButterFly v$vStr (Build $vCode)`${2}")
      Set-Content -Path $plistPath -Value $plistRaw -NoNewline
    }
  }
  $publishRepo = Split-Path $TargetDir -Parent
  Push-Location $publishRepo
  try {
    git add "jButterFly_iOS/"
    $diffCheck = git diff --cached --name-only
    if (-not $diffCheck) {
      Write-Host "      No changes to commit — jButterFly_iOS is already up to date on GitHub." -ForegroundColor Yellow
    } else {
      git commit -m "chore(ios): sync $($ipaFile.Name) -> jButterFly_iOS/$TargetIpaName"
      git push origin main
      Write-Host "      Pushed to https://github.com/jDroid-X/jButterfly/tree/main/jButterFly_iOS" -ForegroundColor Green
    }
  } finally {
    Pop-Location
  }
} else {
  Write-Host "[5/5] Local sync complete. Run with -Push to upload to https://github.com/jDroid-X/jButterfly/tree/main/jButterFly_iOS" -ForegroundColor Yellow
}
