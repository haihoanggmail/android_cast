param(
    [switch]$Release,
    [switch]$ApkOnly
)
$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$proj   = Split-Path -Parent $MyInvocation.MyCommand.Path
$pkg    = "com.hachihi.cast"
$apkOut = "$proj\HachihiCast.apk"
$tools  = "C:\hachihi-build"
$jdkDir = "$tools\jdk"
$sdkDir = "$tools\android-sdk"
New-Item -ItemType Directory -Force $tools | Out-Null

# 1) JDK 21 (ưu tiên JDK 17+ sẵn có hoặc tải vào C:\hachihi-build\jdk lần đầu)
if (-not (Test-Path "$jdkDir\bin\javac.exe")) {
    if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\javac.exe")) {
        $jdkDir = $env:JAVA_HOME
    } elseif (Test-Path "C:\Program Files\Android\Android Studio\jbr\bin\javac.exe") {
        $jdkDir = "C:\Program Files\Android\Android Studio\jbr"
    } else {
        Write-Host ">> Tải JDK 21 (Adoptium Temurin)..."
        Invoke-WebRequest "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse" -OutFile "$tools\jdk.zip"
        Expand-Archive "$tools\jdk.zip" "$tools\jdk_tmp" -Force
        Move-Item (Get-ChildItem "$tools\jdk_tmp" | Select-Object -First 1).FullName $jdkDir -Force
        Remove-Item "$tools\jdk_tmp","$tools\jdk.zip" -Recurse -Force
    }
}
$env:JAVA_HOME = $jdkDir
$env:Path = "$jdkDir\bin;$env:Path"
Write-Host "[OK] JAVA_HOME    = $jdkDir"

# 2) Android SDK command-line tools (tự tải & cài platform 36 + build-tools 36.0.0 nếu thiếu)
if ($env:ANDROID_HOME -and (Test-Path "$env:ANDROID_HOME\platforms\android-36") -and (Test-Path "$env:ANDROID_HOME\build-tools\36.0.0")) {
    $sdkDir = $env:ANDROID_HOME
} elseif ($env:LOCALAPPDATA -and (Test-Path "$env:LOCALAPPDATA\Android\Sdk\platforms\android-36") -and (Test-Path "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0")) {
    $sdkDir = "$env:LOCALAPPDATA\Android\Sdk"
} else {
    $sdkmgr = "$sdkDir\cmdline-tools\latest\bin\sdkmanager.bat"
    if (-not (Test-Path $sdkmgr)) {
        Write-Host ">> Tải Android SDK command-line tools..."
        Invoke-WebRequest "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip" -OutFile "$tools\cmd.zip"
        Expand-Archive "$tools\cmd.zip" "$tools\cmd_tmp" -Force
        New-Item -ItemType Directory -Force "$sdkDir\cmdline-tools" | Out-Null
        Move-Item "$tools\cmd_tmp\cmdline-tools" "$sdkDir\cmdline-tools\latest" -Force
        Remove-Item "$tools\cmd_tmp","$tools\cmd.zip" -Recurse -Force
    }
    if (-not (Test-Path "$sdkDir\platforms\android-36") -or -not (Test-Path "$sdkDir\build-tools\36.0.0")) {
        Write-Host ">> Cài Android platform 36, build-tools 36.0.0 và platform-tools (vài phút)..."
        "y`ny`ny`ny`ny`ny`ny`ny`n" | & $sdkmgr --licenses | Out-Null
        & $sdkmgr "platforms;android-36" "build-tools;36.0.0" "platform-tools"
    }
}
$env:ANDROID_HOME = $sdkDir
$env:ANDROID_SDK_ROOT = $sdkDir
Write-Host "[OK] ANDROID_HOME = $sdkDir"
"sdk.dir=$($sdkDir -replace '\\','/')" | Set-Content "$proj\local.properties" -Encoding ASCII

function Read-KeystoreProps($path) {
    $map = @{}
    foreach ($line in Get-Content $path) {
        $trimmed = $line.Trim()
        if (-not $trimmed -or $trimmed.StartsWith("#")) { continue }
        $parts = $trimmed.Split("=", 2)
        if ($parts.Count -eq 2) {
            $map[$parts[0].Trim()] = $parts[1].Trim()
        }
    }
    return $map
}

