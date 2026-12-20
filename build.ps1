# PowerShell 7. Build the phone first so the receiver can serve its APK locally.
param(
    [string]$Sdk = $(if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }),
    [string]$Jdk = $(if ($env:JAVA_HOME) { $env:JAVA_HOME } else { "C:\Program Files\Android\Android Studio\jbr" }),
    [string]$Key = "$PSScriptRoot\.local\lume.jks"
)
$ErrorActionPreference = 'Stop'
$bt = Join-Path $Sdk 'build-tools\35.0.0'
$android = Join-Path $Sdk 'platforms\android-34\android.jar'
$env:JAVA_HOME = $Jdk
$env:Path = "$Jdk\bin;$env:Path"
$Key = [IO.Path]::GetFullPath($Key, $PWD.Path)
function Assert-LumeBuild {
    if ($LASTEXITCODE -ne 0) { throw "Build failed (exit $LASTEXITCODE)" }
}
foreach ($item in @($android,"$bt\aapt.exe","$bt\d8.bat","$Jdk\bin\javac.exe")) {
    if (!(Test-Path -LiteralPath $item)) { throw "Missing $item" }
}
$dist = "$PSScriptRoot\build"
$stage = "$dist\stage-$([Guid]::NewGuid().ToString('N'))"
New-Item -ItemType Directory -Force -Path $stage,"$PSScriptRoot\.local" | Out-Null
$zxing = "$dist\zxing-3.5.3.jar"
if (!(Test-Path -LiteralPath $zxing)) {
    curl.exe -fsSL --retry 2 --max-time 60 'https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar' -o $zxing
    Assert-LumeBuild$zxing
}
if ((Get-FileHash $zxing).Hash -ne '8D8064C1636FDAEF7189DD9055C7D59950A8940A12F2293956446EC3C109FD82') {
    throw 'ZXing SHA-256 mismatch'
}
if (!(Test-Path -LiteralPath $Key)) {
    keytool -genkeypair -keystore $Key -alias lume -keyalg RSA -validity 9000 -dname "CN=Lume Local" -storetype PKCS12
    Assert-LumeBuild
}
function New-LumePackage([string]$Source, [int]$Api, [string]$Name, [string]$PhoneApk) {
    $target = "$stage\$Name"
    New-Item -ItemType Directory -Path "$target\classes","$target\dex","$target\assets" -Force | Out-Null
    Copy-Item -LiteralPath "$PSScriptRoot\assets\logo.png","$PSScriptRoot\assets\index.html" -Destination "$target\assets"
    $deps = @()
    $cp = $android
    if ($PhoneApk) {
        Copy-Item -LiteralPath $PhoneApk -Destination "$target\assets\lume.apk"
        $cp += ";$zxing"
        $deps += $zxing
    }
    $files = @((Get-ChildItem -LiteralPath "$Source\src" -Filter *.java).FullName)
    javac -encoding UTF-8 --release 8 -cp $cp -d "$target\classes" @files
    Assert-LumeBuild
    jar cf "$target\code.jar" -C "$target\classes" .
    Assert-LumeBuild
    & "$bt\d8.bat" --lib $android --min-api $Api --output "$target\dex" "$target\code.jar" @deps
    Assert-LumeBuild
    & "$bt\aapt.exe" package -f -M "$Source\AndroidManifest.xml" -S "$Source\res" -A "$target\assets" -I $android -F "$target\unsigned.apk"
    Assert-LumeBuild
    Push-Location "$target\dex"
    try {
        & "$bt\aapt.exe" add "$target\unsigned.apk" classes.dex
        Assert-LumeBuild
    } finally { Pop-Location }
    & "$bt\zipalign.exe" -f 4 "$target\unsigned.apk" "$target\aligned.apk"
    Assert-LumeBuild
    $sign = @()
    if ($env:LUME_STORE_PASS) { $sign = @('--ks-pass','env:LUME_STORE_PASS') }
    & "$bt\apksigner.bat" sign --ks $Key --ks-key-alias lume @sign --out "$dist\$Name.apk" "$target\aligned.apk"
    Assert-LumeBuild
    & "$bt\apksigner.bat" verify "$dist\$Name.apk"
    Assert-LumeBuild
}
New-LumePackage "$PSScriptRoot\phone" 26 'Lume-Android' ''
New-LumePackage $PSScriptRoot 28 'Lume-Projetor-AC1041-X7' "$dist\Lume-Android.apk"
Get-ChildItem "$dist\Lume-*.apk" | Get-FileHash | ForEach-Object {
    "$($_.Hash.ToLower())  $([IO.Path]::GetFileName($_.Path))"
} | Set-Content -Encoding ascii "$dist\SHA256SUMS.txt"
Get-Content "$dist\SHA256SUMS.txt"
