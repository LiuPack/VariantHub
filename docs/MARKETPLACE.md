# Marketplace 文案（English listing copy）

> 复制到 JetBrains Marketplace 对应字段。Short description 不超过 190 字符。

## Short description

Build multiple release APKs in one Gradle call, with signing and one-click zip packaging.

## Long description

```html
<p><b>VariantHub</b> builds several release APKs in a single Gradle invocation inside Android Studio.
Pick apps and release variants in one dialog, define and validate signing once, and get one zip
with renamed APKs.</p>

<h3>Why it exists</h3>
<ul>
  <li>Running assemble tasks one by one is slow and error prone on multi-module projects.</li>
  <li>Signing configuration is usually duplicated across modules or left to the release pipeline.</li>
  <li>Collecting APKs and renaming them by version is manual work.</li>
</ul>

<h3>Features</h3>
<ul>
  <li>Multi-select apps and release variants from the synced Android model</li>
  <li>Signing profiles with keystore validation and a test-signing action</li>
  <li>Three signing modes per app: inject a profile, reuse project signing, or allow unsigned</li>
  <li>All selected assemble tasks run in one Gradle call, with --continue by default</li>
  <li>APKs located through AGP output-metadata.json, so custom file names and split APKs work</li>
  <li>Rename entries by template and pack into one zip; partial results get a -partial suffix</li>
  <li>Optional mapping files, SHA256SUMS.txt and build-info.json</li>
  <li>Result dialog with size, SHA-256 and signature state; rerun failed variants</li>
</ul>

<h3>Security</h3>
<ul>
  <li>Passwords live in memory and, optionally, in the IDE PasswordSafe.</li>
  <li>Gradle receives them through a temporary properties file deleted after the build,
      on cancel, on exception and on IDE shutdown.</li>
  <li>Passwords never appear in the command line, generated init script, settings XML, logs or the zip.</li>
  <li>The project build.gradle and settings.gradle are not modified.</li>
</ul>

<h3>Requirements</h3>
<ul>
  <li>Android Studio 2026.2 (AI-262) or a compatible build; since-build 262.</li>
  <li>The project's Gradle JDK must match the project (AGP 8.x needs JDK 17).</li>
  <li>Release build type only; no AAB or dynamic features.</li>
</ul>
```

## Links

- Support URL: https://github.com/LiuPack/VariantHub
- Issue Tracker: https://github.com/LiuPack/VariantHub/issues
- License: VariantHub Non-Commercial License 1.0 (see LICENSE); commercial use requires written permission
- Price: Free

## Categories / tags

- Categories: Tools, Build
- Tags: android, apk, batch, build, release, signing, packaging

## Screenshots to capture

1. Apps and Variants tab with several apps selected
2. Signing tab with a validated profile and per-app modes
3. Output and Packaging tab with template preview
4. Build output in the Run tool window
5. Build result dialog with sizes, SHA-256 and signature state
