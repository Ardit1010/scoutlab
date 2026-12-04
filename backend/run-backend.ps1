# Lance Maven directement avec Java, sans mvnw.cmd ni cmd.exe.
# Usage :
#   .\run-backend.ps1                 -> demarre le serveur (spring-boot:run)
#   .\run-backend.ps1 test            -> lance les tests
#   .\run-backend.ps1 clean package   -> construit le .jar
param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Goals)

$ErrorActionPreference = 'Stop'
if (-not $Goals) { $Goals = @() }
# Uniquement des options (ex. -q) et aucun objectif Maven : on demarre le serveur
if (-not ($Goals | Where-Object { -not $_.StartsWith('-') })) { $Goals += 'spring-boot:run' }
$project = $PSScriptRoot

# 1. Maven deja installe sur le PATH ? (ex. via un zip officiel de maven.apache.org)
# 2. Sinon, la distribution Maven deja telechargee dans ~/.m2/wrapper/dists
$mavenHome = $env:MAVEN_HOME
if (-not $mavenHome) {
    $dist = Get-ChildItem "$env:USERPROFILE\.m2\wrapper\dists" -Recurse -Directory -Depth 3 -ErrorAction SilentlyContinue |
        Where-Object { Test-Path (Join-Path $_.FullName 'boot') } |
        Sort-Object FullName -Descending | Select-Object -First 1
    if ($dist) { $mavenHome = $dist.FullName }
}
if (-not $mavenHome) {
    throw "Maven introuvable. Telechargez le zip 'Binary' sur https://maven.apache.org/download.cgi, " +
          "decompressez-le et definissez la variable MAVEN_HOME vers ce dossier."
}

$classworlds = Get-ChildItem (Join-Path $mavenHome 'boot\plexus-classworlds-*.jar') | Select-Object -First 1

# trustStoreType=Windows-ROOT : Java utilise les certificats de Windows
# (necessaire quand l'antivirus inspecte les connexions HTTPS)
& java `
    "-Djavax.net.ssl.trustStoreType=Windows-ROOT" `
    -classpath $classworlds.FullName `
    "-Dclassworlds.conf=$(Join-Path $mavenHome 'bin\m2.conf')" `
    "-Dmaven.home=$mavenHome" `
    "-Dmaven.multiModuleProjectDirectory=$project" `
    "-Dspring-boot.run.jvmArguments=-Djavax.net.ssl.trustStoreType=Windows-ROOT" `
    org.codehaus.plexus.classworlds.launcher.Launcher `
    -f (Join-Path $project 'pom.xml') @Goals

exit $LASTEXITCODE
