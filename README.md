# Universal IR Remote

An offline infrared remote for Android phones with an IR blaster, such as many Xiaomi and Redmi models.
On a phone or emulator without one, the app runs in Demo Mode and writes signals to an on-screen log.

## Get an APK without Android Studio

1. Create a new repository on github.com.
2. Unzip the project and upload everything **inside** the `UniversalIrRemote` folder, so that
   `settings.gradle.kts` sits at the top level of the repository.
3. Check that `.github/workflows/build-apk.yml` was uploaded. Some computers hide folders that start
   with a dot. If it is missing, choose **Add file > Create new file**, type that path as the name and
   paste the file's contents.
4. Open the **Actions** tab, wait for **Build APK** to finish, open the run and download
   `UniversalIrRemote-apk` at the bottom. Unzip it to get `app-debug.apk`.

## Build with Android Studio

1. **File > Open**, choose the `UniversalIrRemote` folder and wait for the Gradle sync to finish.
   If it complains about the Java version, set the Gradle JDK to 17 or 21 in
   **Settings > Build, Execution, Deployment > Build Tools > Gradle**.
2. On the phone, open **Settings > About phone** and tap the OS or MIUI version seven times.
3. In **Settings > Additional settings > Developer options**, turn on **USB debugging** and
   **Install via USB**. Xiaomi may ask you to sign in to a Mi account for the second one.
4. Connect the phone by USB, accept the prompt on its screen, choose it in Android Studio and press **Run**.

For a file you can share, use **Build > Build App Bundle(s) / APK(s) > Build APK(s)**. The result is
`app/build/outputs/apk/debug/app-debug.apk`.

## Install the APK on the phone

Copy the APK to the phone and open it in the Files app. Allow installs from that app when asked.

## Signed release builds

Create `keystore.properties` next to `settings.gradle.kts` and never commit it:

```
storeFile=my-release-key.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Then run `./gradlew assembleRelease`.

## Project structure

```
app/src/main/
├── assets/ir_codes.json      the code database
└── java/com/universalir/remote/
    ├── ir/                   protocol encoders, Pronto parser, IR blaster and Demo Mode
    │   └── ac/               builds whole AC state frames with checksums
    ├── domain/model/         remotes, buttons, AC state, macros
    ├── data/                 JSON catalogue, Room database, repositories, IrController
    ├── di/                   AppContainer, simple manual dependency injection
    └── ui/                   dashboard, pairing, remote, custom, components, navigation, theme
app/src/test/                 encoder tests against captured signals; checks every bundled code
```

## Add a brand or a code set

Edit `app/src/main/assets/ir_codes.json`. Quick Pair tries a brand's `codeSets` from top to bottom.

```json
{
  "id": "acme",
  "name": "Acme",
  "codeSets": [
    {
      "id": "acme-1",
      "name": "Acme TV",
      "protocol": "NEC",
      "address": "04",
      "confidence": "HIGH",
      "source": "where the codes came from",
      "buttons": {
        "POWER": "08",
        "INPUT": "SIRC15:97:23",
        "MUTE": "PRONTO:0000 006D ...",
        "HOME": "RAW:38000:9000,4500,560"
      }
    }
  ]
}
```

- Addresses and commands are hexadecimal.
- Protocols: `NEC`, `NECEXT`, `SAMSUNG32`, `SIRC12`, `SIRC15`, `SIRC20`, `RC5`, `RC6`, `RC6_SKY`, `RCA`, `XIAOMI`.
- Button names are listed in `domain/model/Appliance.kt`.
- AC sets need no buttons, only one of these protocols: `VOLTAS`, `DAIKIN`, `DAIKIN152`, `LG`, `LG2`,
  `BLUESTAR`, `LLOYD`, `TCL112`, `GREE`, `COOLIX`.

## Where the codes come from

Every set in `ir_codes.json` names its source and a confidence level.

- [Flipper-IRDB](https://github.com/Lucaslhm/Flipper-IRDB) (CC0): TVs, set-top boxes, fans, projectors, Lloyd AC
- [IRremoteESP8266](https://github.com/crankyoldgit/IRremoteESP8266): AC protocol documentation
- [Bluestar-AC-IR-codes](https://github.com/harshbhosale01/Bluestar-AC-IR-codes): Blue Star AC captures

No source had codes for Dish TV India, so that brand uses the Videocon d2h codes as a guess.
