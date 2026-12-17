@echo off
rem Puts the TV back to how it was (stock home screen, hidden apps back) and removes Sakina TV.
set /p IP=TV IP address, for example 192.168.1.50:
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0uninstall.ps1" -TvHost %IP%
if errorlevel 1 (echo Restore did not finish, read the message above.) else (echo Done: the TV is back to normal.)
pause
