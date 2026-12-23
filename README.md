# Ludom VPN for Android

**Author** PotatoRui

A WireGuard client for Android 14 and later. Select a server manually or connect using the lowest median ping.

## Run the preview

1. Download the debug-signed LudomVPN.apk from [Releases](https://github.com/ludomtechnologies/ludom-vpn-android/releases).
2. Import trusted WireGuard client .conf files. Use a distinct filename per server and one peer per file.
3. Select a server and choose Connect, or choose Best ping. Approve the Android VPN prompt on first use.
4. Disconnect before switching servers. If the endpoint blocks ping, select it manually.

This preview uses file imports. Website login and automatic account enrollment are separate. Profiles contain private keys and are stored in private app preferences with backups disabled. Never commit profiles or signing keys.

## Connection and servers

Open Servers to import profiles, search by name or country, and star favorites. Use an uppercase two-letter country prefix, for example PH - Manila.conf, to display a flag. Tap the sort control to cycle through country, favorites and ping. The lightning button tests all imported endpoints and connects to the best responder. Customize contains profile management and update checks.

Connected indicates the local tunnel is enabled. The timer measures tunnel time. Verify the remote handshake separately. Country flags are from flag-icons under the license in FLAG-LICENSE.txt.

## Updates

The app checks this repository's main branch for a signed update.txt on launch. Use Check for updates to retry. A newer build prompts before downloading the matching GitHub release asset. The app verifies the notice signature and the file's SHA-256 digest. Offline checks never block VPN startup. Versions before 0.2 require one manual upgrade.

Disconnect before updating. Android may ask you to allow installs from this app and confirm installation. The APK must have a higher version code, the same package name and the same signer.

## Build and test

Use Windows PowerShell, JDK 17, Android SDK platform 36 and Build Tools 35.0.0. Set JAVA_HOME and ANDROID_HOME to your local JDK and SDK directories. The build uses curl.exe and tar.exe to fetch and unpack pinned dependencies. It creates a local debug keystore under build/ and verifies the APK signature.

```powershell
.\build.ps1
& "$env:JAVA_HOME\bin\javac.exe" -d build/test Test.java Latency.java Updates.java
& "$env:JAVA_HOME\bin\java.exe" -ea -cp build/test com.ludom.vpn.Test
```

The tests check ping parsing, missing replies, outliers and ties. Use a physical Android device to verify tunnel connectivity. Independently generated signing keys cannot update a previously installed APK in place.

## Dependencies

- [WireGuard Android tunnel](https://github.com/WireGuard/wireguard-android) 1.0.20260102
- [AndroidX Collection](https://developer.android.com/jetpack/androidx/releases/collection) 1.1.0

These dependencies retain their respective licenses. Use a private release signing key for production distribution.


## Publishing updates

1. Increment Android versionCode and versionName in AndroidManifest.xml. Build with the same private APK signing key.
2. On the signing workstation, run `./sign-update.ps1 -Code 4 -Tag v0.3.0-preview.2` with the actual build number and tag. This requires the original DPAPI-protected update signing key. Keep it outside Git.
3. Run the tests above with `--release` appended to the test invocation to verify the exact signed asset. Locally rebuilt binaries can differ.
4. Upload LudomVPN.apk to the corresponding GitHub release. Verify availability before publishing the signed update.txt on main. Run the tests with `--live` to check the published feed.
