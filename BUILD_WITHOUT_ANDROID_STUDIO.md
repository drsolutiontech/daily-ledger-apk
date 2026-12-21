# Build the APK without Android Studio (using GitHub Actions)

Your PC will only be used as a web browser. GitHub's computers will install Java,
the Android SDK, and Gradle, then compile the APK for you — nothing heavy is
downloaded to your PC.

## No website address needs to be edited before building

The app asks for the server address when it runs and remembers it on the phone:

- **First launch:** enter the address on the “Enter server address” screen.
- **Later launches:** the saved address opens automatically.
- **PC IP address changed:** open the app, wait for the offline screen, tap
  **Change server address**, enter the new address, and tap **Save and open**.

Examples:

| Where the app runs | Address to enter |
|---|---|
| Physical phone, site served from your PC | `http://192.168.1.100:8000/` — replace `192.168.1.100` with the current Wi-Fi IPv4 address of your PC |
| Android emulator on your PC | `http://10.0.2.2:8000/` |
| Live production site | `https://www.yourdomain.com/` |

On the PC, serve Laravel with:

```bash
php artisan serve --host=0.0.0.0 --port=8000
```

`127.0.0.1` on a physical phone means the phone itself, not your PC. For a
physical phone, the PC and phone must be on the same Wi-Fi network, and Windows
Firewall may need to allow PHP/public network access.

## Step 1 — Create a GitHub repository

1. Go to <https://github.com> and sign in (create a free account if needed).
2. Click **New repository**.
3. Name it `daily-ledger-apk`.
4. Choose **Public** (simplest; GitHub Actions minutes are free for public repos)
   or Private.
5. Click **Create repository**.

## Step 2 — Upload the project files

1. Extract the ZIP on your PC.
2. Open the extracted `daily-ledger-apk` folder.
3. On the GitHub repository page, click **uploading an existing file**
   (or **Add file → Upload files**).
4. Select/drag **everything inside** the `daily-ledger-apk` folder —
   `app`, `.github`, `build.gradle.kts`, `settings.gradle.kts`, etc.

   > Important: upload the *contents* of the folder, not the folder itself.

   If the hidden `.github` folder does not upload through the browser, create it
   manually instead:
   **Add file → Create new file**, path `.github/workflows/build-apk.yml`, then
   paste the contents of the included `build-apk.yml` file and commit.

5. Commit the files to the `main` branch.

## Step 3 — Let GitHub build the APK

1. Open the repository's **Actions** tab.
2. You should see **Build Daily Ledger APK**.
3. If it did not start automatically, open it and click **Run workflow**.
4. Wait a few minutes until the build shows a green tick.

## Step 4 — Download and install the APK

1. Open the successful build run.
2. Scroll to **Artifacts** and download `daily-ledger-apk-debug`.
   (GitHub delivers it as a ZIP — extract it to get `app-debug.apk`.)
3. Send `app-debug.apk` to your phone (USB cable, email, WhatsApp to yourself, etc.).
4. On the phone, tap the APK and allow installation from that source when prompted.
5. Open **The Daily Ledger** app.
6. On the first launch, enter the server address and tap **Save and open**:
   - physical phone: your PC Wi-Fi address, e.g. `http://192.168.1.100:8000/`
   - emulator: `http://10.0.2.2:8000/`
   - production: your real `https://...` domain

## Test the offline screen and changing the PC IP address

1. Load the app while connected.
2. Turn on **Airplane mode**.
3. Kill and reopen the app, or pull down to refresh.
4. The branded “No internet connection” screen should appear with **Try again**
   and **Change server address**.
5. Turn the connection back on and tap **Try again** — the site reloads.
6. If your PC address changed, tap **Change server address**, enter the new
   address, and tap **Save and open**. No rebuild is needed.

## Notes

- This produces a **debug-signed APK**, which is fine for personal installation
  and sharing the APK file directly.
- A Play Store release build would later need your own signing keystore and a
  signed release configuration.
- GitHub build artifacts are temporary (about 90 days). Download the APK after
  each successful build and keep your copy.
- Changing the saved server address happens inside the installed app, so a
  new APK build is not needed when your PC IP address changes.
