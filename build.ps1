param([string]$Tools, [string]$Sdk=$env:ANDROID_HOME, [string]$BuildTools="35.0.0")
$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
if ($Tools) {
    $Tools=(Resolve-Path -LiteralPath $Tools).Path
    $env:JAVA_HOME=(Get-ChildItem $Tools -Directory -Filter 'jdk*' | Select-Object -First 1).FullName
    $bin="$Tools\android-15"
    $android="$Tools\android-36\android.jar"
} else {
    if (!$Sdk) { $Sdk="$env:LOCALAPPDATA\Android\Sdk" }
    $Sdk=(Resolve-Path -LiteralPath $Sdk).Path
    $bin="$Sdk\build-tools\$BuildTools"
    $android="$Sdk\platforms\android-36\android.jar"
}
if (!(Test-Path "$env:JAVA_HOME\bin\javac.exe")) { throw "Set JAVA_HOME to your JDK 17 directory." }
if (!(Test-Path $android) -or !(Test-Path "$bin\d8.bat")) { throw "Install Android SDK platform 36 and build tools $BuildTools." }
$env:Path="$env:JAVA_HOME\bin;$bin;$env:Path"
function Assert-Success { if($LASTEXITCODE){throw "Build failed ($LASTEXITCODE)"} }
function Get-Dependency($Url,$Name,$Hash) {
    if(!(Test-Path $Name)){curl.exe -fsSL $Url -o $Name; Assert-Success}
    if((Get-FileHash $Name).Hash -ne $Hash){throw "Unexpected download: $Name"}
}
New-Item -ItemType Directory -Force build,build/classes | Out-Null
Push-Location build
try {
    Get-Dependency 'https://repo.maven.apache.org/maven2/com/wireguard/android/tunnel/1.0.20260102/tunnel-1.0.20260102.aar' tunnel.aar 2B9C16DB026496123E4DB695D26D03D1958A201096C7C4C89B21077DC70F3119
    Get-Dependency 'https://dl.google.com/dl/android/maven2/androidx/collection/collection/1.1.0/collection-1.1.0.jar' collection.jar 632A0E5407461DE774409352940E292A291037724207A787820C77DAF7D33B72
    tar.exe -xf tunnel.aar; Assert-Success
    javac.exe -encoding UTF-8 --release 17 -classpath "$android;classes.jar" -d classes ../MainActivity.java ../Account.java ../SessionStore.java ../Screens.java ../Traffic.java ../Latency.java ../Updates.java ../UpdateUI.java ../UpdateProvider.java; Assert-Success
    jar.exe cf app.jar -C classes .; Assert-Success
    d8.bat --lib $android --min-api 34 --output . app.jar classes.jar collection.jar; Assert-Success
    aapt.exe package -f -M ../AndroidManifest.xml -S ../res -A ../assets -I $android -F raw.apk; Assert-Success
    $files=@("classes.dex")
    foreach($abi in (Get-ChildItem jni -Directory).Name) {
        New-Item -ItemType Directory -Force "lib/$abi" | Out-Null
        Copy-Item "jni/$abi/libwg-go.so" "lib/$abi/"
        $files+="lib/$abi/libwg-go.so"
    }
    aapt.exe add raw.apk @files; Assert-Success
    zipalign.exe -f 4 raw.apk aligned.apk; Assert-Success
    if(!(Test-Path debug.jks)){
        keytool.exe -genkeypair -keystore debug.jks -storepass android -keypass android -alias androiddebugkey -dname "CN=Android Debug" -keyalg RSA -validity 10000; Assert-Success
    }
    apksigner.bat sign --ks debug.jks --ks-pass pass:android --out ../LudomVPN.apk aligned.apk; Assert-Success
    apksigner.bat verify --verbose ../LudomVPN.apk; Assert-Success
} finally {Pop-Location}

