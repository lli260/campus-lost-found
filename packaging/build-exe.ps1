# =============================================================
# 构建单文件 exe（内置 Java 运行时 + 嵌入式 H2 数据库）
# 依赖: JDK 21 (javac/jar/jpackage)、.NET Framework 4.x 的 csc.exe、7-Zip（可选）
# 用法: pwsh -File packaging\build-exe.ps1
# 产物: dist\校园失物招领.exe
# =============================================================
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$build = Join-Path $root "build"
$dist = Join-Path $root "dist"
$appVersion = "1.0.0"
$h2Jar = Join-Path $root "lib\h2-2.3.232.jar"

function Step($text) { Write-Host "`n==> $text" -ForegroundColor Cyan }
function Run($exe, [string[]]$arguments) {
    & $exe @arguments
    if ($LASTEXITCODE -ne 0) { throw "命令执行失败 ($LASTEXITCODE): $exe $($arguments -join ' ')" }
}

if (-not (Test-Path $h2Jar)) { throw "缺少 $h2Jar" }

Step "清理构建目录"
if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory $build, "$build\classes", "$build\jar", "$build\app" | Out-Null
if (-not (Test-Path $dist)) { New-Item -ItemType Directory $dist | Out-Null }

Step "编译 Java 源码"
$sources = Get-ChildItem "$root\src" -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$sourceList = Join-Path $build "sources.txt"
Set-Content -Path $sourceList -Value $sources -Encoding ASCII
Run "javac" @("-encoding", "UTF-8", "-cp", $h2Jar, "-d", "$build\classes", "@$sourceList")

Step "复制资源与数据库脚本"
Copy-Item "$root\resources\*" "$build\classes" -Recurse
Copy-Item "$root\sql\schema-h2.sql" "$build\classes"
Copy-Item "$root\sql\seed-h2.sql" "$build\classes"

Step "合并 H2 驱动，生成可执行 jar"
Copy-Item "$build\classes\*" "$build\jar" -Recurse
Push-Location "$build\jar"
Run "jar" @("xf", $h2Jar)
Pop-Location
Remove-Item "$build\jar\META-INF\MANIFEST.MF" -Force -ErrorAction SilentlyContinue
Remove-Item "$build\jar\META-INF\*.SF", "$build\jar\META-INF\*.RSA", "$build\jar\META-INF\*.DSA" -Force -ErrorAction SilentlyContinue
$manifest = Join-Path $build "MANIFEST.MF"
Set-Content -Path $manifest -Value @("Main-Class: ui.Main", "Multi-Release: true", "")
Run "jar" @("cfm", "$build\app\campus-lost-found.jar", $manifest, "-C", "$build\jar", ".")

Step "jpackage 生成内置运行时的应用目录"
Run "jpackage" @(
    "--type", "app-image",
    "--name", "CampusLostFound",
    "--app-version", $appVersion,
    "--vendor", "Campus Lost and Found",
    "--description", "校园失物招领管理系统",
    "--input", "$build\app",
    "--main-jar", "campus-lost-found.jar",
    "--main-class", "ui.Main",
    "--icon", "$PSScriptRoot\icon.ico",
    "--java-options", "-Dfile.encoding=UTF-8",
    "--add-modules", "java.se,jdk.unsupported",
    "--dest", "$build\jpackage"
)
$appImage = "$build\jpackage\CampusLostFound"
if (-not (Test-Path "$appImage\CampusLostFound.exe")) { throw "jpackage 产物不完整" }

Step "压缩应用目录为内置 payload"
$payload = "$build\payload.zip"
$sevenZip = (Get-Command 7z.exe -ErrorAction SilentlyContinue).Source
Push-Location $appImage
if ($sevenZip) {
    Run $sevenZip @("a", "-tzip", "-mx=5", $payload, ".\*")
} else {
    Compress-Archive -Path ".\*" -DestinationPath $payload -CompressionLevel Optimal
}
Pop-Location

Step "编译单文件启动器"
$csc = "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if (-not (Test-Path $csc)) { throw "未找到 .NET Framework 编译器: $csc" }
$outExe = Join-Path $dist "校园失物招领.exe"
Run $csc @(
    "/nologo", "/target:winexe", "/optimize+",
    "/out:$outExe",
    "/win32icon:$PSScriptRoot\icon.ico",
    "/resource:$payload,payload.zip",
    "/r:System.dll",
    "/r:System.Core.dll",
    "/r:System.Windows.Forms.dll",
    "/r:System.Drawing.dll",
    "/r:System.IO.Compression.dll",
    "/r:System.IO.Compression.FileSystem.dll",
    "$PSScriptRoot\Launcher.cs"
)

$sizeMB = [math]::Round((Get-Item $outExe).Length / 1MB, 1)
Write-Host "`n[OK] 已生成: $outExe ($sizeMB MB)" -ForegroundColor Green
