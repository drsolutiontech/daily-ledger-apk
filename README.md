# The Daily Ledger — Android WebView APK

A native Android shell (Kotlin + WebView) that runs your Laravel site full-screen,
with the **app itself handling the "no connection" display** instead of the
browser's default error page.

## What the app does

| Situation | Behaviour |
|---|---|
| App opens first time | Asks you to enter the server address manually, then remembers it |
| App opens afterwards | Loads the saved server address automatically |
| PC IP address changed | Offline screen has **Change server address** — enter the new address without rebuilding |
| No internet / server unreachable | Branded offline screen (icon, message, **Try again** button) |
| Page loading | Thin green progress bar at the top |
| Pull down anywhere | Refreshes the page (or shows the offline screen if still offline) |
| Tap a WhatsApp / YouTube / other-domain link | Opens in the external app/browser |
| Tap an upload button (post images, avatar…) | Native file picker — multiple image selection supported |
| Android Back button | Goes back in WebView history; exits the app at the root |
| Login sessions | Cookies persist between visits |

## Option A — fastest: drop files into a new Android Studio project

1. Install **Android Studio** (free) — it brings its own JDK + SDK.
2. **New Project → Empty Views Activity**
   - Name: `Daily Ledger`, Package: `com.dailyledger.app`, Min SDK: **26**, Language: **Kotlin**
3. Copy/replace these files from this folder into the generated project:
   - `app/src/main/java/com/dailyledger/app/MainActivity.kt`
   - `app/src/main/res/layout/activity_main.xml`, `layout_offline.xml`, and `layout_server_setup.xml`
   - `app/src/main/res/values/strings.xml`, `colors.xml`, `themes.xml`
   - `app/src/main/res/drawable/ic_launcher_foreground.xml`
   - `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml`
   - `app/src/main/res/xml/network_security_config.xml`
   - Merge the permissions/theme entries from `AndroidManifest.xml` into your generated one (or replace it wholesale)
4. In `app/build.gradle.kts` make sure these dependencies exist (the template already has the first two):
   ```kotlin
   implementation("androidx.core:core-ktx:1.13.1")
   implementation("androidx.appcompat:appcompat:1.7.0")
   implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
   ```
5. **Build → Build APK(s)** → install `app-debug.apk` on your phone (allow "Install via unknown apps" when prompted).
6. When the app first runs, enter the server address in the app itself (see "Pointing the app at your site" below). There is nothing to hardcode.

## Option B — use this folder as the project

1. If you have Gradle installed: `cd daily-ledger-apk && gradle wrapper --gradle-version 8.7 --distribution-type bin`
   *(Android Studio can also generate the wrapper when you open the folder.)*
2. Open the folder in Android Studio, let it sync, then **Build → Build APK(s)**.

## Pointing the app at your site

The address is entered manually inside the app and saved on the phone — no
code edit or rebuild is needed when it changes.

1. **First launch:** the “Enter server address” screen appears. Type the
   address and tap **Save and open**.
2. **Later launches:** the saved address loads automatically.
3. **Address changed** (for example, your PC got a new Wi-Fi IP): when the
   offline screen appears, tap **Change server address**, enter the new
   address, and tap **Save and open**.

| Target | Address to enter | Notes |
|---|---|---|
| **Production (recommended)** | `https://www.yourdomain.com/` | Use your real HTTPS domain |
| Android emulator (local dev) | `http://10.0.2.2:8000/` | Run `php artisan serve --host=0.0.0.0 --port=8000` on your PC first |
| Physical phone (local dev) | `http://192.168.1.100:8000/` | Replace with your PC's current Wi-Fi IPv4 address; phone and PC on the same Wi-Fi; allow PHP through Windows Firewall |

`127.0.0.1` only works when the app runs on the same machine as the server
(PC browser, or an emulator on that PC). On a physical phone it means the
phone itself.

## Testing the offline screen

1. Open the app with your phone on Wi-Fi, enter the server address on first launch — site loads.
2. Turn on **Airplane mode**, pull-to-refresh (or kill + reopen the app).
3. You should see the branded *"No internet connection"* screen with **Try again** and **Change server address** — not a browser error.
4. Turn connection back on, tap **Try again** — the site reloads.
5. To simulate an IP change, tap **Change server address**, enter a different address, and save — the app uses it immediately.

## Notes

- **Release builds:** Build → Generate Signed Bundle/APK for a Play-ready build (create a keystore and keep it safe). The debug APK is fine for sideloading/testing.
- `minSdk 26` (Android 8+) keeps the adaptive launcher icon simple.
- Cleartext HTTP is permitted in this build because the server address is typed in at runtime and a local PC address can change; prefer HTTPS for a public production site.
- Play Store may flag pure WebView wrappers under its "minimum functionality" policy — sideloading/sending the APK directly avoids that entirely. If you later want it Play-safe, add push notifications (FCM) and a native home screen.
- To change the launcher icon, replace `ic_launcher_foreground.xml` (or right-click `res` → New → Image Asset in Android Studio).
