# AutoDiag Pro — Build Instructions

## Prerequisites
- Rust toolchain with `aarch64-linux-android` target installed.
- Android Studio / Android SDK (API 34, minSdk 26).

## Building the Rust Core Library for ARM64
```bash
cd rust-core
rustup target add aarch64-linux-android
cargo build --target aarch64-linux-android --release
```

## Building the Android Application
```bash
cd android
./gradlew assembleDebug
```
The debug APK will be generated at `android/app/build/outputs/apk/debug/app-debug.apk`.
