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
- Android Studio, for the SDK Manager and the emulator (Device Manager).

Install the Rust targets and `cargo-ndk`:

```
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk --locked
```

## Install Gradle 8.9

Fedora's own Gradle package is usually not 8.9, so use the official zip:

```
mkdir -p ~/tools && cd ~/tools
curl -LO https://services.gradle.org/distributions/gradle-8.9-bin.zip
unzip gradle-8.9-bin.zip
echo 'export PATH="$HOME/tools/gradle-8.9/bin:$PATH"' >> ~/.bashrc
source ~/.bashrc
gradle --version
```

`gradle --version` must print Gradle 8.9 and a JVM of version 17. If it shows another Java, install Temurin JDK 17 and make it the active `java` (on Fedora: `sudo alternatives --config java`).

## Set up the Android SDK and emulator

1. In Android Studio, open SDK Manager and install the three SDK packages listed above (`platforms;android-34`, `build-tools;34.0.0`, `ndk;26.1.10909125`) and `Android SDK Platform-Tools`.
2. Set `ANDROID_HOME` and add `platform-tools` to `PATH`. Android Studio's default folder is `~/Android/Sdk`:

```
echo 'export ANDROID_HOME="$HOME/Android/Sdk"' >> ~/.bashrc
echo 'export PATH="$ANDROID_HOME/platform-tools:$PATH"' >> ~/.bashrc
source ~/.bashrc
```

3. In Android Studio, open Device Manager, create a virtual device with an `x86_64` system image (API 34 is fine, Android 11 or newer is required) and start it.
4. In a terminal, check that the emulator is listed. Wait until the state is `device`:

```
adb devices
```

## Order of the steps

1. Build the native library with `cargo ndk` (next section). Without it the APK has no native library and the app crashes on start.
2. In `android/`, run `gradle testDebugUnitTest`, then `gradle assembleDebug`.
3. Check `adb devices` lists the emulator, then run `adb install`.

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

## Common errors

- `gradle: command not found`: Gradle 8.9 is not installed or `~/.bashrc` was not reloaded. See "Install Gradle 8.9", then open a new terminal.
- `adb: no devices/emulators found`: no emulator is running, or `adb` is not on `PATH`. Start the emulator in Device Manager and run `adb devices` until it shows `device`. If `gradle assembleDebug` failed, there is no APK to install either.
- The app crashes on start in the emulator: the `x86_64` native library was not built. Run the `cargo ndk` command again, then `gradle assembleDebug`.

## Warnings

- Use an emulator with the `x86_64` image and Android 11 or newer.
- Use fake data only. Never put a real vault or real notes into a development build.
- A local APK is signed with a debug key. It cannot update an app installed from a GitHub build, and a GitHub build cannot update it.
- Never uninstall the app on a phone that holds a vault. Uninstalling deletes the vault file.
