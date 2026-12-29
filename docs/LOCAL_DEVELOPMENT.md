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
  - `cmdline-tools;latest` (needed for `sdkmanager --licenses`)
  - `platform-tools` (gives `adb`)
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

`gradle --version` must print Gradle 8.9 and a JVM of version 17. Gradle 8.9 cannot read the version of a newer JDK (for example 25): the build then fails with only the Java version, such as `25.0.5.1`, under "What went wrong". Fedora 45 only offers JDK 25 and 27 in dnf, so download Temurin 17 as a tarball into `~/tools/jdk-17`, point `JAVA_HOME` at it, then stop the old daemon. If `~/.bashrc` already has a `JAVA_HOME` line for another folder, delete it first:

```
mkdir -p ~/tools/jdk-17
curl -L -o ~/tools/jdk17.tar.gz https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse
tar -xzf ~/tools/jdk17.tar.gz -C ~/tools/jdk-17 --strip-components=1
echo 'export JAVA_HOME="$HOME/tools/jdk-17"' >> ~/.bashrc
source ~/.bashrc
gradle --stop
gradle --version
```

## Set up the Android SDK and emulator

1. In Android Studio, open SDK Manager. On the "SDK Platforms" tab install Android 14 (API 34). On the "SDK Tools" tab tick "Show Package Details" and install `Android SDK Build-Tools 34.0.0`, `NDK (Side by side) 26.1.10909125`, `Android SDK Command-line Tools (latest)`, `Android SDK Platform-Tools` and `Android Emulator`.
2. Set `ANDROID_HOME` and add `platform-tools` to `PATH`. Android Studio's default folder is `~/Android/Sdk`:

```
echo 'export ANDROID_HOME="$HOME/Android/Sdk"' >> ~/.bashrc
echo 'export PATH="$ANDROID_HOME/platform-tools:$PATH"' >> ~/.bashrc
source ~/.bashrc
```

3. Accept the SDK licenses. Gradle refuses to build until this is done. Answer `y` to each question, or pipe `yes`:

```
yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses
```

4. Check hardware acceleration. The `x86_64` emulator needs KVM, and without it the emulator does not start or is extremely slow. Virtualization (Intel VT-x or AMD-V) must be enabled in the BIOS. Then run:

```
ls -l /dev/kvm
id -nG
```

`/dev/kvm` must exist. If your user cannot read and write it, add yourself to the `kvm` group, then log out and log in again:

```
sudo usermod -aG kvm $USER
```

5. In Android Studio, open Device Manager, create a virtual device with an `x86_64` system image (API 34 is fine, Android 11 or newer is required) and start it with the play button. Wait until the Android home screen is shown in the emulator window.

   You can also start it from a terminal, which prints the real error if it fails. List the devices you created, then start one by name (use the name printed by the first command):

```
$ANDROID_HOME/emulator/emulator -list-avds
$ANDROID_HOME/emulator/emulator -avd snotes_api34
```

   Leave that terminal open, because the emulator runs in it, and use a second terminal for `adb` and `gradle`. If `-list-avds` prints nothing, no device exists yet: create one in Device Manager. Prefer the API 34 device. A device with a newer API (for example 36) usually works too, but this guide is tested with API 34.
6. In a terminal, check that the emulator is listed. Wait until the state is `device`:

```
adb devices
```

## Order of the steps

1. Build the native library with `cargo ndk` (next section). Without it the APK has no native library and the app crashes on start.
2. Go into `android/` (`cd android`), then run `gradle testDebugUnitTest` and `gradle assembleDebug`.
3. Start the emulator (from Device Manager, or from a terminal as described in "Set up the Android SDK and emulator"), check `adb devices` lists it, then run `adb install`.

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

Run from the `android/` folder (the repo root has no Gradle build):

