param(
    [string]$AndroidToolsDir = $env:ANDROID_HOME,
    [string]$BuildToolsDir = $env:ANDROID_BUILD_TOOLS,
    [string]$AndroidJar = $env:ANDROID_JAR,
    [string]$JdkDir = $env:JAVA_HOME,
    [string]$KeystorePath = $env:DREAMDECK_KEYSTORE,
    [string]$KeyAlias = $env:DREAMDECK_KEY_ALIAS,
    [string]$KeystorePass = $env:DREAMDECK_KEYSTORE_PASS,
    [ValidateSet('dex', 'standard')][string]$Variant = 'dex',
    [string]$OutputName = 'DreamDeck.apk'
)

$ErrorActionPreference = 'Stop'

# Optional gitignored local overrides (paths & signing keystore)
$localCfg = Join-Path $PSScriptRoot 'build.local.ps1'
if (Test-Path $localCfg) {
    . $localCfg
}

if (-not $JdkDir -or -not (Test-Path (Join-Path $JdkDir 'bin\javac.exe'))) {
    throw 'JDK not found. Set JAVA_HOME or create build.local.ps1 (see build.local.ps1.example).'
}
if (-not $BuildToolsDir -and $AndroidToolsDir) {
    $btParent = Join-Path $AndroidToolsDir 'build-tools'
    if (Test-Path $btParent) {
        $latestBt = Get-ChildItem $btParent -Directory | Sort-Object Name -Descending | Select-Object -First 1
        if ($latestBt) { $BuildToolsDir = $latestBt.FullName }
    }
}
if (-not $AndroidJar -and $AndroidToolsDir) {
    $pParent = Join-Path $AndroidToolsDir 'platforms'
    if (Test-Path $pParent) {
        $latestJar = Get-ChildItem $pParent -Directory | Sort-Object Name -Descending |
            ForEach-Object { Join-Path $_.FullName 'android.jar' } |
            Where-Object { Test-Path $_ } |
            Select-Object -First 1
        if ($latestJar) { $AndroidJar = $latestJar }
    }
}
if (-not $BuildToolsDir -or -not (Test-Path (Join-Path $BuildToolsDir 'aapt2.exe'))) {
    throw 'Android build-tools not found. Set ANDROID_HOME / BuildToolsDir or create build.local.ps1.'
}
if (-not $AndroidJar -or -not (Test-Path $AndroidJar)) {
    throw 'android.jar not found. Set ANDROID_HOME / AndroidJar or create build.local.ps1.'
}

$jdkBin = Join-Path $JdkDir 'bin'
$env:JAVA_HOME = $JdkDir
$env:PATH = "$jdkBin;$env:PATH"

$src = Join-Path $PSScriptRoot 'src'
$build = Join-Path $PSScriptRoot 'build'
$gen = Join-Path $build 'gen'
$classes = Join-Path $build 'classes'
$dexDir = Join-Path $build 'dex'
$resCompiled = Join-Path $build 'res_compiled'

if (Test-Path $build) { Remove-Item -Recurse -Force $build }
New-Item -ItemType Directory -Force -Path $gen, $classes, $dexDir, $resCompiled | Out-Null

