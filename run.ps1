<#
.SYNOPSIS
  Builds Java Cert Agent and runs it on Payara Micro.

.EXAMPLE
  .\run.ps1                       # Ollama gemma3:4b, from microprofile-config.properties
.EXAMPLE
  .\run.ps1 -NoBuild -Llm claude
                                  # same WAR on Claude Opus; needs $env:ANTHROPIC_API_KEY
.EXAMPLE
  .\run.ps1 -NoBuild -Model gemma3:12b
                                  # any single MicroProfile Config key can be overridden
#>
param(
    [string]$Llm,
    [string]$Provider,
    [string]$Model,
    [int]$Port = 8080,
    [switch]$NoBuild
)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$payaraVersion = '7.2026.11'
$micro = $env:PAYARA_MICRO_JAR
if (-not $micro) {
    $micro = "$HOME\.m2\repository\fish\payara\extras\payara-micro\$payaraVersion\payara-micro-$payaraVersion.jar"
    if (-not (Test-Path $micro)) {
        mvn -q dependency:get "-Dartifact=fish.payara.extras:payara-micro:$payaraVersion"
    }
}

if (-not $NoBuild) {
    mvn -q clean package
    if ($LASTEXITCODE) { exit $LASTEXITCODE }
}

$props = @()
if ($Llm)      { $props += "-Dmp.config.profile=$Llm" }
if ($Provider) { $props += "-Dpayara.agentic.llm.provider=$Provider" }
if ($Model)    { $props += "-Dpayara.agentic.llm.model=$Model" }

Write-Host "Payara Micro $payaraVersion on http://localhost:$Port/  $($props -join ' ')" -ForegroundColor Cyan
java @props -jar $micro --deploy target/java-cert-agent.war --contextroot / --port $Port --nocluster