# 3a) Bản phát hành (-Release): build, căn chỉnh 16 KB, ký & kiểm tra AAB + APK
if ($Release) {
    $ksPropsPath = "$proj\keystore.properties"
    if (-not (Test-Path $ksPropsPath)) {
        throw "Chưa có khóa phát hành (keystore.properties). Hãy chạy make-keystore.bat trước."
    }
    $ks = Read-KeystoreProps $ksPropsPath
    foreach ($k in @("storeFile","storePassword","keyAlias","keyPassword")) {
        if (-not $ks.ContainsKey($k) -or -not $ks[$k]) {
            throw "Thiếu trường '$k' trong keystore.properties."
        }
    }
    $storeFile = $ks["storeFile"]
    if (-not [System.IO.Path]::IsPathRooted($storeFile)) {
        $storeFile = Join-Path $proj $storeFile
    }
    if (-not (Test-Path $storeFile)) {
        throw "Không tìm thấy file keystore: $storeFile"
    }

    Set-Location $proj
    if ($ApkOnly) {
        Write-Host ">> Build bản phát hành (APK)..."
        & "$proj\gradlew.bat" :app:assembleRelease --stacktrace --no-daemon
    } else {
        Write-Host ">> Build bản phát hành (AAB + APK)..."
        & "$proj\gradlew.bat" :app:bundleRelease :app:assembleRelease --stacktrace --no-daemon
    }
    if ($LASTEXITCODE -ne 0) { throw "Build lỗi, xem thông báo đỏ phía trên." }

    $out = "$proj\release"
    New-Item -ItemType Directory -Force $out | Out-Null

    $btDir     = Get-ChildItem "$sdkDir\build-tools" -Directory -ErrorAction SilentlyContinue | Sort-Object Name -Descending | Select-Object -First 1
    $zipalign  = if ($btDir) { Join-Path $btDir.FullName "zipalign.exe" } else { $null }
    $apksigner = if ($btDir) { Join-Path $btDir.FullName "apksigner.bat" } else { $null }
    $jarsigner = "$jdkDir\bin\jarsigner.exe"

    # Ký APK (ưu tiên zipalign 16 KB + apksigner v2/v3)
    $rawApk = Get-ChildItem "$proj\app\build\outputs\apk\release\*.apk" | Select-Object -First 1
    if (-not $rawApk) { throw "Không tìm thấy file APK release đầu ra." }
    $finalApk = "$out\app-release.apk"

    if ($rawApk.Name -match "unsigned") {
        $toSign = $rawApk.FullName
        if ($zipalign -and (Test-Path $zipalign)) {
            $aligned = "$out\app-release-aligned.apk"
            Write-Host ">> Căn chỉnh APK chuẩn 16 KB (zipalign)..."
            & $zipalign -f -p -P 16 4 $rawApk.FullName $aligned
            if ($LASTEXITCODE -ne 0) { throw "zipalign thất bại." }
            $toSign = $aligned
        }
        if (-not ($apksigner -and (Test-Path $apksigner))) {
            throw "Không tìm thấy apksigner.bat trong Android SDK build-tools."
        }
        Write-Host ">> Ký APK release (v2/v3)..."
        & $apksigner sign `
            --ks $storeFile `
            --ks-key-alias $ks["keyAlias"] `
            --ks-pass "pass:$($ks["storePassword"])" `
            --key-pass "pass:$($ks["keyPassword"])" `
            --v2-signing-enabled true `
            --v3-signing-enabled true `
            --out $finalApk `
            $toSign
        if ($LASTEXITCODE -ne 0) { throw "Ký APK thất bại." }
        if (Test-Path "$out\app-release-aligned.apk") {
            Remove-Item "$out\app-release-aligned.apk" -Force
        }
    } else {
        Copy-Item $rawApk.FullName $finalApk -Force
    }

    if ($apksigner -and (Test-Path $apksigner)) {
        Write-Host ">> Kiểm tra chữ ký APK bằng apksigner..."
        & $apksigner verify --verbose $finalApk
        if ($LASTEXITCODE -ne 0) { throw "APK release không vượt qua kiểm tra chữ ký apksigner." }
    }
    $apkHash = (Get-FileHash $finalApk -Algorithm SHA256).Hash

    # Ký AAB (nếu không phải ApkOnly)
    $finalAab = "$out\app-release.aab"
    if (-not $ApkOnly) {
        $rawAab = Get-ChildItem "$proj\app\build\outputs\bundle\release\*.aab" | Select-Object -First 1
        if (-not $rawAab) { throw "Không tìm thấy file AAB release đầu ra." }
        Copy-Item $rawAab.FullName $finalAab -Force
        Write-Host ">> Ký AAB release bằng jarsigner..."
        & $jarsigner -sigalg SHA256withRSA -digestalg SHA-256 `
            -keystore $storeFile `
            -storepass $ks["storePassword"] `
            -keypass $ks["keyPassword"] `
            $finalAab $ks["keyAlias"]
        if ($LASTEXITCODE -ne 0) { throw "Ký AAB thất bại." }
        & $jarsigner -verify $finalAab | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "AAB release không vượt qua kiểm tra jarsigner." }
        $aabHash = (Get-FileHash $finalAab -Algorithm SHA256).Hash
    }

    Write-Host "`nXONG:" -ForegroundColor Green
    if (-not $ApkOnly) {
        Write-Host " - Đăng Google Play (AAB đã ký):  $finalAab"
        Write-Host "   SHA-256: $aabHash"
    }
    Write-Host " - Cài thử / phát trực tiếp (APK): $finalApk"
    Write-Host "   SHA-256: $apkHash"
    Start-Process explorer.exe $out
    return
}

