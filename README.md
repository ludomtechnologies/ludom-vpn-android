# Ludom VPN for Android

A WireGuard client for Android 14 and later. Select a server manually or connect using the lowest median ping.

## Run the preview

1. Download the debug-signed LudomVPN.apk from [Releases](https://github.com/ludomtechnologies/ludom-vpn-android/releases).
2. Import trusted WireGuard client .conf files. Use a distinct filename per server and one peer per file.
3. Select a server and choose Connect, or choose Best ping. Approve the Android VPN prompt on first use.
4. Disconnect before switching servers. If the endpoint blocks ping, select it manually.

This preview uses file imports. Website login and automatic account enrollment are separate. Profiles contain private keys and are stored in private app preferences with backups disabled. Never commit profiles or signing keys.

## Build and test

Use Windows PowerShell, JDK 17, Android SDK platform 36 and Build Tools 35.0.0. Set JAVA_HOME and ANDROID_HOME to your local JDK and SDK directories. The build uses curl.exe and tar.exe to fetch and unpack pinned dependencies. It creates a local debug keystore under build/ and verifies the APK signature.

```powershell
.\build.ps1
& "$env:JAVA_HOME\bin\javac.exe" -d build/test Test.java Latency.java
& "$env:JAVA_HOME\bin\java.exe" -ea -cp build/test com.ludom.vpn.Test
```

The tests check ping parsing, missing replies, outliers and ties. Use a physical Android device to verify tunnel connectivity. Independently generated signing keys cannot update a previously installed APK in place.

## Dependencies

- [WireGuard Android tunnel](https://github.com/WireGuard/wireguard-android) 1.0.20260102
- [AndroidX Collection](https://developer.android.com/jetpack/androidx/releases/collection) 1.1.0

These dependencies retain their respective licenses. Use a private release signing key for production distribution.
