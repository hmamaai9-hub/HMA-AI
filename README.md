# HMA AI — Android Movie & Video Recap Studio

Bilingual (Burmese & English) Android app built with Kotlin, Jetpack Compose, Material 3, Media3, Room, and Firebase (AI Logic, Auth, Firestore, App Check) for importing videos/links, generating AI recap scripts, synthesizing Burmese/English voiceovers, editing timelines, and exporting MP4/SRT/WAV deliverables.

---

## GitHub Release & APK Download (မြန်မာ / English)

### For Users (APK ဒေါင်းလုဒ်ဆွဲရန်)
1. Open the **Releases** page of this GitHub repository to download the latest `HMA-AI-<version>-release.apk` (or `HMA-AI-<version>-debug.apk` for testing).
   *(GitHub ၏ **Releases** စာမျက်နှာမှ နောက်ဆုံးထွက် APK ကို ဒေါင်းလုဒ်ဆွဲပြီး Android ဖုန်းတွင် ထည့်သွင်းအသုံးပြုနိုင်ပါသည်။)*
2. For unreleased branch builds, open the **Actions** tab, select the latest **Build HMA AI APK & Release** run, and download the **Artifacts** (`HMA-AI-debug-apk` or `HMA-AI-release-bundle`).

---

## Publishing a GitHub Release (Release အသစ်တင်နည်း)

Every push automatically runs the full unit + Robolectric test suite (`:app:testDebugUnitTest`) and builds the Debug APK (plus Signed Release APK & AAB when signing secrets are configured).

### Method A: Push a Version Tag (အလိုအလျောက် Release တင်ရန်)
```bash
git tag v1.0.0
git push origin v1.0.0
```
Pushing any `v*` tag automatically publishes a GitHub Release containing:
- `HMA-AI-<tag>-debug.apk`
- `HMA-AI-<tag>-release.apk` *(when release signing secrets are configured)*
- `HMA-AI-<tag>-release.aab` *(when release signing secrets are configured)*

### Method B: Manual Trigger from GitHub UI (Browser/ဖုန်းမှ တိုက်ရိုက် Release တင်ရန်)
1. Go to **Actions > Build HMA AI APK & Release > Run workflow**.
2. Check **Publish a GitHub Release with APK/AAB assets** (`publish_release = true`).
3. Optionally enter a version tag such as `v1.0.0` (leave empty to auto-name `v1.0-build-<run_number>`).
4. Click **Run workflow**.

---

## Setting Up Signed Release APK & AAB (Release Keystore ပြင်ဆင်နည်း)

The Gradle release signing config expects a keystore using **`upload`** as the key alias (`keyAlias = "upload"`).

### 1. Create an Upload Keystore (Keystore အသစ်ဖန်တီးရန်)
```bash
keytool -genkeypair -v -keystore my-upload-key.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
```
> Keep `my-upload-key.jks` private on your machine. It is ignored by `.gitignore` and must never be committed to Git.

### 2. Encode the Keystore to Base64
- **Linux / macOS:**
  ```bash
  base64 -w 0 my-upload-key.jks   # macOS: base64 -i my-upload-key.jks | tr -d '\n'
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks"))
  ```

### 3. Add GitHub Repository Secrets
Open **GitHub Repository > Settings > Secrets and variables > Actions > New repository secret** and add these 3 secrets:

| Secret Name | Value |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Base64 string of `my-upload-key.jks` |
| `STORE_PASSWORD` | Your keystore password |
| `KEY_PASSWORD` | Your `upload` key password |
| `GOOGLE_SERVICES_JSON_BASE64` *(Optional)* | Base64 string of `app/google-services.json` if excluded from Git (for Google Sign-In / Firebase in CI builds) |

### 4. Register Release Key Fingerprints in Firebase Console
For **Google Sign-In**, **Firestore Cloud Sync**, and **Firebase App Check** to work in signed **Release** APKs:
1. Inspect your release keystore fingerprints:
   ```bash
   keytool -list -v -keystore my-upload-key.jks -alias upload
   ```
2. Copy the **SHA-1** and **SHA-256** fingerprints into **Firebase Console > Project Settings > Your apps (`com.aistudio.hmaai.kqmxzv`) > Add fingerprint**.
3. If `google-services.json` is updated after adding OAuth fingerprints, replace `app/google-services.json` and commit the update.

---

## Local Build in Android Studio (ကွန်ပျူတာဖြင့် Build ထုတ်လိုပါက)

- **Requirements:** Android Studio with **JDK 21** and **Android SDK Platform 36 (`android-36.1`)** + **Build Tools 36.0.0**.
- **Debug Keystore Setup:** Before syncing or building `debug` locally, decode the bundled helper keystore in the project root:
  - **Linux / macOS:** `base64 -d debug.keystore.base64 > debug.keystore`
  - **Windows (PowerShell):** `[IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content -Raw debug.keystore.base64)))`
- **Local Verification Commands:**
  ```bash
  ./gradlew :app:testDebugUnitTest --console=plain
  ./gradlew :app:lintDebug --console=plain
  ./gradlew :app:assembleDebug --console=plain
  ```
