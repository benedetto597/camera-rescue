# Shared environment resolvers for local Windows PowerShell scripts (PS 5.1+, ASCII only).

function Resolve-JdkTool {
    param(
        [Parameter(Mandatory = $true)][string]$ToolName
    )

    if (-not [string]::IsNullOrWhiteSpace($env:JAVA_HOME)) {
        $JavaHome = $env:JAVA_HOME.Trim()
        $JavaHomeBin = Join-Path $JavaHome "bin"
        $Candidate = Join-Path $JavaHomeBin "$ToolName.exe"
        if (-not (Test-Path -LiteralPath $Candidate -PathType Leaf)) {
            throw "JAVA_HOME ('$JavaHome') no contiene '$ToolName.exe' en '$JavaHomeBin'. Corrige JAVA_HOME para apuntar a un JDK 17 o superior."
        }
        return $Candidate
    }

    $FromPath = Get-Command -Name $ToolName -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($null -ne $FromPath -and -not [string]::IsNullOrWhiteSpace($FromPath.Source)) {
        return $FromPath.Source
    }

    throw "No se encontro '$ToolName' en PATH y JAVA_HOME no esta definido. Define JAVA_HOME apuntando a un JDK 17 o superior."
}

function Resolve-AndroidSdk {
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME)) {
        $SdkPath = $env:ANDROID_HOME.Trim()
        if (-not (Test-Path -LiteralPath $SdkPath -PathType Container)) {
            throw "ANDROID_HOME ('$SdkPath') no existe o no es un directorio valido. Corrige ANDROID_HOME para apuntar a tu Android SDK."
        }
        return $SdkPath
    }

    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_SDK_ROOT)) {
        $SdkPath = $env:ANDROID_SDK_ROOT.Trim()
        if (-not (Test-Path -LiteralPath $SdkPath -PathType Container)) {
            throw "ANDROID_SDK_ROOT ('$SdkPath') no existe o no es un directorio valido. Corrige ANDROID_SDK_ROOT (o define ANDROID_HOME) para apuntar a tu Android SDK."
        }
        return $SdkPath
    }

    $DefaultSdk = ""
    if (-not [string]::IsNullOrWhiteSpace($env:LOCALAPPDATA)) {
        $DefaultSdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
        if (Test-Path -LiteralPath $DefaultSdk -PathType Container) {
            return $DefaultSdk
        }
    }

    throw "No se encontro un Android SDK valido en '$DefaultSdk' y ni ANDROID_HOME ni ANDROID_SDK_ROOT estan definidos. Define ANDROID_HOME apuntando a tu Android SDK."
}
