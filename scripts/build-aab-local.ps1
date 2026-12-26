# Local signed Play Store AAB build script.
# Requirements: Gradle 8.11.1+ (requires JDK 17-23 via JAVA_HOME or PATH) and Android SDK (ANDROID_HOME / ANDROID_SDK_ROOT / LOCALAPPDATA\Android\Sdk).

$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot "common.ps1")

Write-Host "[1/5] Auditoria de seguridad Git (verificando que no haya keystores/secrets rastreados)..."
$TrackedFiles = & git -C $ProjectRoot ls-files
if ($LASTEXITCODE -ne 0) { throw "Fallo ejecutando git ls-files" }

$ForbiddenTracked = $TrackedFiles | Where-Object {
    $_ -match '(\.jks|\.keystore|\.p12|\.pk8|\.pem|\.aab)$' -or
    $_ -match '(^|/)keystore\.properties$' -or
    $_ -match '(^|/)signing\.properties$'
}
if ($ForbiddenTracked) {
    throw "SEGURIDAD: Archivos sensibles rastreados en Git:`n$($ForbiddenTracked -join "`n")"
}

Write-Host "[2/5] Verificando Gradle, JDK (17-23 para Gradle 8.11.1), Android SDK, jarsigner y firma de release..."
$GradleWrapper = Join-Path $ProjectRoot "gradlew.bat"
$GradleCmd = $null
if (Test-Path $GradleWrapper) {
    $GradleCmd = $GradleWrapper
} else {
    $GlobalGradle = Get-Command gradle -ErrorAction SilentlyContinue
    if ($null -ne $GlobalGradle) {
        $GradleCmd = $GlobalGradle.Source
    }
}

if ($null -eq $GradleCmd) {
    throw "No se encontro '.\gradlew.bat' ni 'gradle' en PATH. Instala Gradle 8.11.1+ (JDK 17-23) o agrega gradlew.bat, o usa el workflow manual .github/workflows/build-play-aab.yml en GitHub Actions."
}

$Java = Resolve-JdkTool -ToolName "java"
$Jarsigner = Resolve-JdkTool -ToolName "jarsigner"
$SdkRoot = Resolve-AndroidSdk

# Gradle 8.11.1 supports JDK 17 through 23.
$PrevEap = $ErrorActionPreference
$ErrorActionPreference = "Continue"
$JavaVersionOutput = & $Java -version 2>&1
$ErrorActionPreference = $PrevEap
$JavaVersionText = ($JavaVersionOutput | Out-String)
if ($JavaVersionText -match 'version "(\d+)(?:\.(\d+))?') {
    $JavaMajor = [int]$Matches[1]
    if ($JavaMajor -eq 1 -and $Matches[2]) {
        $JavaMajor = [int]$Matches[2]
    }
    if ($JavaMajor -lt 17 -or $JavaMajor -gt 23) {
        throw "Gradle 8.11.1 requiere JDK 17-23 (detectado JDK $JavaMajor en '$Java'). Define JAVA_HOME apuntando a un JDK 17-23."
    }
}

$KeystorePropsPath = Join-Path $ProjectRoot "keystore.properties"
$HasKeystoreProps = Test-Path $KeystorePropsPath
$HasEnvSigning = (-not [string]::IsNullOrWhiteSpace($env:ANDROID_KEYSTORE_PATH)) `
    -and (-not [string]::IsNullOrWhiteSpace($env:ANDROID_KEYSTORE_PASSWORD)) `
    -and (-not [string]::IsNullOrWhiteSpace($env:ANDROID_KEY_ALIAS)) `
    -and (-not [string]::IsNullOrWhiteSpace($env:ANDROID_KEY_PASSWORD))

if (-not $HasKeystoreProps -and -not $HasEnvSigning) {
    throw @"
Falta configuracion de firma de release para generar un AAB firmado para Play Store.
Configura UNA de las siguientes opciones (nunca las subas a Git):
  1) Archivo 'keystore.properties' en la raiz del proyecto con:
     storeFile=ruta/al/upload-keystore.jks
     storePassword=...
     keyAlias=...
     keyPassword=...
  2) Variables de entorno:
     ANDROID_KEYSTORE_PATH, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD
"@
}

if ($HasKeystoreProps) {
    $Props = @{}
    foreach ($Line in Get-Content $KeystorePropsPath) {
        $Trimmed = $Line.Trim()
        if ([string]::IsNullOrWhiteSpace($Trimmed) -or $Trimmed.StartsWith("#") -or $Trimmed.StartsWith("!")) {
            continue
        }
        $Idx = $Trimmed.IndexOf("=")
        if ($Idx -gt 0) {
            $Key = $Trimmed.Substring(0, $Idx).Trim()
            $Val = $Trimmed.Substring($Idx + 1).Trim()
            $Props[$Key] = $Val
        }
    }
    foreach ($RequiredKey in @("storeFile", "storePassword", "keyAlias", "keyPassword")) {
        if (-not $Props.ContainsKey($RequiredKey) -or [string]::IsNullOrWhiteSpace($Props[$RequiredKey])) {
            throw "keystore.properties invalido: falta la propiedad '$RequiredKey' o esta vacia."
        }
    }
    $ResolvedStoreFile = if ([System.IO.Path]::IsPathRooted($Props["storeFile"])) {
        $Props["storeFile"]
    } else {
        Join-Path $ProjectRoot $Props["storeFile"]
    }
    if (-not (Test-Path $ResolvedStoreFile)) {
        throw "El archivo storeFile indicado en keystore.properties no existe en disco: $ResolvedStoreFile"
    }
}

if ($HasEnvSigning -and -not (Test-Path $env:ANDROID_KEYSTORE_PATH)) {
    throw "ANDROID_KEYSTORE_PATH no existe en disco: $($env:ANDROID_KEYSTORE_PATH)"
}

Write-Host "[3/5] Ejecutando pruebas unitarias (test-local.ps1)..."
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "test-local.ps1")
if ($LASTEXITCODE -ne 0) { throw "Fallo en test-local.ps1" }

Write-Host "[4/5] Compilando Android App Bundle (bundleRelease) con ANDROID_HOME=$SdkRoot..."
$PrevAndroidHome = $env:ANDROID_HOME
$env:ANDROID_HOME = $SdkRoot
Push-Location $ProjectRoot
try {
    & $GradleCmd bundleRelease --no-daemon --stacktrace
    if ($LASTEXITCODE -ne 0) { throw "Fallo ejecutando '$GradleCmd bundleRelease'" }
} finally {
    Pop-Location
    if ($null -eq $PrevAndroidHome) {
        Remove-Item Env:ANDROID_HOME -ErrorAction SilentlyContinue
    } else {
        $env:ANDROID_HOME = $PrevAndroidHome
    }
}

$AabPath = Join-Path $ProjectRoot "app\build\outputs\bundle\release\app-release.aab"
if (-not (Test-Path $AabPath)) {
    throw "No se encontro el AAB esperado en: $AabPath"
}

Write-Host "[5/5] Verificando firma del AAB con jarsigner..."
$VerifyOutput = & $Jarsigner -verify -verbose -certs $AabPath 2>&1
$VerifyText = ($VerifyOutput | Out-String)
Write-Host $VerifyText
if ($LASTEXITCODE -ne 0 -or ($VerifyText -notmatch 'jar verified\.')) {
    throw "Fallo verificando firma del AAB con jarsigner (no se encontro 'jar verified.')"
}

Write-Host "EXITO: AAB de release firmado y verificado en $AabPath"
Get-Item $AabPath | Select-Object FullName, Length, LastWriteTime
