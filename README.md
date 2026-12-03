# VariantHub

English | [简体中文](README.zh-CN.md)

An Android Studio plugin that builds several release APKs in one Gradle call. You pick apps and release
variants in one dialog, define signing once, and get a single zip with renamed APKs.

- Target IDE: Android Studio 2026.2.2 (AI-262), `since-build=262`, `until-build=262.*`
- Verified against: AGP 8.1.4 / Gradle 8.2 project (3 app modules, 15 release variants)
- The Gradle JDK for that project must match the project (AGP 8.x needs JDK 17); the plugin itself is built with JDK 25

## Install

1. Download `VariantHub-1.0.0.zip` from `build/distributions`.
2. Android Studio -> Settings -> Plugins -> gear icon -> Install Plugin from Disk...
3. Restart the IDE. The action appears in the Build menu and the Tools menu.

## Usage

1. Open the project and wait for Gradle Sync to finish.
2. Run **VariantHub: Batch Release APK Build...** from the Build menu.
3. **Apps and Variants**: tick the release variants you want. Rows come from the synced Android model.
4. **Signing**: create a profile or use Import from Project, run Test Signing, then choose a signing mode per app.
5. **Output and Packaging**: set the zip and entry name templates, output directory and options.
6. When the validation bar turns green, click **Start Build**.

Progress goes to the Run tool window (tab `VariantHub`), a log file under `<output>/logs`, and a result
dialog at the end.

## Screenshots

<img src="docs/screenshots/02-apps-and-variants-1200x760.png" width="720" alt="Apps and Variants">

**Apps and Variants** — pick release variants across modules; the footer shows the selection count.

<img src="docs/screenshots/03-signing-1200x760.png" width="720" alt="Signing">

**Signing** — signing profiles with validation, and a signing mode per app.

<img src="docs/screenshots/04-output-and-packaging-1200x760.png" width="720" alt="Output and Packaging">

**Output and Packaging** — zip and entry name templates with live preview, plus optional extras.

<img src="docs/screenshots/05-build-result-1200x760.png" width="720" alt="Build result">

**Build result** — size, SHA-256 and signature state for every APK; rerun failed variants.

<img src="docs/screenshots/01-menu-1200x760.png" width="520" alt="Menu entry">

**Menu entry** — available from the Build and Tools menus.

## Signing

Three modes per app:

| Mode | Behaviour |
|---|---|
| Use selected profile | Injects a `vhRelease` signing config through a generated Gradle init script. It overrides the release build type, including projects that already define one. |
| Reuse project release signing | No injection; the project build config is used as-is. |
| Allow unsigned | Unsigned APKs are accepted and packed. |

Import from Project reads `signingConfigs` from the Android model (keystore path and alias only). Passwords are
never imported; fill them in on the Signing tab.

Test Signing opens the keystore, checks the store password, the alias, the key password and the certificate
validity, and shows the certificate subject and days left.

## Output and packaging

| Option | Default | Notes |
|---|---|---|
| Zip name template | `{projectName}-{version}-{yyyyMMdd}-{HHmm}.zip` | Preview updates while typing |
| Entry name template | `{app}-{variant}-{versionName}.apk` | Duplicate names get `-2`, `-3` |
| Output directory | `<project>/build/varianthub` | |
| Continue on failure | on | Passes `--continue`; one failing variant does not stop the rest |
| Pack partial | on | If some variants fail, only successful APKs are packed and the zip gets a `-partial` suffix |
| Group by app | off | Prefixes entry names with `app/` |
| Collect mapping files | off | Adds `mappings/<app>-<variant>-mapping.txt` |
| Write SHA256SUMS.txt | off | Also writes `build-info.json` |
| Compression | STORED | APKs are already compressed; DEFLATED is available |
| Offline | off | Passes `--offline` |
| Verify signatures | off | Runs `apksigner verify` after the build when an Android SDK is found |

Template variables:

