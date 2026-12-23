# Ludom VPN for Android

**Author** PotatoRui

A WireGuard client for Android 14 and later. Select a server manually or connect using the lowest median ping.

## Run the preview

1. Download the debug-signed LudomVPN.apk from [Releases](https://github.com/ludomtechnologies/ludom-vpn-android/releases).
2. Use the opening sign-in screen with an active Ludom VPN client account. If an existing tunnel is running, disconnect it first. Servers come from the superadmin dashboard.
3. Select a server and choose Connect, or choose Best ping. Approve the Android VPN prompt on first use.
4. Disconnect before switching servers. If the endpoint blocks ping, select it manually.

The app creates a local WireGuard device key for each account and sends only its public key to enroll on the selected server. The app saves the session token encrypted with Android Keystore and restores it after restart. Sign out under Settings to remove it. The session expires after 30 days of API inactivity or earlier if access ends. Your password is never saved by the app. Old imported profiles are ignored. Verify the handshake separately from ping.

## Connection and servers

Tap the connection ring to connect or disconnect. The timer and totals are for the current tunnel session. Download and upload speeds use changes in WireGuard byte counters sampled about once per second while the home screen is visible. Units are decimal bytes. Select the location to browse servers, or use Best ping to test and connect.

Search by name or country, star favorites and sort by ping. Refresh the server list from Select location or Settings. Disconnect before signing out.

Connected indicates the local tunnel is enabled. The timer measures tunnel time. Verify the remote handshake separately. Country flags are from flag-icons under the license in FLAG-LICENSE.txt.

## Updates

The app checks this repository's main branch for a signed update.txt on launch. Use Check for updates to retry. A newer build prompts before downloading the matching GitHub release asset. The app verifies the notice signature and the file's SHA-256 digest. Offline checks never block VPN startup. Versions before 0.2 require one manual upgrade.

Disconnect before updating. Android may ask you to allow installs from this app and confirm installation. The APK must have a higher version code, the same package name and the same signer.

## Build and test

Use Windows PowerShell, JDK 17, Android SDK platform 36 and Build Tools 35.0.0. Set JAVA_HOME and ANDROID_HOME to your local JDK and SDK directories. The build uses curl.exe and tar.exe to fetch and unpack pinned dependencies. It creates a local debug keystore under build/ and verifies the APK signature.

```powershell
.\build.ps1
& "$env:JAVA_HOME\bin\javac.exe" -d build/test Test.java Traffic.java Latency.java Updates.java
& "$env:JAVA_HOME\bin\java.exe" -ea -cp build/test com.ludom.vpn.Test
```

The tests check ping parsing, missing replies, outliers and ties. Use a physical Android device to verify tunnel connectivity. Independently generated signing keys cannot update a previously installed APK in place.

## Dependencies

- [WireGuard Android tunnel](https://github.com/WireGuard/wireguard-android) 1.0.20260102
- [AndroidX Collection](https://developer.android.com/jetpack/androidx/releases/collection) 1.1.0

These dependencies retain their respective licenses. Use a private release signing key for production distribution.


## Publishing updates

1. Increment Android versionCode and versionName in AndroidManifest.xml. Build with the same private APK signing key.
2. On the signing workstation, run `./sign-update.ps1 -Code 8 -Tag v0.5.0-preview.3` with the actual build number and tag. This requires the original DPAPI-protected update signing key. Keep it outside Git.
3. Run the tests above with `--release` appended to the test invocation to verify the exact signed asset. Locally rebuilt binaries can differ.
4. Upload LudomVPN.apk to the corresponding GitHub release. Verify availability before publishing the signed update.txt on main. Run the tests with `--live` to check the published feed.