# Auto-generate an untracked local debug keystore when none is configured
if (-not $KeystorePath -or -not (Test-Path $KeystorePath)) {
    $KeystorePath = Join-Path $build 'debug.jks'
    if (-not $KeyAlias) { $KeyAlias = 'dreamdeck_debug' }
    if (-not $KeystorePass) { $KeystorePass = 'android' }
    Write-Output "Generating local debug keystore at $KeystorePath..."
    & (Join-Path $jdkBin 'keytool.exe') -genkeypair -v -keystore $KeystorePath `
        -alias $KeyAlias -keyalg RSA -keysize 2048 -validity 10000 `
        -storepass $KeystorePass -keypass $KeystorePass `
        -dname 'CN=DreamDeck Debug, O=DreamDeck, C=US' | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "keytool failed ($LASTEXITCODE)" }
} else {
    if (-not $KeyAlias) { throw 'KeyAlias must be set when using a custom KeystorePath.' }
    if (-not $KeystorePass) { throw 'KeystorePass must be set when using a custom KeystorePath.' }
}

Write-Output '1) aapt2 compile...'
& (Join-Path $BuildToolsDir 'aapt2.exe') compile --dir (Join-Path $src 'res') -o $resCompiled
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed ($LASTEXITCODE)" }

$flats = @(Get-ChildItem $resCompiled -Filter '*.flat' | ForEach-Object { $_.FullName })
Write-Output "   Compiled $($flats.Count) flat resource(s)"

Write-Output "2) aapt2 link ($Variant variant)..."
$manifestPath = Join-Path $src 'AndroidManifest.xml'
if ($Variant -eq 'standard') {
    $manifestXml = Get-Content -Raw -Encoding UTF8 $manifestPath
    $stripPerms = @(
        'android.permission.MANAGE_EXTERNAL_STORAGE',
        'android.permission.READ_EXTERNAL_STORAGE',
        'android.permission.WRITE_SECURE_SETTINGS',
        'android.permission.REQUEST_INSTALL_PACKAGES'
    )
    foreach ($perm in $stripPerms) {
        $pattern = '\s*<uses-permission\s+[^>]*android:name="' + [regex]::Escape($perm) + '"[^>]*/>'
        $manifestXml = [regex]::Replace($manifestXml, $pattern, '')
    }
    # Strip DeX-only & installer components for minimal-permission Standard build
    $manifestXml = [regex]::Replace($manifestXml, '\s*<activity\s+android:name="\.DeXActivity"[\s\S]*?/>', '')
    $manifestXml = [regex]::Replace($manifestXml, '\s*<service\s+android:name="\.DeXAutoService"[\s\S]*?</service>', '')
    $manifestXml = [regex]::Replace($manifestXml, '\s*<receiver\s+android:name="\.UpdateInstallReceiver"[\s\S]*?/>', '')
    $stdManifest = Join-Path $build 'AndroidManifest.standard.xml'
    [System.IO.File]::WriteAllText($stdManifest, $manifestXml, [System.Text.UTF8Encoding]::new($false))
    $manifestPath = $stdManifest
}
$unsignedApk = Join-Path $build 'unsigned.apk'
& (Join-Path $BuildToolsDir 'aapt2.exe') link -o $unsignedApk -I $AndroidJar --manifest $manifestPath --java $gen --auto-add-overlay $flats
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed ($LASTEXITCODE)" }

Write-Output '3) javac...'
$javaFiles = @(Get-ChildItem -Recurse (Join-Path $src 'java') -Filter '*.java' | ForEach-Object { $_.FullName })
$genJava = @(Get-ChildItem -Recurse $gen -Filter '*.java' | ForEach-Object { $_.FullName })
& (Join-Path $jdkBin 'javac.exe') -encoding UTF-8 --release 8 -cp $AndroidJar -d $classes $javaFiles $genJava
if ($LASTEXITCODE -ne 0) { throw "javac failed ($LASTEXITCODE)" }

Write-Output '4) d8...'
$classesJar = Join-Path $build 'classes.jar'
& (Join-Path $jdkBin 'jar.exe') cf $classesJar -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed ($LASTEXITCODE)" }
& (Join-Path $BuildToolsDir 'd8.bat') --lib $AndroidJar --min-api 31 --output $dexDir $classesJar
if ($LASTEXITCODE -ne 0) { throw "d8 failed ($LASTEXITCODE)" }

Write-Output '5) Add classes.dex to APK...'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($unsignedApk, [System.IO.Compression.ZipArchiveMode]::Update)
$dexEntry = $zip.CreateEntry('classes.dex', [System.IO.Compression.CompressionLevel]::Optimal)
$inStream = [System.IO.File]::OpenRead((Join-Path $dexDir 'classes.dex'))
$outStream = $dexEntry.Open()
$inStream.CopyTo($outStream)
$outStream.Close()
$inStream.Close()
$zip.Dispose()

Write-Output '6) zipalign...'
$alignedApk = Join-Path $build 'aligned.apk'
& (Join-Path $BuildToolsDir 'zipalign.exe') -f 4 $unsignedApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw "zipalign failed ($LASTEXITCODE)" }

Write-Output '7) apksigner...'
$finalApk = Join-Path $build $OutputName
& (Join-Path $BuildToolsDir 'apksigner.bat') sign --ks $KeystorePath --ks-key-alias $KeyAlias --ks-pass "pass:$KeystorePass" --key-pass "pass:$KeystorePass" --out $finalApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner failed ($LASTEXITCODE)" }

Write-Output '8) Verify offline...'
& (Join-Path $BuildToolsDir 'apksigner.bat') verify --verbose $finalApk | Select-String -Pattern 'Verifies|Verified using'
& (Join-Path $BuildToolsDir 'aapt2.exe') dump badging $finalApk | Select-String -Pattern 'package:|sdkVersion:|targetSdkVersion:|application-label:|launchable-activity:|uses-permission:'

Write-Output "DONE: $finalApk ($((Get-Item $finalApk).Length) bytes)"
