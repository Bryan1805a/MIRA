# Run MIRA from the ZIP

You don't need GitHub. MIRA's backend and database run in Docker on your computer. Use either the Android Studio emulator or a USB-connected Android phone.

## 1. Install and open

1. Extract the ZIP to a normal folder. The project root is the folder containing `docker-compose.yml`.
2. Install and start **Docker Desktop**.
3. Install **Android Studio**. Open the extracted `android` folder as the project. In **Tools → SDK Manager**, install **Android SDK Platform 37** and **Android SDK Platform-Tools**, and accept any SDK components Android Studio requests during Gradle sync. If using an emulator, also install the **Android Emulator** and create a virtual device in **Device Manager**.

The first build needs internet access to download dependencies and Docker images.

## 2. Start the local backend

In **PowerShell**, from the folder containing `docker-compose.yml`:

```powershell
if (-not (Test-Path .env.local)) {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    Set-Content -Encoding ascii .env.local ("MIRA_LOCAL_JWT_SECRET_BASE64=" + [Convert]::ToBase64String($bytes))
}

docker compose --env-file .env.local --profile local up -d --build --wait
```

On macOS or Linux, use `[ -f .env.local ] || printf 'MIRA_LOCAL_JWT_SECRET_BASE64=%s\n' "$(openssl rand -base64 32)" > .env.local` to create the file, then run the same `docker compose` command.

Open <http://127.0.0.1:8080/actuator/health> on your computer. Wait for `"status":"UP"` before running the app.

## 3. Run the app

**Option A — Android Studio emulator:** Select your virtual device in Android Studio and click **Run ▶**. The debug app connects to your computer automatically through `10.0.2.2`.

**Option B — Android phone over USB:** Enable **USB debugging** in Developer options, connect the phone with a data cable, and accept the debugging prompt. From the project root in PowerShell:

```powershell
adb devices
adb -d reverse tcp:8080 tcp:8080
cd android
.\gradlew.bat -PmiraLocalDevice=true installDebug
```

If `adb` isn't found, use `adb.exe` from the Android SDK's `platform-tools` folder. On macOS or Linux, use `./gradlew` instead of `.\gradlew.bat`. The phone should show as `device` in `adb devices`; if it shows `unauthorized`, unlock it and accept the prompt. Rerun `adb -d reverse tcp:8080 tcp:8080` if the USB connection is lost.

If the Gradle command can't find Java, set `JAVA_HOME` to Android Studio's bundled `jbr` folder before rerunning it. On a standard Windows install, use `$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'`.

Open **MIRA** and register a new account. Accounts and chats are stored in the local Docker database. The default setup gives a fixed demo reply, so you can try the app without an API key.

## Optional: Enable real DeepSeek replies

Add these lines to your own `.env.local`, below the existing JWT secret:

```dotenv
MIRA_LOCAL_BACKEND_PROFILE=local
MIRA_LOCAL_DEEPSEEK_API_KEY=your-own-DeepSeek-key
```

From the project root, run `docker compose --env-file .env.local --profile local up -d --wait`. No Android rebuild is needed. DeepSeek requires internet access.

To stop MIRA, run `docker compose --env-file .env.local --profile local down` from the project root. Your local database is kept.

## Before sending the ZIP

Zip a clean copy of the folder with `docker-compose.yml`, `android/`, `backend/`, and this guide. Keep the Gradle and Maven wrapper files, including `backend/.mvn/`. Leave out `.env`, `.env.local`, other private `.env.*` files, `.android_keys/`, signing files or passwords, `.git/`, `android/local.properties`, and generated `.gradle/`, `build/`, and `target/` folders. Your friend creates their own `.env.local` and Android Studio will set up their SDK path.
