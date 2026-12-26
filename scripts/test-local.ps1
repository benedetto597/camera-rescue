$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot "common.ps1")

$Javac = Resolve-JdkTool -ToolName "javac"
$Java = Resolve-JdkTool -ToolName "java"

$MainDir = Join-Path $ProjectRoot "app\src\main\java\com\s23plus\camera"
$TestDir = Join-Path $ProjectRoot "app\src\test\java\com\s23plus\camera"
$OutDir = Join-Path $ProjectRoot "build\test-classes"

$PureSources = @(
    Get-ChildItem -LiteralPath $MainDir -Filter "*.java" -File |
        Sort-Object -Property Name |
        Where-Object { -not (Select-String -LiteralPath $_.FullName -Pattern '^import (static )?android' -CaseSensitive -Quiet) } |
        ForEach-Object { $_.FullName }
)
if ($PureSources.Count -eq 0) {
    throw "No se encontraron fuentes Java puras en $MainDir"
}

$TestFiles = @(
    Get-ChildItem -LiteralPath $TestDir -Filter "*Test.java" -File |
        Sort-Object -Property Name
)
if ($TestFiles.Count -eq 0) {
    throw "No se encontraron pruebas (*Test.java) en $TestDir"
}

if (Test-Path -LiteralPath $OutDir) {
    Remove-Item -LiteralPath $OutDir -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$AllSources = @($PureSources) + @($TestFiles | ForEach-Object { $_.FullName })
Write-Host ("Compilando {0} fuentes puras y {1} suites..." -f $PureSources.Count, $TestFiles.Count)
& $Javac -encoding UTF-8 -d $OutDir @AllSources
if ($LASTEXITCODE -ne 0) {
    throw "Fallo compilando pruebas unitarias"
}

Push-Location -LiteralPath $ProjectRoot
try {
    foreach ($TestFile in $TestFiles) {
        $ClassName = [System.IO.Path]::GetFileNameWithoutExtension($TestFile.Name)
        Write-Host "Ejecutando $ClassName..."
        & $Java -cp $OutDir "com.s23plus.camera.$ClassName"
        if ($LASTEXITCODE -ne 0) {
            throw "Fallo ejecutando $ClassName"
        }
    }
} finally {
    Pop-Location
}

Write-Output ("{0} suites OK" -f $TestFiles.Count)
