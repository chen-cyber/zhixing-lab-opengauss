param([string]$Java='java')
$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
if($Java -eq 'java' -and !(Get-Command java -ErrorAction SilentlyContinue)){
 $tools=Join-Path (Split-Path -Parent $root) 'chapter9-tools'
 $candidate=Get-ChildItem -LiteralPath $tools -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue | Select-Object -First 1
 if($candidate){$Java=Join-Path $candidate.FullName 'bin\java.exe'}
 else {throw 'JDK 17+ is required. Install Java, pass -Java with its executable path, or deploy with Docker.'}
}
$config=Join-Path $root '.env'
if(!(Test-Path -LiteralPath $config)){throw 'Run python scripts/init_env.py first'}
Get-Content -LiteralPath $config | Where-Object {$_ -match '^[A-Z_]+='} | ForEach-Object {
 $key,$value=$_ -split '=',2
 [Environment]::SetEnvironmentVariable($key,$value,'Process')
}
$jar=Join-Path $root 'backend\target\lab-reserve-1.0.0.jar'
if(!(Test-Path -LiteralPath $jar)){throw 'Build the project with scripts/build.ps1 first'}
& $Java '-Dfile.encoding=UTF-8' '-Duser.timezone=Asia/Shanghai' -jar $jar
