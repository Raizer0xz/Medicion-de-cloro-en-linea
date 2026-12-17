@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Start-LocalWifi.ps1" -UseFirewallProxy
if errorlevel 1 pause
