[CmdletBinding()]
param(
    [string]$Url = 'jdbc:mysql://localhost:3307/habitflow_audit?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8',
    [string]$Username = 'root',
    [string]$Password = $env:MYSQL_TEST_PASSWORD,
    [switch]$KeepSchema,
    [switch]$SkipClean
)

if ([string]::IsNullOrWhiteSpace($Password)) {
    throw 'Set MYSQL_TEST_PASSWORD or pass -Password. Do not commit database passwords.'
}

$backend = Join-Path $PSScriptRoot '..\backend'
$env:SPRING_DATASOURCE_URL = $Url
$env:SPRING_DATASOURCE_USERNAME = $Username
$env:SPRING_DATASOURCE_PASSWORD = $Password
$env:SPRING_DATASOURCE_DRIVER_CLASS_NAME = 'com.mysql.cj.jdbc.Driver'
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = if ($KeepSchema) { 'none' } else { 'create-drop' }
$env:SPRING_JPA_PROPERTIES_HIBERNATE_DIALECT = 'org.hibernate.dialect.MySQLDialect'

Push-Location $backend
try {
    if ($SkipClean) {
        mvn -q test
    } else {
        mvn -q clean test
    }
    $exitCode = $LASTEXITCODE
} finally {
    Pop-Location
    foreach ($name in @(
        'SPRING_DATASOURCE_URL',
        'SPRING_DATASOURCE_USERNAME',
        'SPRING_DATASOURCE_PASSWORD',
        'SPRING_DATASOURCE_DRIVER_CLASS_NAME',
        'SPRING_JPA_HIBERNATE_DDL_AUTO',
        'SPRING_JPA_PROPERTIES_HIBERNATE_DIALECT'
    )) {
        Remove-Item "Env:$name" -ErrorAction SilentlyContinue
    }
}

if ($exitCode -ne 0) {
    throw "MySQL verification failed with exit code $exitCode"
}
Write-Host 'MySQL 8 verification passed.'
