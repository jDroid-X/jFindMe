@echo off
REM One-Click Sync: Download latest built .ipa from jDroid-X/jFindMe Actions
REM   -> Save to apk\GitHub\jButterFly_iOS\jButterFly.ipa
REM   -> Push to https://github.com/jDroid-X/jButterfly/tree/main/jButterFly_iOS
powershell -ExecutionPolicy Bypass -File "%~dp0sync_ipa_to_github.ps1" -Push
pause