# 3b) Build Debug APK
if (-not (Test-Path "$proj\debug.keystore")) {
    Write-Host ">> Chưa có debug.keystore, đang tạo khóa debug..."
    & "$jdkDir\bin\keytool.exe" -genkeypair -keystore "$proj\debug.keystore" `
        -storepass android -alias androiddebugkey -keypass android `
        -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=Android Debug,O=Android,C=US" | Out-Null
}

Write-Host ">> Build Debug APK..."
Set-Location $proj
& "$proj\gradlew.bat" :app:assembleDebug --stacktrace --no-daemon
if ($LASTEXITCODE -ne 0) { throw "Build lỗi, xem thông báo đỏ phía trên." }

# 4) Sao chép APK ra thư mục gốc
$apk = Get-ChildItem "$proj\app\build\outputs\apk\debug\*.apk" | Select-Object -First 1
if (-not $apk) { throw "Build xong nhưng không tìm thấy file .apk trong app\build\outputs\apk\debug\" }
Copy-Item $apk.FullName $apkOut -Force
Write-Host "`nXONG: $apkOut" -ForegroundColor Green

# 5) Cài thẳng lên điện thoại nếu đang cắm USB (bật Gỡ lỗi USB)
$adb = "$sdkDir\platform-tools\adb.exe"
$reasons = @{
    "INSTALL_FAILED_UPDATE_INCOMPATIBLE"   = "Máy đang cài bản app ký bằng khóa khác. Cần gỡ app cũ rồi cài lại."
    "INSTALL_FAILED_VERSION_DOWNGRADE"     = "Máy đang có bản mới hơn. Hãy gỡ bản đó trước."
    "INSTALL_FAILED_OLDER_SDK"             = "Android của máy quá cũ. App cần Android 8.0 trở lên."
    "INSTALL_FAILED_INSUFFICIENT_STORAGE"  = "Máy hết dung lượng. Hãy giải phóng khoảng 150 MB."
    "INSTALL_FAILED_USER_RESTRICTED"       = "Máy chặn cài qua USB. Vào Tùy chọn nhà phát triển, bật 'Cài đặt qua USB' (Xiaomi/Oppo/Vivo) rồi bấm Cho phép."
    "INSTALL_FAILED_ABORTED"               = "Bạn hoặc máy đã hủy lúc cài. Thử lại và bấm Cho phép trên điện thoại."
    "INSTALL_FAILED_VERIFICATION_FAILURE"  = "Play Protect chặn. Chọn 'Vẫn cài đặt' hoặc kiểm tra cảnh báo."
    "INSTALL_FAILED_NO_MATCHING_ABIS"      = "Máy không hỗ trợ kiểu chip (ABI) của bản này."
    "INSTALL_PARSE_FAILED_NOT_APK"         = "File APK hỏng hoặc không đúng. Hãy build lại."
    "INSTALL_PARSE_FAILED_NO_CERTIFICATES" = "APK chưa được ký. Hãy kiểm tra file debug.keystore."
}
function Get-InstallReason($text) {
    $code = [regex]::Match($text, "INSTALL_[A-Z_]+").Value
    if (-not $code) { return @("", "Không rõ nguyên nhân. Nội dung: $text") }
    if ($reasons.ContainsKey($code)) { return @($code, $reasons[$code]) }
    return @($code, "Lỗi cài đặt: $code")
}
if (Test-Path $adb) {
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $devices = @(& $adb devices 2>&1 | Where-Object { $_ -match "\sdevice$" })
    if ($devices.Count -gt 0) {
        Write-Host "`n>> Phát hiện điện thoại qua USB, đang cài..."
        $outInstall = (& $adb install -r $apkOut 2>&1 | Out-String)
        if ($outInstall -match "Success") {
            Write-Host "CÀI THÀNH CÔNG." -ForegroundColor Green
        } else {
            $info = Get-InstallReason $outInstall
            Write-Host "KHÔNG CÀI ĐƯỢC: $($info[1])" -ForegroundColor Red
            if ($info[0] -eq "INSTALL_FAILED_UPDATE_INCOMPATIBLE" -or $info[0] -eq "INSTALL_FAILED_VERSION_DOWNGRADE") {
                $ans = Read-Host "Gỡ app cũ rồi cài lại? (y/n)"
                if ($ans -eq "y") {
                    & $adb uninstall $pkg 2>&1 | Out-Null
                    $out2 = (& $adb install $apkOut 2>&1 | Out-String)
                    if ($out2 -match "Success") { Write-Host "CÀI THÀNH CÔNG." -ForegroundColor Green }
                    else { Write-Host "Vẫn lỗi: $((Get-InstallReason $out2)[1])" -ForegroundColor Red }
                }
            }
        }
    } else {
        Write-Host "`n(Không thấy điện thoại qua USB. Chép HachihiCast.apk sang máy để cài thủ công.)"
    }
    $ErrorActionPreference = $prev
}

Start-Process explorer.exe "/select,`"$apkOut`""
