$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$version = '13.2.1.jre11'
$artifact = "mssql-jdbc-$version.jar"
$base = "https://repo.maven.apache.org/maven2/com/microsoft/sqlserver/mssql-jdbc/$version/$artifact"
$folder = Join-Path $root 'lib'
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$target = Join-Path $folder $artifact
$temp = "$target.download"
try {
    Invoke-WebRequest -UseBasicParsing -Uri $base -OutFile $temp
    $expected = (Invoke-WebRequest -UseBasicParsing -Uri "$base.sha1").Content.ToString().Trim().Split(' ')[0].ToLowerInvariant()
    $actual = (Get-FileHash -Algorithm SHA1 -Path $temp).Hash.ToLowerInvariant()
    if ($expected -notmatch '^[a-f0-9]{40}$' -or $actual -ne $expected) {
        throw 'Repository checksum mismatch. Driver was not installed.'
    }
    Move-Item -Force -Path $temp -Destination $target
    Write-Host "Driver ready: $target"
} finally {
    if (Test-Path $temp) { Remove-Item $temp }
}
