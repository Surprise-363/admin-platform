@echo off
setlocal
cd /d "%~dp0frontend"
if not exist node_modules (
  echo Installing frontend dependencies...
  npm install --registry=https://registry.npmmirror.com
)
echo Starting frontend dev server at http://127.0.0.1:5173 ...
npm run dev
pause