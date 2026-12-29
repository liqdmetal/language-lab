@echo off
setlocal
cd /d "%~dp0"
where uv >nul 2>&1
if errorlevel 1 (
    echo Install uv from https://docs.astral.sh/uv/ and try again.
    pause
    exit /b 1
)
echo Keep this window open while using Workbook Assistant. Press Ctrl+C to stop.
uv run --no-project --python 3.12 --with-requirements requirements.txt python app.py
if errorlevel 1 pause
