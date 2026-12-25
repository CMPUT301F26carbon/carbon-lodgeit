# Releasing

How to build a version of LodgeIt to install on phones or hand in.

## 1. Before you build
- [ ] `master` is green: the unit, UI and Firestore workflows all pass.
- [ ] The Firebase project has the latest rules and indexes from `docs/` published
      ([FIREBASE_SETUP.md, steps 5 and 6](FIREBASE_SETUP.md#5-publish-the-security-rules)).
- [ ] `google-services.json` for the right Firebase project is in `app/`.

## 2. Set the version
In `app/build.gradle.kts`, under `defaultConfig`:
* raise `versionCode` by 1 (Android uses it to tell versions apart), and
* set `versionName` to the new version, for example `"1.1"`.

## 3. Build
**For testing (debug):**
```bash
./gradlew :app:assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

**Release:** `./gradlew :app:assembleRelease` removes unused code, so the APK is smaller. Shrinking
can break an app in ways other tests miss, so the UI workflow also opens this build on an emulator,
and step 5 below should be done with it, not the debug build.

**Signed release:** in Android Studio, choose **Build → Generate Signed App Bundle or APK**, then
**APK**, and create or pick a keystore. Keep the keystore and its passwords out of the repository:
every later update must be signed with the same key.

### Build an APK on GitHub
**Actions → Build APK → Run workflow** builds any branch, tag or commit in a few minutes, without
Android Studio. Open the finished run on the phone, signed in to GitHub, and download the APK under
**Artifacts**. It installs over the last one and keeps you signed in, even when you go back to an
older version, because every build has the same key and a higher number.

**To send a version to everyone,** tick **Tell everyone** when you run it. The APK becomes a GitHub
release, and the app offers it to every phone the next time it opens. Do this only for a version you
have tested. The repository is public, so anyone can download a published APK and use it with your
Firebase project. An APK built without the tick is offered to nobody.

Set it up once:

1. Make the key, on your own computer and outside the repository:
   ```bash
   keytool -genkeypair -keystore lodgeit.jks -alias lodgeit -keyalg RSA -keysize 4096 -validity 10000
   ```
   Back up the file and its password somewhere safe. If they are lost, everyone has to uninstall
   once to move to a new key.
2. In **GitHub → Settings → Secrets and variables → Actions**, add:
   * `KEYSTORE_BASE64`: the key file as text (`base64 -w0 lodgeit.jks`; on Windows PowerShell,
     `[Convert]::ToBase64String([IO.File]::ReadAllBytes("lodgeit.jks"))`)
   * `KEYSTORE_PASSWORD`: its password
   * `GOOGLE_SERVICES_JSON`: the contents of your `google-services.json`
3. Uninstall the Android Studio copy from each phone one last time, since it has another key.

A build is only as compatible as its code: an older version still talks to today's Firebase, so it
can miss newer data or be refused by newer security rules. Builds from Android Studio have a
different key and can't be mixed with these on one phone.

## 4. Install
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
Or copy the APK to the phone and open it (allow installing from unknown sources when asked).

## 5. Check it on a real phone
- [ ] Sign up, sign out, and sign back in with "Trust this device".
- [ ] Create a campsite and a lottery as an owner, and join it as an entrant on another phone.
- [ ] Close registration, let the draw run, and book as the winner.
- [ ] A notification pops up for the result, and tapping it opens the lottery.
- [ ] Send a chat message both ways.

## 6. Tag it
After the release pull request merges, tag the merge commit:
```bash
git tag -a v1.1 -m "LodgeIt 1.1"
git push origin v1.1
```
