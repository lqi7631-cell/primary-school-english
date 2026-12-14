param(
    [string]$SdkRoot,
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Python = 'python'
)
$ErrorActionPreference='Stop'
[Console]::OutputEncoding=[Text.Encoding]::UTF8
$project = $PSScriptRoot
if (-not $SdkRoot) {
    if ($env:ANDROID_SDK_ROOT) { $SdkRoot = $env:ANDROID_SDK_ROOT }
    elseif ($env:ANDROID_HOME) { $SdkRoot = $env:ANDROID_HOME }
    else {
        $ancestor = Split-Path -Parent $project
        while ($ancestor) {
            $candidate = Join-Path $ancestor '_english-study-sdk'
            if (Test-Path -LiteralPath $candidate) { $SdkRoot = $candidate; break }
            $parent = Split-Path -Parent $ancestor
            if (-not $parent -or $parent -eq $ancestor) { break }
            $ancestor = $parent
        }
    }
}
if (-not $SdkRoot) { throw 'Set ANDROID_HOME/ANDROID_SDK_ROOT or pass -SdkRoot.' }
if (-not $Jdk) { throw 'Please set JAVA_HOME or pass -Jdk.' }
$env:JAVA_HOME = $Jdk
$env:PATH = (Join-Path $Jdk 'bin') + ';' + $env:PATH
$platform = Join-Path $SdkRoot 'android-35\android.jar'
$tools = Join-Path $SdkRoot 'android-15'
if (-not (Test-Path -LiteralPath $platform)) { $platform = Join-Path $SdkRoot 'platforms\android-35\android.jar' }
if (-not (Test-Path -LiteralPath (Join-Path $tools 'aapt2.exe'))) { $tools = Join-Path $SdkRoot 'build-tools\35.0.0' }
if (-not (Test-Path -LiteralPath $platform) -or -not (Test-Path -LiteralPath (Join-Path $tools 'apksigner.bat'))) {
    throw "Android SDK API 35 and build-tools 35.0.0 required at $SdkRoot"
}
function Assert-Exit([string]$Step) {
    if ($LASTEXITCODE -ne 0) { throw "$Step failed, exit code $LASTEXITCODE" }
}
$stamp = (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + [Guid]::NewGuid().ToString('N').Substring(0,8)
$work = Join-Path $project ('build\' + $stamp)
$classes = Join-Path $work 'classes'
$dex = Join-Path $work 'dex'
$dist = Join-Path $project 'dist'
$signing = Join-Path $project 'signing'
foreach ($dir in @($classes,$dex,$dist,$signing)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
$src = Join-Path $project 'app\src\main'
$compiled = Join-Path $work 'compiled.zip'
$resourceApk = Join-Path $work 'resources.apk'
$unsigned = Join-Path $work 'unsigned.apk'
$aligned = Join-Path $work 'aligned.apk'
$apk = Join-Path $dist 'EnglishStudy-v1.1.0.apk'
$jar = Join-Path $work 'classes.jar'
$java = Get-ChildItem -LiteralPath (Join-Path $src 'java') -Filter '*.java' -File -Recurse | Select-Object -ExpandProperty FullName
if (@($java).Count -lt 5) { throw 'Incomplete Java sources' }
& (Join-Path $Jdk 'bin\javac.exe') -encoding UTF-8 -source 8 -target 8 -classpath $platform -d $classes $java
Assert-Exit 'javac'
& (Join-Path $Jdk 'bin\jar.exe') cf $jar -C $classes .
Assert-Exit 'jar'
& (Join-Path $tools 'd8.bat') --release --min-api 23 --lib $platform --output $dex $jar
Assert-Exit 'd8'
& (Join-Path $tools 'aapt2.exe') compile --dir (Join-Path $src 'res') -o $compiled
Assert-Exit 'aapt2 compile'
& (Join-Path $tools 'aapt2.exe') link -I $platform --manifest (Join-Path $src 'AndroidManifest.xml') --min-sdk-version 23 --target-sdk-version 35 --version-code 2 --version-name 1.1.0 -0 wav -A (Join-Path $src 'assets') -o $resourceApk $compiled
Assert-Exit 'aapt2 link'
& $Python (Join-Path $project 'scripts\package_dex.py') $resourceApk (Join-Path $dex 'classes.dex') $unsigned
Assert-Exit 'insert dex'
& (Join-Path $tools 'zipalign.exe') -f 4 $unsigned $aligned
Assert-Exit 'zipalign'
# 测试版仅供家庭侧载；保存同一私有本地调试签名，后续构建可覆盖安装同包名。
$keystore = Join-Path $signing 'study-debug.jks'
if (-not (Test-Path -LiteralPath $keystore)) {
    & (Join-Path $Jdk 'bin\keytool.exe') -genkeypair -keystore $keystore -storepass android -keypass android -alias androiddebugkey -dname 'CN=English Study Local Debug,O=Home Study,C=CN' -keyalg RSA -keysize 2048 -validity 10000 -storetype JKS
    Assert-Exit 'create local signing key'
}
& (Join-Path $tools 'apksigner.bat') sign --ks $keystore --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out $apk $aligned
Assert-Exit 'apksigner sign'
& (Join-Path $tools 'apksigner.bat') verify --verbose --print-certs $apk
Assert-Exit 'apksigner verify'
& (Join-Path $tools 'zipalign.exe') -c 4 $apk
Assert-Exit 'zipalign check'
Get-FileHash -LiteralPath $apk -Algorithm SHA256
Get-Item -LiteralPath $apk | Select-Object FullName,Length
