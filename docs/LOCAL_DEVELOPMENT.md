# Local development

This guide is for building and testing the app on a PC. It is not for building on the phone, and it is not written for coding agents.

## Requirements

- Stable Rust with the Android targets:
  - `aarch64-linux-android`
  - `armv7-linux-androideabi`
  - `x86_64-linux-android`
- `cargo-ndk`
- Temurin JDK 17
- Android SDK packages:
  - `platforms;android-34`
  - `build-tools;34.0.0`
  - `ndk;26.1.10909125`
- Gradle 8.9 installed on the PC. The repo has no Gradle wrapper, so you run `gradle`, not `./gradlew`.

Install the Rust targets and `cargo-ndk`:

```
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk --locked
```

Set `ANDROID_HOME` to your Android SDK folder before the build steps below.

## Test the Rust code

Run from the repo root:

```
cargo test --workspace
cargo clippy --workspace --all-targets -- -D warnings
```

## Build the native library

Run from the repo root:

```
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/26.1.10909125"
cargo ndk -t x86_64 -o android/app/src/main/jniLibs build --release -p notes-android
```

This builds only the `x86_64` library, which is the one the emulator needs. A build for a phone needs the `aarch64-linux-android` (and `armv7-linux-androideabi`) targets, added with more `-t` options.

## Build and test the app

Run from the `android/` folder:

```
gradle testDebugUnitTest
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Warnings

- Use an emulator with the `x86_64` image and Android 11 or newer.
- Use fake data only. Never put a real vault or real notes into a development build.
- A local APK is signed with a debug key. It cannot update an app installed from a GitHub build, and a GitHub build cannot update it.
- Never uninstall the app on a phone that holds a vault. Uninstalling deletes the vault file.