- Zip: `{projectName}` `{version}` `{buildType}` `{yyyyMMdd}` `{HHmm}` `{yyyyMMdd-HHmmss}` `{count}`
- Entry: `{app}` `{modulePath}` `{variant}` `{flavors}` `{buildType}` `{versionName}` `{versionCode}` `{applicationId}` `{index}`

`{version}` becomes `multi` when the selected APKs report different versions.

## Results

The result dialog lists each APK with size, SHA-256 and signature state, and offers Open Zip Folder,
Copy Zip Path, Copy SHA-256 and View Log. Variants that failed are listed separately; **Rerun Failed**
reopens the dialog with only those variants selected.

APKs are located through AGP `output-metadata.json`, so custom `outputFileName` values and split APKs work.
If a variant task failed, its old APK on disk is not used. APKs older than the build start are also skipped
unless the task was up to date.

## Security

- Passwords live in memory and, if "remember password" is checked, in the IDE PasswordSafe.
- Gradle receives them through a temporary properties file passed as `-Pvh.secretsFile`; the file and its
  directory are deleted after the build, on cancel, on exception, and through a JVM shutdown hook.
- Passwords never appear in the command line, the generated init script, `.idea/variantHub.xml`, the build log
  or the zip. Log lines are redacted against the passwords in use.
- The project `build.gradle` and `settings.gradle` are not modified.

## Settings and language

Settings are stored in `.idea/variantHub.xml` (templates, output options, profiles without passwords, signing
mode per app, last selection). Passwords are not part of that file.

The UI follows the IDE language setting. The base bundle is English; `VariantHubBundle_zh_CN.properties`
provides Chinese. A Chinese IDE shows Chinese strings, an English IDE shows English strings, regardless of the
operating system locale.


## Links

- Repository: https://github.com/LiuPack/VariantHub
- Issues / feedback: https://github.com/LiuPack/VariantHub/issues
- License: MIT (see `LICENSE`)

## Known limitations

- Release build type only; no AAB, dynamic feature, Kotlin Multiplatform or test-only modules.
- Does not trigger Gradle Sync; the plugin reports the missing model and asks you to sync.
- No zip signing or encryption, no APK alignment, no version bumping.
- Dependency conflicts inside the target project are reported as build failures; the plugin does not edit the project.
- One Gradle root per IDE project; composite builds are not handled.

## Build from source

```bash
# Windows (MSYS bash). Use gradlew.bat there; the sh wrapper mangles paths.
export JAVA_HOME="D:/soft/JetbrainsTools/Android Studio/jbr"   # JDK 25
./gradlew.bat test
./gradlew.bat buildPlugin      # build/distributions/VariantHub-<version>.zip
./gradlew.bat verifyPlugin     # downloads the target IDE on first run
./gradlew.bat runIde           # sandbox Android Studio
```

Optional end-to-end check against a real project (injects a test keystore, builds one variant):

```bash
./gradlew.bat test --tests "*GradleE2ESmokeTest*" \
  -PvhE2eProject=D:/samples/sample-android \
  -PvhE2eTask=:appTwo:assemblefreeRelease \
  -PvhE2eJavaHome=D:/Android/Jdk
```

The last `verifyPlugin` run reported the plugin as Compatible with AI-262, with two scheduled-for-removal API
usages and one deprecated API usage (reported as warnings; the target IDE is pinned to 262).

## Layout

```
src/main/kotlin/org/liupack/varianthub/
  action/      menu action
  build/       command line, process runner, output parser, APK locator, build plan
  discovery/   the only package that touches com.android.tools.idea.*
  model/       domain types, one per file
  packaging/   name templates, sanitizing, zip writer, extras
  settings/    .idea/variantHub.xml persistence
  signing/     profiles, keystore validation, init script, secrets file
  ui/          dialog, three tabs, background task, result dialog, console
  util/        redaction, paths, SHA-256
  VariantHubBundle.kt
```

Implementation notes and the phase log are in `docs/TASKS.md` (Chinese).