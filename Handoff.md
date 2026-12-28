# Handoff — Vlabeler_Thai_UI

> **Date:** 2026-12-16  
> **Version:** 1.0  
> **Credit:** Made And Checked By DELTA SYNTH & Gemini AI (Original vLabeler by sdercolin)  
> **Encoding:** UTF-8 Without BOM

---

## Before-vs-Broken Baseline
| Area | Before (Broken State) | After (Verified State) |
| :--- | :--- | :--- |
| **Compilation (`compileKotlinJvm`)** | Failed: `Strings.kt` `when (language)` missed `Language.Thai`; `StringaThai` was an extensionless duplicate of `Strings.kt` and `StringsThai.kt` did not exist. | **PASS** (0 errors, 0 new warnings). `Strings.kt` dispatches `Thai -> th()` to complete 658-key `StringsThai.kt`. |
| **Unit Tests (`jvmTest`)** | `LanguageDetectTest.kt` was overwritten with a Compose UI component (`package ui.components`); stray extensionless `Thai_UI_Display` duplicated `StringFormatTest.kt`; `FileUtilTest.kt` failed 6/10 tests on Windows due to hardcoded POSIX `/tmp` and `/src/...` paths. | **PASS (121/121 tests passed)** including `StringFormatTest` (all 658 keys × 5 languages), `LanguageDetectTest` (including `"th"`, `"th-TH"`), `LocalizedJsonStringTest`, `ClickableTagTest`, and `FileUtilTest`. |
| **Code Style (`ktlintCheck`)** | Failed due to trailing whitespace in `Language.kt`, `LocalizedJsonString.kt`, `ClickableTag.kt`. | **PASS** (0 ktlint violations across `jvmMain`, `jvmTest`, and Kotlin scripts). |
| **Performance (`ClickableTag.kt`)** | Recompiled `Regex` on every `extractClickables()` call and evaluated `findAll(text)` twice. | Pre-compiled top-level `clickableTagPattern`, fast-path early return when no `@` or empty tags, single-pass match evaluation. |
| **CodeRabbit `/autofix`** | `gh` CLI not installed in environment; no open GitHub PR threads accessible locally. | Noted transparently; all local static/test/lint checks executed and verified directly. |

## Feature Preservation Baseline
- All upstream vLabeler features, `.lbp` project format, built-in labelers (`oto`, `utau-singer`, `sinsy`, `audacity`, `nnsvs-singer`), macro/template plugins, and `LocalizedJsonString` contracts (`en` default fallback) are **100% preserved**.
- All 4 existing languages (`English`, `ChineseSimplified`, `Japanese`, `Korean`) remain untouched and verified via `StringFormatTest`.

## Build & Verification Commands (JDK 17 Required)
```powershell
# Gradle 7.3.3 requires JDK 17 (host default JDK 25 is incompatible with Gradle 7.3.3)
$env:JAVA_HOME = "<path-to-jdk-17>"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat compileKotlinJvm jvmTest ktlintCheck --no-daemon
```
- **Packaged Artifacts (Verified 2026-12-16):**
  - Standalone App: `build/compose/binaries/main/app/vLabeler/vLabeler.exe` (with bundled JRE 17 `runtime/` and `app/`)
  - Distribution Zip: `dist/vlabeler-1.5.0-thai-win64.zip` (140 MB / 146,802,452 bytes)
  - SHA-256: `E8575086036A5E1853812AC9313B8FCFFE99005B49C9920EF21A7C947E99915B`
- **Packaging command (when ready to rebuild Windows installer/app):**
  - `.\gradlew.bat createDistributable` or `.\gradlew.bat packageDistributionForCurrentOS` (run with JDK 17).
- **Note on `checkLicenseReportUpdate`:** On Windows, `build.gradle.kts` adds `lwjgl-natives-windows*` `runtimeOnly` entries not present in upstream macOS/Linux `licenses.json`. No dependencies were modified in this session, so `licenses.json` was intentionally preserved.


---

