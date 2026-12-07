$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$jar = Join-Path $root 'gradle/wrapper/gradle-wrapper.jar'
$expected = '498495120a03b9a6ab5d155f5de3c8f0d986a449153702fb80fc80e134484f17'
function Verify($path) { if ((Get-FileHash -Algorithm SHA256 $path).Hash.ToLowerInvariant() -ne $expected) { throw 'Gradle wrapper checksum mismatch' } }
if (Test-Path $jar) { Verify $jar; exit 0 }
$tmp = "$jar.$PID.tmp"
try { Invoke-WebRequest -UseBasicParsing -Uri 'https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradle/wrapper/gradle-wrapper.jar' -OutFile $tmp; Verify $tmp; Move-Item $tmp $jar -Force } finally { if (Test-Path $tmp) { Remove-Item $tmp -Force } }
