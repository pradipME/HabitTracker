# Starts the local HabitFlow stack: a throwaway MySQL 8 instance on port 3307,
# the Spring Boot backend on port 8080, and the Vite dev server on port 5173.
# Safe to re-run: services that are already listening are left alone.

$ErrorActionPreference = 'Stop'

$root      = Split-Path -Parent $PSScriptRoot
$backend   = Join-Path $root 'backend'
$frontend  = Join-Path $root 'frontend'
$envFile   = Join-Path $root '.env'
$mysqlBase = 'C:\Program Files\MySQL\MySQL Server 8.0'
$stateDir  = Join-Path $env:TEMP 'opencode'
$dataDir   = Join-Path $stateDir 'habitflow-mysql-data'
$iniFile   = Join-Path $stateDir 'habitflow-mysql.ini'
$logDir    = Join-Path $stateDir 'habitflow-logs'

if (-not (Test-Path (Join-Path $mysqlBase 'bin\mysqld.exe'))) {
    throw "MySQL 8 was not found at '$mysqlBase'. Install it or adjust `$mysqlBase in this script."
}
if (-not (Test-Path $envFile)) {
    throw "'$envFile' is missing. Copy .env.example to .env and fill in the values."
}

New-Item -ItemType Directory -Path $stateDir, $logDir -Force | Out-Null

function Test-Port([int]$port) {
    return [bool](Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
}

function Wait-Port([int]$port, [int]$seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-Port $port) { return $true }
        Start-Sleep -Seconds 2
    }
    return $false
}

# --- MySQL 8 on port 3307 ------------------------------------------------
if (-not (Test-Path $dataDir)) {
    Write-Host 'Initializing MySQL data directory...'
    New-Item -ItemType Directory -Path $dataDir -Force | Out-Null
    & (Join-Path $mysqlBase 'bin\mysqld.exe') --initialize-insecure --basedir="$mysqlBase" --datadir="$dataDir" --console
    if ($LASTEXITCODE -ne 0) { throw 'MySQL initialization failed.' }
}

@"
[mysqld]
basedir=$($mysqlBase -replace '\\','/')
datadir=$($dataDir -replace '\\','/')
port=3307
bind-address=127.0.0.1
mysqlx=OFF
console

[client]
port=3307
host=127.0.0.1
"@ | Set-Content -Path $iniFile -Encoding ASCII

if (-not (Test-Port 3307)) {
    Write-Host 'Starting MySQL on port 3307...'
    Start-Process -FilePath (Join-Path $mysqlBase 'bin\mysqld.exe') `
        -ArgumentList "--defaults-file=`"$iniFile`"" `
        -RedirectStandardOutput (Join-Path $logDir 'mysql.log') `
        -RedirectStandardError (Join-Path $logDir 'mysql.err.log') `
        -WindowStyle Hidden | Out-Null
    if (-not (Wait-Port 3307 60)) { throw 'MySQL did not open port 3307. See the logs in ' + $logDir }
}

# Create the schema and application user if they do not exist yet.
$mysql = Join-Path $mysqlBase 'bin\mysql.exe'
$bootstrapSql = @"
CREATE DATABASE IF NOT EXISTS habitflow CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'habitflow'@'%' IDENTIFIED BY 'habitflow_dev_pw!23';
GRANT ALL PRIVILEGES ON habitflow.* TO 'habitflow'@'%';
FLUSH PRIVILEGES;
"@
& $mysql -h 127.0.0.1 -P 3307 -u root --protocol=TCP -e $bootstrapSql | Out-Null

# --- Load .env into this process ----------------------------------------
Get-Content $envFile |
    Where-Object { $_ -match '^\s*[^#].*=' } |
    ForEach-Object {
        $name, $value = $_ -split '=', 2
        [Environment]::SetEnvironmentVariable($name.Trim(), $value.Trim(), 'Process')
    }

# --- Backend on port 8080 ----------------------------------------------
if (-not (Test-Port 8080)) {
    Write-Host 'Starting Spring Boot backend on port 8080...'
    Start-Process -FilePath (Get-Command mvn.cmd).Source `
        -ArgumentList '-q', 'spring-boot:run' `
        -WorkingDirectory $backend `
        -RedirectStandardOutput (Join-Path $logDir 'backend.log') `
        -RedirectStandardError (Join-Path $logDir 'backend.err.log') `
        -WindowStyle Hidden | Out-Null
    if (-not (Wait-Port 8080 180)) { throw 'Backend did not open port 8080. See the logs in ' + $logDir }
}

# --- Frontend on port 5173 ---------------------------------------------
if (-not (Test-Port 5173)) {
    Write-Host 'Starting Vite dev server on port 5173...'
    Start-Process -FilePath (Get-Command npm.cmd).Source `
        -ArgumentList 'run', 'dev' `
        -WorkingDirectory $frontend `
        -RedirectStandardOutput (Join-Path $logDir 'frontend.log') `
        -RedirectStandardError (Join-Path $logDir 'frontend.err.log') `
        -WindowStyle Hidden | Out-Null
    if (-not (Wait-Port 5173 60)) { throw 'Frontend did not open port 5173. See the logs in ' + $logDir }
}

Write-Host ''
Write-Host 'HabitFlow is running:'
Write-Host '  App      http://localhost:5173'
Write-Host '  API      http://localhost:8080/api/v1/health'
Write-Host "  MySQL    127.0.0.1:3307 (database 'habitflow')"
Write-Host "  Logs     $logDir"