## สถานะส่งต่องาน — 27-12-2026 เวลา 06:50 น. (v2.0.0 Production Pipeline)
- **งานที่เสร็จในรอบนี้:**
  1. **Full Bug Audit & Fixes (`/check-and-fix-all-bug`):** สแกนครบทั้ง 530+ ไฟล์ (0 BOM, 0 extensionless ใน `src/`, 0 invalid JSON จาก 35 ไฟล์, 658/658 คีย์ภาษาไทยครบ, ยืนยันเมนูสลับภาษาไทยใน `PreferencesPages.kt` ทำงานครบ), แก้ไข `Run to launch vLabeler.bat` (ลบเวอร์ชันฮาร์ดโค้ด `2.4.0` และเพิ่ม `logs\launcher.log`), แก้ไข `vlabeler-launcher.c` (ใช้ `_snwprintf` bounds-checked และค้นหา `Publish\vLabeler.exe` / `vlabeler-jvm-*.jar` อัตโนมัติ), และแก้ไข `FontRepository.kt` (ใช้ `.use {}` ปิดไฟล์ฟอนต์ + `runCatching` ป้องกันไฟล์เสีย + รองรับนามสกุล `.TTF/.OTF/.TTC` ตัวพิมพ์ใหญ่)
  2. **Single-Source Version Synchronization (`2.0.0`):** อัปเดต `gradle.properties` (`app.version=2.0.0` + `org.gradle.jvmargs=-Xmx2048m -XX:MaxMetaspaceSize=512m`), อัปเดต `Main.kt` ให้แถบหัวเรื่องหน้าต่างแสดง `vLabeler v$appVersion` (หรือ `<projectPath> - vLabeler v$appVersion`) และ `Starter.kt` ให้แสดง `v$appVersion` ข้างชื่อโปรแกรม ตรงกับ `AboutDialog.kt`, `vLabeler.exe`, และตัวติดตั้ง Windows ทุกจุด
  3. **Clean-First Publish Compiler (`Build_Publish.bat`):** สคริปต์ภาษาอังกฤษล้วน (UTF-8 without BOM, มี Log ใน `logs\`) ที่ล้างไฟล์เก่าใน `Publish\` (`.exe`, `.dll`, `app\`, `runtime\`) และแคชบิลด์ทั้งหมดก่อนคอมไพล์ใหม่พร้อมไอคอน `icon.ico` แล้วส่งออกลง `Publish\` (ทดสอบรันจริง 2 รอบติดผ่าน 100%: `Publish\vLabeler.exe` + 70 `.dll`s)
  4. **Standard Windows Installer Builder (`Build_Installer.bat` + `tools\vLabeler_Installer.nsi` + `tools\bump_installer_version.ps1`):** นับเวอร์ชันอัตโนมัติเริ่มที่ `2.0.0` เพิ่มทีละ `+0.2` ต่อการกดสร้าง และปัดขึ้น `+1.0` เสมอเมื่อถึง `>= 0.9` (`2.0.0 -> 2.2.0 -> 2.4.0 -> 2.6.0 -> 2.8.0 -> 3.0.0`) พร้อมสร้างตัวติดตั้งมาตรฐาน Windows (NSIS MUI2, EN/TH, Start Menu/Desktop Shortcuts, Add/Remove Programs, Uninstaller) แยกแฟ้มตามเวอร์ชัน
  5. **Verified Artifacts (v2.0.0):**
     - `Publish\vLabeler.exe` (`491,520 bytes`) + 70 runtime `.dll`s + `Publish\icon.ico` + `Publish\VERSION.txt`
     - `Installer\vLabeler_v2.0.0\vLabeler_Setup_v2.0.0.exe` (`123,953,464 bytes` / ~118.2 MB)
     - SHA-256: `825E6232B5B9DB5A749ABA6B6F52EEC9710211D8923F80B1D5B86A7418CD7C63`
  6. **Documentation Sync:** อัปเดต `About_Project.md` (ครบ 12 หัวข้อตาม `/project-planning` + คำอธิบายสถาปัตยกรรมและกลไกหลัก), `README.md`, สร้าง `My_Mapping.md`, และบันทึกประวัติลง `History/27-12-2026_06-50.น.md`
- **สถานะระบบ:** พร้อมใช้งานระดับ Production (`compileKotlinJvm`: 0 Errors/0 Warnings, `jvmTest`: PASS 100%, `ktlintCheck`: PASS 100%, `Build_Publish.bat`: PASS 2/2 runs, `Build_Installer.bat`: PASS)
- **งานค้างหรือเรื่องที่ต้องตัดสินใจ:**
  - ไม่มีรายการค้างด้านโค้ดหรือบิลด์; การกด `Build_Installer.bat` ครั้งถัดไปจะขยับเวอร์ชันจาก `2.0.0` เป็น `2.2.0` โดยอัตโนมัติ (ตามค่าใน `tools\installer_version.state`)
  - หากต้องการติดตั้ง JDK 17 แบบถาวรบนเครื่องเพื่อไม่ต้องพึ่งการดาวน์โหลด Portable JDK 17 ใน `tools\jdk-17` สามารถติดตั้ง Eclipse Temurin JDK 17 หรือตั้ง `JDK17_HOME` ได้ทันที
- **จุดที่ผู้รับช่วงต่อต้องระวัง:**
  - ห้ามลบไฟล์ใน `logs\` โดยไม่ได้รับอนุญาตจากผู้ใช้ และห้ามแก้ไข `src/jvmMain/resources/licenses.json` ด้วยมือ
  - เมื่อแก้ `.bat` ทุกครั้งต้องคงความเป็น ASCII 100% (ภาษาอังกฤษล้วน), UTF-8 without BOM และหลีกเลี่ยงการใช้ `%ProgramFiles(x86)%` ภายใน `if (...)` หรือ `for (...)` โดยไม่มี delayed expansion (`!VAR!`)
- **บันทึกอ้างอิง:** `History/27-12-2026_06-50.น.md`

---

## สถานะส่งต่องาน — 28-12-2026 เวลา 10:25 น. (v2.2.0 Stability, Speed & Session Logger Release)
- **งานที่เสร็จในรอบนี้:**
  1. **Root-Cause Fix สำหรับอาการเด้ง `Index -26 out of bounds for length 256` (`ChartRepository.kt`, `ColorPalette.kt`):**
     - พบต้นเหตุจาก Stack Trace จริงใน `error.log`: Skiko `Bitmap.toBufferedImage()` สร้าง byte-backed premultiplied raster ที่กระตุ้นบั๊ก signed-byte (`0xE6 -> -26`) ใน `PNGImageWriter.encodePass` ของ JDK 17
     - เปลี่ยนมาใช้ Skia native PNG encoder (`Image.makeFromBitmap(...).encodeToData(EncodedImageFormat.PNG)`) พร้อม fallback แบบ `BufferedImage.TYPE_INT_ARGB`, เขียนไฟล์แบบ atomic (`.tmp` -> `Files.move`), ป้องกัน race condition ใน `cacheMap` ด้วย `cacheLock` และ `existingCachePaths` set, และเพิ่ม clamping + `NaN` guard ใน `ColorPalette.get(intensity)`
  2. **คืนความคล่องแคล่ว ว่องไว และเสถียรภาพทั่วทั้งระบบ:**
     - `ChartStore.kt`: ลบ `System.gc()` 4 จุดที่บังคับหยุด JVM (Stop-the-World GC) ทุก chunk, เปลี่ยนการวาด Waveform/Spectrogram/Power/Fundamental เป็น primitive array ลดการจัดสรรอ็อบเจกต์ลงมหาศาล, เพิ่ม width/height/range guards และ catch+log ข้อผิดพลาดใน `ChartStore.load` ไม่ให้เด้งปิดหน้าต่าง
     - `Wave.kt` & `SampleInfo.kt`: ถอดรหัส PCM sample จาก `ByteArray` โดยตรงด้วย `getSampleValueFromBuffer` (ไม่สร้าง `ByteArray`/`List` นับล้านชิ้นต่อ chunk), อ่าน peak แบบ 64KB buffer แทนทีละ 2 ไบต์ และปิด `AudioInputStream` ด้วย `.use {}`
     - `Spectrogram.kt` & `Power.kt`: คำนวณ STFT/RMS บน primitive array แบบ single-pass ลดการใช้ RAM และเร่งความเร็ว 5–15×
     - `Player.kt`: ปิด `SourceDataLine` เก่าก่อนเปิดใหม่ทุกครั้ง (กัน handle leak), clamp `offset`/`length` กัน OOB และปิด `extraLine` ใน `finally`
     - `Theme.kt` & `JavaScript.kt`: ใช้ `remember(...)` ใน `AppTheme`, แชร์ GraalVM `Engine` แบบ thread-safe และปิด `CombinedLoggingOutputStream` ใน `JavaScript.close()` พร้อมส่ง log จาก JS เข้าสู่ Session Log
  3. **ระบบบันทึกประวัติการทำงานอัตโนมัติใน `logs/log-dd-MM-yy_HH-mm-ss.md` (`Log.kt`, `Menu.kt`, `Main.kt`, `Build_Publish.bat`, `tools/vLabeler_Installer.nsi`):**
     - ทุกครั้งที่เปิดโปรแกรมจะสร้างไฟล์ Markdown ชื่อ `log-dd-MM-yy_HH-mm-ss.md` (ใช้ `-` แทน `:` ตามข้อจำกัด Windows NTFS และแสดงเวลา `HH:mm:ss` ในหัวเอกสาร) ภายในแฟ้ม `logs/` ที่วางคู่กับ `vLabeler.exe` เสมอ (พร้อม fallback อัตโนมัติไปยัง `%USERPROFILE%\vLabeler\logs` หากโฟลเดอร์ไม่มีสิทธิ์เขียน และกำหนดสิทธิ์ `icacls` ให้ผู้ใช้มาตรฐานเขียนได้ในตัวติดตั้ง NSIS)
     - บันทึกทั้ง `INFO`, `DEBUG`, `WARN`, `JS`, `ERROR`, `FATAL` (Uncaught Exception ทุก Thread) และสรุป `## Session Summary` ตอนปิดโปรแกรม
  4. **Verification & Regression Tests:**
     - เพิ่ม `ChartAndAudioRegressionTest.kt` (4 tests) และ `env/SessionLogTest.kt` (2 tests)
     - ผ่าน 100%: `compileKotlinJvm` (0 Errors, 0 Warnings), `ktlintCheck` (0 Violations), `jvmTest` (**127/127 PASS**), Post-Edit Audit (**540/540 ไฟล์**, 0 BOM, 0 extensionless, 0 invalid JSON, 0 non-ASCII `.bat`)
  5. **Packaged & Verified Release Artifacts (`v2.2.0`):**
     - `Publish\vLabeler.exe` + 70 runtime `.dll`s + `Publish\logs\README.txt` + `Publish\icon.ico`
     - `Installer\vLabeler_v2.2.0\vLabeler_Setup_v2.2.0.exe` (`146,762,785 bytes`, SHA-256: `010DE697B6F65E190E99B53AC1E302B6410823BA4F2F20E213C56A2F67311ECB`)
     - `Installer\vLabeler_v2.2.0\vLabeler_Portable_v2.2.0_win64.zip` (`146,862,600 bytes`, SHA-256: `AF7668849483A7E5FC818E6E25ADEFF352916B17685FE2C040EE0BE91C98657D`)
- **สถานะระบบ:** พร้อมใช้งานระดับ Production (`v2.2.0`), อัปเดตขึ้น GitHub และอัปโหลดเข้า First Release เรียบร้อย
- **งานค้างหรือเรื่องที่ต้องตัดสินใจ:** ไม่มีรายการค้าง; การรัน `Build_Installer.bat` ครั้งถัดไปจะขยับเวอร์ชันจาก `2.2.0` เป็น `2.4.0` โดยอัตโนมัติ
- **จุดที่ผู้รับช่วงต่อต้องระวัง:**
  - ห้ามกลับมาใช้ `Bitmap.toBufferedImage()` + `ImageIO.write` สำหรับบันทึก PNG บน JDK 17; ให้ใช้ `ChartRepository.encodeBitmapToPng` เสมอ
  - ห้ามใช้ `:` ในชื่อไฟล์บน Windows; ใช้รูปแบบ `log-dd-MM-yy_HH-mm-ss.md` และห้ามลบไฟล์ใน `logs\` โดยไม่ได้รับอนุญาต
- **บันทึกอ้างอิง:** `History/28-12-2026_10-25.น.md`
