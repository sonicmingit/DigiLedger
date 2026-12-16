<#
.SYNOPSIS
DigiLedger 一键部署脚本（Windows PowerShell）。

.DESCRIPTION
拉取当前分支最新代码，按 deploy/ 模板准备本地 config.env 与 docker-compose.yml，
并通过 Docker Compose 构建并启动后端与前端容器。

若本地不存在 deploy/config.env 但存在旧版遗留的 deploy/v2/config.env，
脚本会自动复制到 deploy/config.env 以保留原有凭据与配置（原文件不删除）。

.PARAMETER Force
无条件重建并重启服务（跳过交互式确认；首次部署或自动化场景推荐使用）。

.EXAMPLE
.\deploy\deploy.ps1 -Force
.\deploy\deploy.ps1
#>
[CmdletBinding()]
param(
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
$deployDir = $PSScriptRoot
$rootDir = Split-Path -Parent $deployDir
$configFile = Join-Path $deployDir 'config.env'
$configTemplate = Join-Path $deployDir 'config.env.template'
$legacyV2Config = Join-Path $deployDir 'v2\config.env'
$composeFile = Join-Path $deployDir 'docker-compose.yml'
$composeTemplate = Join-Path $deployDir 'docker-compose.template.yml'

function Invoke-Git {
    param([string[]]$Arguments)
    & git @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "git $($Arguments -join ' ') failed."
    }
}

function Ensure-LocalDeploymentFiles {
    if (-not (Test-Path -LiteralPath $configFile)) {
        if (Test-Path -LiteralPath $legacyV2Config) {
            Copy-Item -LiteralPath $legacyV2Config -Destination $configFile
            Write-Host "Detected legacy $legacyV2Config; copied it to $configFile to preserve existing settings."
            Write-Host "Original $legacyV2Config was kept untouched; remove it manually after verifying the new deployment."
        }
        else {
            Copy-Item -LiteralPath $configTemplate -Destination $configFile
            Write-Host "Created $configFile. Review its passwords and public URLs before exposing the service."
        }
    }
    if (-not (Test-Path -LiteralPath $composeFile)) {
        Copy-Item -LiteralPath $composeTemplate -Destination $composeFile
        Write-Host "Created $composeFile from its committed template."
    }
    elseif ((Get-FileHash -LiteralPath $composeTemplate).Hash -ne (Get-FileHash -LiteralPath $composeFile).Hash) {
        Copy-Item -LiteralPath $composeTemplate -Destination $composeFile -Force
        Write-Host "Refreshed $composeFile from its committed template."
    }
}

function Invoke-Deployment {
    Ensure-LocalDeploymentFiles
    & docker compose --env-file $configFile -f $composeFile up --build --detach --remove-orphans
    if ($LASTEXITCODE -ne 0) {
        throw 'Docker deployment failed.'
    }
    Write-Host "Deployment complete. Open the URL configured by APP_PORT in $configFile."
}

if (-not (Test-Path -LiteralPath $configTemplate) -or -not (Test-Path -LiteralPath $composeTemplate)) {
    throw "Deployment templates in $deployDir were not found."
}

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw 'Docker Compose v2 is required.'
}
& docker compose version | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw 'Docker Compose v2 is required.'
}

Push-Location $rootDir
try {
    $changes = (git status --porcelain --untracked-files=no) -join "`n"
    if (-not [string]::IsNullOrWhiteSpace($changes)) {
        throw 'Tracked local changes are present; commit or stash them before running deployment.'
    }

    $before = (git rev-parse HEAD).Trim()
    if ($LASTEXITCODE -ne 0) { throw 'Unable to determine the current Git revision.' }
    Write-Host 'Updating source code...'
    Invoke-Git -Arguments @('pull', '--ff-only')
    $after = (git rev-parse HEAD).Trim()
    if ($LASTEXITCODE -ne 0) { throw 'Unable to determine the updated Git revision.' }

    if ($Force) {
        Invoke-Deployment
    }
    else {
        if ($before -ne $after) {
            $count = (git rev-list --count "$before..$after").Trim()
            if ($LASTEXITCODE -ne 0) { throw 'Unable to count the updated commits.' }
            Write-Host "Source code was updated ($count commit(s))."
        }
        else {
            Write-Host 'Already up to date; no Git updates were found.'
        }
        $reply = Read-Host 'Redeploy now? [Y/n]'
        if ($reply -notmatch '^[Nn]$') {
            Invoke-Deployment
        }
        else {
            Write-Host 'Redeployment skipped. Run .\deploy\deploy.ps1 -Force when ready.'
        }
    }
}
finally {
    Pop-Location
}
