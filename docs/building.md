# Building evilo

## Configuration

- [`gradle/libs.versions.toml`](../gradle/libs.versions.toml): dependency, compiler, JDK, and Android SDK versions.
- [`project.properties`](../project.properties): app identity, release version, and iOS deployment target.
- [`gradle.properties`](../gradle.properties) and [`gradle-wrapper.properties`](../gradle/wrapper/gradle-wrapper.properties): Gradle settings and distribution.
- [`evilo-ios/Configuration/Config.xcconfig`](../evilo-ios/Configuration/Config.xcconfig): Xcode signing and shared property mappings.

App builds need the existing official public key, supplied via `EVILO_PUBLIC_KEY_HEX` or `~/.evilo/signing/public.key`. See [Plugin signing keys](plugin-key-setup.md) for setup and overrides. App builds do not generate keys or read a private key.

## Manual commands

Use JDK 21. Android builds also need the Android SDK level in the version catalog. For iOS, open `evilo-ios/iosApp.xcodeproj` in Xcode on macOS; it invokes `:evilo-app:embedAndSignAppleFrameworkForXcode`. See [browser deployment](application-architecture.md#browser-worker-and-deployment) for web requirements.

| Operation | Command |
| --- | --- |
| Android debug APK | `./gradlew :evilo-android:assembleDebug` |
| Desktop compilation | `./gradlew :evilo-desktop:compileKotlin` |
| Run desktop app | `./gradlew :evilo-desktop:run` |
| Web Wasm distribution | `./gradlew :evilo-web:wasmJsBrowserDistribution` |
| Web JS distribution | `./gradlew :evilo-web:jsBrowserDistribution` |
| iOS simulator framework (on macOS) | `./gradlew :evilo-app:linkDebugFrameworkIosSimulatorArm64` |
| Core JVM tests | `./gradlew :evilo-core:jvmTest` |
| App JVM tests | `./gradlew :evilo-app:jvmTest` |
| Plugin SDK JVM tests (in `evilo-library`) | `./gradlew :jvmTest` |