```
cd android
gradle testDebugUnitTest
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

A successful run ends with `BUILD SUCCESSFUL` for both Gradle commands. The warning `'fun onBackPressed(): Unit' is deprecated` is expected and harmless. From the repo root you can also run `gradle -p android testDebugUnitTest` and `gradle -p android assembleDebug` instead of `cd android`.

## Run the app

1. After `adb install` prints `Success`, look at the emulator window. Swipe up from the bottom of the home screen to open the app list and tap the app icon.
2. After a code change, repeat only the build steps: `cargo ndk` if Rust code changed, then `gradle assembleDebug` in `android/`, then `adb install -r app/build/outputs/apk/debug/app-debug.apk`. The new APK replaces the old one and keeps its data.
3. If the app closes right after it opens, read the crash from the log. Clear the log, open the app again, then print the crashes:

```
adb logcat -c
adb logcat -b crash -d
```

For a wider view, run `adb logcat -d | grep -i -E "AndroidRuntime|UnsatisfiedLink|snotes"`. A line with `UnsatisfiedLinkError` means the native library is missing: see "Build the native library".

## Common errors

- `Directory ... does not contain a Gradle build`: you ran `gradle` in the repo root. Run `cd android` first.
- `JAVA_HOME is set to an invalid directory`: `~/.bashrc` points to a JDK folder that does not exist. Delete that `JAVA_HOME` line, or install Temurin 17 into `~/tools/jdk-17` as described in "Install Gradle 8.9", then open a new terminal.
- The build fails and "What went wrong" shows only a version such as `25.0.5.1`: Gradle is running on a JDK newer than 17. See "Install Gradle 8.9" for the JDK 17 and `JAVA_HOME` steps. A terminal that was opened before the `JAVA_HOME` line was added to `~/.bashrc` still uses the old Java: run `source ~/.bashrc` or open a new terminal, then `gradle --stop`.
- `gradle: command not found`: Gradle 8.9 is not installed or `~/.bashrc` was not reloaded. See "Install Gradle 8.9", then open a new terminal.
- `adb: no devices/emulators found`: no emulator is running, or `adb` is not on `PATH`. Start the emulator in Device Manager, or run `$ANDROID_HOME/emulator/emulator -avd <name>` in a separate terminal (names come from `$ANDROID_HOME/emulator/emulator -list-avds`), then run `adb devices` until it shows `device`. A successful `gradle assembleDebug` does not start an emulator; it only builds the APK. If `gradle assembleDebug` failed, there is no APK to install either.
- The app crashes on start in the emulator: the `x86_64` native library was not built. Run the `cargo ndk` command again, then `gradle assembleDebug`.

- `SDK location not found` or `ANDROID_HOME is not set`: `ANDROID_HOME` is missing in this terminal. Add the line from "Set up the Android SDK and emulator" to `~/.bashrc`, run `source ~/.bashrc`, then `gradle --stop`.
- `You have not accepted the license agreements of the following SDK components`: run the `sdkmanager --licenses` command from "Set up the Android SDK and emulator". If `cmdline-tools/latest` does not exist, install "Android SDK Command-line Tools (latest)" in SDK Manager first.
- The emulator window does not open, or Device Manager says it cannot start the device: check `/dev/kvm` as described in "Set up the Android SDK and emulator", and that virtualization is enabled in the BIOS.
- `adb devices` shows the emulator as `offline` or `unauthorized`: wait a minute, or run `adb kill-server` then `adb devices` again. If it stays offline, restart the emulator.
- `INSTALL_FAILED_NO_MATCHING_ABIS`: the emulator is not `x86_64`, or the APK has no `x86_64` library. Create an `x86_64` device and run the `cargo ndk` command again.
- `INSTALL_FAILED_UPDATE_INCOMPATIBLE`: the emulator has an app signed with another key. Remove it from the emulator only with `adb uninstall`, using the package name printed in the error, then install again. Never do this on a phone that holds a vault.

- `INSTALL_FAILED_VERSION_DOWNGRADE`: a local build is a development build with version name `0.0.0-dev` and version code 1 (the version normally comes from the Git tag, see `RELEASING.md`), so it is older than any released app already installed on the emulator. On the emulator only, run `adb uninstall app.snotes`, then `adb install` again. Never do this on a phone that holds a vault.

## Warnings

- Use an emulator with the `x86_64` image and Android 11 or newer.
- Android Studio has no Xiaomi or other vendor phone images; the emulator runs plain Android. To test a screen size, create a custom hardware profile in Device Manager (New Hardware Profile) with that phone's resolution and density. Vendor behavior (MIUI or HyperOS battery rules, own dialogs) can only be tested on a real phone, with fake data.
- Use fake data only. Never put a real vault or real notes into a development build.
- A local APK is signed with a debug key. It cannot update an app installed from a GitHub build, and a GitHub build cannot update it.
- A local build always reports version `0.0.0-dev` (version code 1), whatever the Git tag is. The version shown in the app on the emulator is therefore not the release number.
- Never uninstall the app on a phone that holds a vault. Uninstalling deletes the vault file.
