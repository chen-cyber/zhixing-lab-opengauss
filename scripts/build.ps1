param([string]$Maven='mvn',[string]$JavaHome='')
$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
if($JavaHome){$env:JAVA_HOME=$JavaHome;$env:PATH="$JavaHome\bin;$env:PATH"}
Push-Location (Join-Path $root 'frontend')
try {
 npm ci --no-audit --no-fund
 if($LASTEXITCODE -ne 0){throw 'npm ci failed'}
 npm run build
 if($LASTEXITCODE -ne 0){throw 'Frontend build failed'}
 $static=Join-Path $root 'backend\src\main\resources\static'
 New-Item -ItemType Directory -Path $static -Force | Out-Null
 Copy-Item -Path '.\dist\*' -Destination $static -Recurse -Force
 & $Maven -B -f (Join-Path $root 'backend\pom.xml') verify
 if($LASTEXITCODE -ne 0){throw 'Backend build failed'}
} finally {Pop-Location}
Write-Output 'Build complete: backend/target/lab-reserve-1.0.0.jar'
