# Run from the repository root with the local Rust GNU toolchain installed.
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$base = Join-Path $root '.build\mili09'
$toolchain = '1.97.1-x86_64-pc-windows-gnu'
if (!(Test-Path -LiteralPath "$base\rustup\toolchains\$toolchain\bin\rustc.exe")) {
    throw 'Install the local Rust GNU host and ARM64 Android target first. See BUILDING.md.'
}
$drive = @('R:', 'S:', 'T:', 'U:', 'V:') | Where-Object { !(Test-Path -LiteralPath "$_\") } | Select-Object -First 1
if (!$drive) { throw 'A free drive letter from R: through V: is required.' }
$vars = @('RUSTUP_HOME','CARGO_HOME','PATH','RUSTUP_TOOLCHAIN','CARGO_TARGET_DIR','PURETTS_SYSROOT','RUSTC_WRAPPER')
$old = @{}
foreach ($key in $vars) { $old[$key] = [Environment]::GetEnvironmentVariable($key,'Process') }
subst $drive $base
if ($LASTEXITCODE) { throw 'Unable to create temporary drive.' }
Push-Location $root
try {
    python -X utf8 tools/build_mili.py --prepare-only
    if ($LASTEXITCODE) { throw 'Source preparation failed' }
    $env:RUSTUP_HOME = "$drive\rustup"
    $env:CARGO_HOME = "$drive\cargo"
    $env:PATH = "$drive\cargo\bin;$env:PATH"
    $env:RUSTUP_TOOLCHAIN = $toolchain
    $env:CARGO_TARGET_DIR = "$drive\build3"
    $env:PURETTS_SYSROOT = "$drive\rustup\toolchains\$toolchain"
    Copy-Item -LiteralPath "$root\tools\mili_host.py" -Destination "$base\hostwrap.py"
    Set-Content -LiteralPath "$base\hostwrap.cmd" -Encoding ascii -Value "@python -X utf8 $drive\hostwrap.py %*"
    $env:RUSTC_WRAPPER = "$drive\hostwrap.cmd"
    Set-Location -LiteralPath "$drive\src\rust"
    cargo build --locked --release --target aarch64-linux-android --lib -p chibi_tts_ffi
    if ($LASTEXITCODE) { throw 'Rust compile failed' }
    Copy-Item -LiteralPath "$drive\build3\aarch64-linux-android\release\libchibi_tts_ffi.a" -Destination "$root\engine\mili\libchibi_tts_ffi.a"
} finally {
    Pop-Location
    foreach ($key in $vars) { [Environment]::SetEnvironmentVariable($key,$old[$key],'Process') }
    subst $drive /D
}
