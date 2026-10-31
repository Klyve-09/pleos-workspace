$ErrorActionPreference = "Stop"

$ProjectDir = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$OutputDir = Join-Path $ProjectDir "dist"
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null

$Targets = @(
    @{ OS = "linux";   Arch = "amd64"; Suffix = "" },
    @{ OS = "linux";   Arch = "arm64"; Suffix = "" },
    @{ OS = "darwin";  Arch = "amd64"; Suffix = "" },
    @{ OS = "darwin";  Arch = "arm64"; Suffix = "" },
    @{ OS = "windows"; Arch = "amd64"; Suffix = ".exe" },
    @{ OS = "windows"; Arch = "arm64"; Suffix = ".exe" }
)

Push-Location $ProjectDir
try {
    foreach ($Target in $Targets) {
        Write-Host "Building $($Target.OS)/$($Target.Arch)"
        $env:GOOS = $Target.OS
        $env:GOARCH = $Target.Arch
        $env:CGO_ENABLED = "0"
        $Output = Join-Path $OutputDir "connect-display-bridge-$($Target.OS)-$($Target.Arch)$($Target.Suffix)"
        go build -trimpath -ldflags="-s -w" -o $Output .
        if ($LASTEXITCODE -ne 0) { throw "go build failed" }
    }
} finally {
    Pop-Location
    Remove-Item Env:GOOS -ErrorAction SilentlyContinue
    Remove-Item Env:GOARCH -ErrorAction SilentlyContinue
    Remove-Item Env:CGO_ENABLED -ErrorAction SilentlyContinue
}

Write-Host "Binaries written to $OutputDir"
