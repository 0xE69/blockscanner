param(
    [string]$Jdk17 = $env:JAVA17_HOME,
    [string]$Jdk25 = $env:JAVA25_HOME
)

$ErrorActionPreference = 'Stop'
$previousJava = $env:JAVA_HOME
function Find-ScannerJdk([string]$HomePath, [string]$Version) {
    if (-not $HomePath) {
        $HomePath = Get-ChildItem "$env:ProgramFiles/Eclipse Adoptium/jdk-$Version*" -Directory -ErrorAction SilentlyContinue |
            Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
    }
    if (-not $HomePath -or -not (Test-Path -LiteralPath (Join-Path $HomePath 'bin/javac.exe'))) {
        throw "Provide -Jdk$Version with the path to JDK $Version."
    }
    return $HomePath
}

Push-Location $PSScriptRoot
try {
    $Jdk17 = Find-ScannerJdk $Jdk17 '17'
    $Jdk25 = Find-ScannerJdk $Jdk25 '25'
    $version = (Get-Content gradle.properties -Raw | ConvertFrom-StringData).mod_version
    $jars = foreach ($mc in '1.16.5', '1.18.2', '26.3') {
        if ($mc -eq '26.3') {
            $env:JAVA_HOME = $Jdk25
            $out = 'ports/26.3/build'
            & ./ports/26.3/gradlew.bat -p ports/26.3 --no-daemon build | Out-Host
        } else {
            $env:JAVA_HOME = $Jdk17
            $out = "build/forge-$mc"
            & ./gradlew.bat "-Pmc=$mc" --project-cache-dir ".gradle/forge-$mc" build | Out-Host
        }
        if ($LASTEXITCODE -ne 0) { throw "Forge build failed for $mc" }
        Get-Item -LiteralPath "$out/libs/blockscanner-forge-$mc-$version.jar"
    }
    $release = New-Item -ItemType Directory -Force -Path build/release
    foreach ($jar in $jars) {
        Copy-Item -LiteralPath $jar.FullName -Destination $release.FullName
        Get-FileHash -LiteralPath (Join-Path $release.FullName $jar.Name)
    }
} finally {
    $env:JAVA_HOME = $previousJava
    Pop-Location
}
