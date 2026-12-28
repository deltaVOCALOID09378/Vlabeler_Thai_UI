# About Project — Vlabeler_Thai_UI

> **Status:** Active (Production Release Pipeline & Stabilization — v2.2.0)  
> **Standard:** DELTA SYNTH Engineering Protocol (Preserve → Strengthen → Optimize → Verify)  
> **Last Updated:** 2026-12-28

---

## 1. Origin & Significance (ที่มาและความสำคัญของโปรเจกต์)
* **TH:** `Vlabeler_Thai_UI` เป็นโครงการต่อยอดจาก **vLabeler** (ซอฟต์แวร์โอเพนซอร์สสำหรับทำ Voice Labeling ของ UTAU, OpenUtau, NNSVS/ENUNU และ DiffSinger) เพื่อมอบประสบการณ์การใช้งาน **ภาษาไทย (Thai UI)** ครบ 100% พร้อมระบบบิลด์และแพ็กเกจมาตรฐานสากล จากการตรวจสอบรอบล่าสุดพบประเด็นที่ต้องยกระดับให้เป็นระบบอัตโนมัติระดับมืออาชีพ ได้แก่ การแสดงหมายเลขเวอร์ชันบนหัวเรื่องหน้าต่างโปรแกรม (`Main.kt`) และหน้าเริ่มต้น (`Starter.kt`) ให้ตรงกันทั้งระบบแบบ Single Source of Truth, การแก้ไขไฟล์ Launcher ที่มีเวอร์ชันฮาร์ดโค้ดค้าง (`Run to launch vLabeler.bat`, `vlabeler-launcher.c`), การสร้างสคริปต์คอมไพล์ที่ล้างไฟล์ `.dll`/`.exe`/ขยะเก่าทุกครั้งก่อนส่งออกลงแฟ้ม `Publish\`, และระบบสร้างตัวติดตั้ง Windows มาตรฐานสากลพร้อมนับเวอร์ชันอัตโนมัติเริ่มที่ `2.0.0` (+0.2 ต่อครั้ง และปัดขึ้น +1.0 เมื่อถึง 0.9)
* **EN:** `Vlabeler_Thai_UI` extends **vLabeler** (open-source voice labeling tool for UTAU, OpenUtau, NNSVS/ENUNU, and DiffSinger) with complete **Thai UI** localization and an enterprise-grade Windows build and installer pipeline. Following full-codebase stabilization, this release establishes single-source-of-truth versioning starting at `2.0.0` synchronized across window titles, About dialog, executable metadata, and standard Windows installers (`+0.2` auto-increment with rollover to next major at `>= 0.9`), alongside a clean-first `Publish\` compiler script and fixed dynamic launchers.

## 2. Working Objectives (วัตถุประสงค์ของการทำงาน)
* **TH:**
  1. ตรวจสอบและแก้ไขบั๊ก คำเตือน และความเสี่ยงแทรกซ้อนทั้งหมดในโปรเจกต์ให้ได้ **Zero Known Defects** (`0 Errors`, `0 Warnings`, Unit Tests 100%, `ktlintCheck` 100%)
  2. ซิงก์หมายเลขเวอร์ชันแบบ **Single Source of Truth** (`gradle.properties` → `app.properties` → `appVersion` → หัวเรื่องหน้าต่าง `Main.kt`, หน้าเริ่มต้น `Starter.kt`, `AboutDialog.kt`, `vLabeler.exe`, และตัวติดตั้ง Windows) เริ่มต้นที่ `2.0.0`
  3. จัดทำ `Build_Publish.bat` สำหรับล้างไฟล์ `.dll`/`.exe`/แคช/ขยะเก่าทั้งหมดก่อนคอมไพล์ใหม่พร้อมฝังไอคอน และส่งออกทุกชิ้นลงแฟ้ม `Publish\` อย่างสะอาดหมดจดทุกครั้ง
  4. จัดทำ `Build_Installer.bat` สำหรับสร้างตัวติดตั้งมาตรฐานสากล (NSIS MUI2 พร้อม Fallback MSI) แยกแฟ้มตามเวอร์ชัน (`Installer\vLabeler_vX.Y.Z\`) พร้อมนับเวอร์ชันอัตโนมัติ (+0.2 ต่อครั้ง, ปัดขึ้น +1.0 เมื่อถึง 0.9)
  5. จัดทำเอกสารระดับมืออาชีพครบชุด (`About_Project.md`, `Handoff.md`, `My_Mapping.md`, `AGENTS.md`, และ `History/`)
* **EN:**
  1. Audit and eliminate all bugs, warnings, and side-effect risks to maintain **Zero Known Defects** (`0 Errors`, `0 Warnings`, 100% JUnit 5 & `ktlintCheck` pass).
  2. Enforce **Single Source of Truth** versioning (`gradle.properties` → `appVersion` → Window Title, Starter header, About dialog, EXE metadata, and Installer) starting at `2.0.0`.
  3. Deliver `Build_Publish.bat` that performs a mandatory full deep-clean of old `.dll`/`.exe`/cache files before compiling with embedded icon and exporting cleanly into `Publish\`.
  4. Deliver `Build_Installer.bat` with automatic version progression (`2.0.0` → `+0.2` per build, rolling over to `+1.0` at `>= 0.9`) producing standard Windows installers in versioned folders (`Installer\vLabeler_vX.Y.Z\`).
  5. Maintain complete professional documentation (`About_Project.md`, `Handoff.md`, `My_Mapping.md`, `AGENTS.md`, and `History/`).

## 3. Required Tooling & MCP Integration (เครื่องมือและ MCP ที่จำเป็น)
* **Runtime & Stack:** Kotlin 1.9.23 (JVM target 11), Gradle 7.3.3, Eclipse Temurin JDK 17 (auto-resolved/provisioned via `tools\resolve_jdk17.bat`)
* **Frameworks & Packaging:** JetBrains Compose Multiplatform Desktop 1.6.11, `jpackage` (native `.exe` + 68+ runtime `.dll`s + embedded `icon.ico`), NSIS 3 (`makensis.exe` MUI2 standard Windows Setup with Thai/English UI & Uninstaller), WiX/MSI fallback
* **Core Libraries:** `kotlinx-serialization-json` 1.5.0, JDSP 1.0.0, GraalVM JS 22.1.0, Ktor 2.1.0, VLCJ 4.7.0, FontBox 2.0.24, LWJGL 3.3.1, JUnit 5, ktlint 0.45.2
* **AI & Verification Engines:** DELTA SYNTH Engineering Agent (Preserve → Strengthen → Optimize → Verify), Native Filesystem, PowerShell SHA-256 Verification, Gradle Test & Lint Runner

## 4. File Mapping & Architecture (แผนผังตำแหน่งไฟล์และสถาปัตยกรรม)
```text
Vlabeler_Thai_UI/
├── Build_Publish.bat                  # Clean-first compiler -> Publish\ (vLabeler.exe + runtime\bin\*.dll + app\* + icon.ico)
├── Build_Installer.bat                # Auto-versioning (+0.2, >=0.9 -> +1.0, start 2.0.0) standard Windows Installer builder
├── Run to launch vLabeler.bat         # Dynamic launcher with logs\launcher.log
├── vlabeler-launcher.c                # Bounds-checked Win32 C99 native launcher
├── build.gradle.kts                   # Gradle Multiplatform, Compose Desktop, ktlint, app.properties generator
├── gradle.properties                  # Single Source of Truth (app.version=2.0.0, org.gradle.jvmargs=-Xmx2048m)
├── About_Project.md                   # 12-section DELTA SYNTH project plan (this file)
├── Handoff.md                         # Professional handoff & operational runbook
├── My_Mapping.md                      # 100% file coverage map & relocation log
├── AGENTS.md                          # Project-specific AI guardrails
├── tools/
│   ├── resolve_jdk17.bat              # Auto-detect or auto-provision portable JDK 17
│   ├── bump_installer_version.ps1     # Deterministic version stepper & gradle.properties sync
│   ├── vLabeler_Installer.nsi         # NSIS MUI2 international-standard Windows installer script
│   ├── convertConstNames.kts          # Upstream constant helper
│   └── release.sh                     # Upstream git release helper
├── src/jvmMain/kotlin/com/sdercolin/vlabeler/
│   ├── Main.kt                        # Desktop Entry Point + versioned Window Title ("vLabeler v$appVersion")
│   ├── audio/                         # Audio decoding, Player, FFmpeg/WAV conversion
│   ├── env/                           # Runtime environment & Version.kt (loads app.properties)
│   ├── io/                            # Project (.lbp), Labeler, Plugin, Wave/Chart I/O & Initialization
│   ├── model/                         # Immutable domain models (Project, Entry, LabelerConf, AppConf, Plugin)
│   ├── repository/                    # FontRepository (TTF/OTF/TTC), ColorPaletteRepository, UpdateRepository
│   ├── ui/                            # Compose Desktop UI (App, Starter, Editor, Preferences, Dialogs, Theme)
│   │   ├── starter/Starter.kt         # Starter view displaying app name + v$appVersion
│   │   ├── dialog/AboutDialog.kt      # About dialog displaying App version
│   │   └── string/                    # Language.kt, Strings.kt, StringsThai.kt (658 keys), ClickableTag.kt
│   └── video/                         # Optional VLCJ video synchronization overlay/window
├── src/jvmTest/kotlin/                # JUnit 5 suites (StringFormatTest, LanguageDetectTest, ClickableTagTest, FileUtilTest)
├── Publish/                           # [Generated] Clean compiled output (.exe, .dll, app/, icon.ico)
├── Installer/                         # [Generated] Versioned installers (Installer\vLabeler_vX.Y.Z\)
├── logs/                              # [Generated] Timestamped build & launcher logs (preserved)
└── History/                           # Archival work summaries (DD-MM-YYYY_HH-MM.น.md)
```

### Core Mechanism & Architecture Overview (หลักการทำงานและกลไกสำคัญของระบบ)
1. **Project & State Management (`model/Project.kt`, `ui/AppState.kt`, `io/Project.kt`):** จัดการโปรเจกต์ไฟล์ `.lbp` (JSON serialization ผ่าน `kotlinx-serialization`) แยกเป็น `Module` (โปรเจกต์ย่อย) และ `Entry` พร้อมระบบ Undo/Redo history stack, Auto-save และ Quick Edit
2. **Audio & Chart Rendering (`audio/`, `io/Wave.kt`, `ui/editor/ChartStore.kt`):** โหลดไฟล์เสียง WAV (หรือแปลงผ่าน FFmpeg) แล้วคำนวณ Waveform, Spectrogram (FFT/STFT ผ่าน JDSP), Power และ Fundamental Frequency (F0) แบ่งเป็น Chunk เพื่อเรนเดอร์บน Compose Canvas ได้ลื่นไหลไม่กินแรมเกินความจำเป็น
3. **Labeler & Entry Calculation (`model/LabelerConf.kt`, `resources/common/labelers/`):** กำหนดโครงสร้างพารามิเตอร์ของแต่ละมาตรฐานเสียง (เช่น UTAU `oto.ini`, NNSVS/Sinsy `.lab`, Audacity `.txt`) แบบ Declarative + JavaScript parser/writer ทำให้แปลงข้อมูลระหว่างไฟล์เลเบลต้นทางกับหน้าแก้ไขได้อย่างแม่นยำ
4. **Plugin & Macro Engine (`model/Plugin.kt`, `io/Plugin.kt`, GraalVM JS):** รันปลั๊กอินประเภท Template Generator และ Batch Edit ผ่านเอนจิน GraalVM JavaScript (รองรับการประมวลผลแบบกลุ่ม, พารามิเตอร์ UI อัตโนมัติ และ Quick Launch Slot F1–F8)
5. **Thai Localization & Font Engine (`ui/string/`, `repository/FontRepository.kt`, `ui/theme/Theme.kt`):** ตรวจจับภาษาไทยอัตโนมัติ (`th`, `th-TH`) และสลับภาษาได้ทันทีใน `Settings → Preferences → View → Language` ครบ 658 คีย์ (`StringsThai.kt`) พร้อมระบบโหลดฟอนต์ `.ttf`/`.otf`/`.ttc` ที่ปลอดภัยต่อหน่วยความจำและรองรับสระ/วรรณยุกต์ภาษาไทยเต็มรูปแบบ (UTF-8 without BOM)
6. **Single-Source Versioning & Packaging (`gradle.properties` → `Build_Publish.bat` → `Build_Installer.bat`):** อ่าน `app.version` จากจุดเดียวส่งต่อไปยัง `app.properties`, หัวเรื่องหน้าต่าง (`Main.kt`), หน้าเริ่มต้น (`Starter.kt`), `AboutDialog.kt`, PE metadata ของ `vLabeler.exe`, และตัวติดตั้ง NSIS MUI2 มาตรฐาน Windows

## 5. Primary Goals & Milestones (เป้าหมายหลักในการทำงาน)
- [x] **M1 (Phase 1 — Thai Localization & Core Stabilization):** สแกนและแก้บั๊กคอมไพล์ทั้งหมด, สร้าง `StringsThai.kt` ครบ 658 คีย์, ปรับปรุง `ClickableTag.kt`, และผ่าน 121/121 Unit Tests + `ktlintCheck`
- [x] **M2 (Phase 2 — Full Bug Audit & Single-Source Version Sync):** แก้ไข `Run to launch vLabeler.bat` และ `vlabeler-launcher.c` (ลบเวอร์ชันฮาร์ดโค้ดและแก้ความปลอดภัย buffer), ซิงก์ `app.version=2.0.0` ให้แสดงบน Window Title (`Main.kt`), `Starter.kt`, และ `AboutDialog.kt` ตรงกันทั้งระบบ
- [x] **M3 (Phase 3 — Automated Publish & Standard Installer Pipeline):** สร้าง `Build_Publish.bat` (ล้างไฟล์เก่าทุกครั้งก่อนส่งออกลง `Publish\`), `Build_Installer.bat` (นับเวอร์ชันอัตโนมัติเริ่ม 2.0.0, +0.2, ปัดขึ้น +1.0 ที่ 0.9, สร้างตัวติดตั้ง NSIS มาตรฐานแยกแฟ้มตามเวอร์ชัน), `My_Mapping.md`, `Handoff.md`, และบันทึกประวัติปิดงาน

## 6. Working Vision (วิสัยทัศน์ในการทำงาน)
* **TH:** สร้างมาตรฐานการพัฒนาและส่งมอบซอฟต์แวร์ vLabeler ภาษาไทยแบบ One-Click Production Pipeline ที่ผู้พัฒนาและผู้ใช้งานทั่วไปสามารถคอมไพล์ ตรวจสอบ และสร้างไฟล์ติดตั้งมาตรฐานสากลได้ด้วยคลิกเดียว โดยหมายเลขเวอร์ชันทุกจุดตรงกัน 100% และยังคงความเข้ากันได้กับต้นน้ำ (`sdercolin/vlabeler`) อย่างสมบูรณ์
* **EN:** Deliver a turnkey, one-click production release pipeline for vLabeler Thai UI where compilation, clean publishing, standard Windows installer generation, and version numbering remain 100% synchronized across all layers while staying cleanly compatible with upstream (`sdercolin/vlabeler`).

## 7. Working Identity & Standards (อัตลักษณ์และมาตรฐานการทำงาน)
* **Prime Directive:** Preserve Before Replace (รักษาโค้ดต้นน้ำและพฤติกรรมเดิม 100%, แก้เฉพาะ Root Cause แบบ Surgical Edit)
* **Quality Standard:** Zero Known Defects, 100% `ktlintCheck`, 100% JUnit 5 pass rate, UTF-8 Without BOM
* **Batch Script Standard:** 100% English ASCII-only code & comments, UTF-8 Without BOM, mandatory persistent logging in `logs\`, strict `%errorlevel%` validation
* **Repository UI Standard:** Respect upstream vLabeler `AppTheme` (Dark Material Theme + customizable fonts via `FontRepository`)

## 8. Project Uniqueness (เอกลักษณ์และจุดเด่น)
* **TH:** ครบเครื่องทั้งภาษาไทย 658 คีย์ที่ผ่านการตรวจ Placeholder อัตโนมัติ, ระบบซิงก์เวอร์ชันเดียวทั้งหัวเรื่องโปรแกรม-หน้า About-ไฟล์ `.exe`-ตัวติดตั้ง Windows, สคริปต์ `Build_Publish.bat` ที่รับประกันความสะอาด 100% ก่อนส่งออกทุกครั้ง, และ `Build_Installer.bat` ที่มีระบบนับเวอร์ชันอัตโนมัติ (+0.2 / rollover ที่ 0.9) พร้อมตรวจหา/เตรียม JDK 17 ให้อัตโนมัติ
* **EN:** Combines verified 658-key Thai UI localization with unified version propagation (Window Title, Starter, About dialog, EXE properties, and NSIS Installer), zero-leftover deep-clean publishing (`Build_Publish.bat`), and deterministic auto-versioning installer packaging (`Build_Installer.bat`) with automatic JDK 17 resolution.

## 9. Outcome Hypotheses (สมมติฐานของผลลัพธ์)
* **TH:** การกดรัน `Build_Publish.bat` จะล้างไฟล์ `.dll`/`.exe` และแคชเก่าทั้งหมดจนสะอาดก่อนส่งออกเวอร์ชันใหม่ลง `Publish\` เสมอ ลดโอกาสเกิดปัญหาไฟล์เก่าค้างหรือ DLL mismatch เป็น 0% และการกดรัน `Build_Installer.bat` จะสร้างตัวติดตั้งมาตรฐาน Windows ในแฟ้มแยกตามเวอร์ชัน (`Installer\vLabeler_v2.0.0\`, `v2.2.0`, ...) ที่แสดงเวอร์ชันตรงกันทุกหน้าจอโดยไม่ต้องแก้ไฟล์ด้วยมือ
* **EN:** Running `Build_Publish.bat` guarantees zero stale `.dll`/`.exe` remnants in `Publish\`, eliminating version-mismatch runtime errors, while `Build_Installer.bat` produces reproducible, version-synchronized Windows installers in isolated release folders with zero manual version edits.

## 10. Full Plan Details (รายละเอียดแผนงานทั้งหมด)
```mermaid
graph TD
    A["Step 1: Full Audit & Snapshot"] --> B["Step 2: Fix Launchers & Sync Version (2.0.0)"]
    B --> C["Step 3: Build_Publish.bat & Build_Installer.bat"]
    C --> D["Step 4: Compile, Test, Package & Archive Docs"]
```
* **Step 1:** สแกนไฟล์ทั้งโปรเจกต์ 100% (BOM, JSON, Keys, Launchers, Environment) และสร้าง Pre-Edit Snapshot พร้อม SHA-256 Manifest
* **Step 2:** อัปเดต `gradle.properties` เป็น `2.0.0`, ซิงก์ `appVersion` ลง `Main.kt` (Window Title) และ `Starter.kt`, แก้ไข `Run to launch vLabeler.bat` และ `vlabeler-launcher.c`
* **Step 3:** พัฒนา `tools/resolve_jdk17.bat`, `tools/bump_installer_version.ps1`, `tools/vLabeler_Installer.nsi`, `Build_Publish.bat`, และ `Build_Installer.bat` ตามกฎ ASCII-only + Logging
* **Step 4:** รัน `compileKotlinJvm`, `jvmTest`, `ktlintCheck`, ทดสอบรัน `Build_Installer.bat` (ซึ่งเรียก `Build_Publish.bat`) จริง, ตรวจ SHA-256 และอัปเดต `About_Project.md`, `Handoff.md`, `My_Mapping.md`, `History/`

## 11. Correct Improvement Methodology (วิธีการปรับปรุงโปรเจกต์ที่ถูกต้อง)
* **Surgical Edits:** แก้ไขเฉพาะไฟล์ที่เกี่ยวข้อง ไม่แตะต้อง Core Audio/Editor Logic ที่เสถียรแล้ว
* **Clean-First Packaging:** ล้าง `Publish\` และ `build\` ทุกครั้งก่อนคอมไพล์และส่งออก เพื่อป้องกันไฟล์เก่าปะปน
* **Atomic Version State:** อัปเดต `tools/installer_version.state` เฉพาะเมื่อสร้างตัวติดตั้งสำเร็จแล้วเท่านั้น
* **Testing Protocol:** รัน `compileKotlinJvm`, `jvmTest`, `ktlintCheck` และตรวจไฟล์เอาต์พุตจริง (`Publish\vLabeler.exe`, DLL count, `Installer\vLabeler_vX.Y.Z\*.exe`) ทุกครั้งก่อนส่งมอบ

## 12. Work History Log (บันทึกผลการทำงาน)
| Date | Version | Author / Agent | Summary of Changes |
| :--- | :--- | :--- | :--- |
| 2026-12-16 | 1.0 | DELTA SYNTH & Gemini AI | Full codebase scan, root-cause audit, and initial 12-section project plan in `About_Project.md` |
| 2026-12-16 | 1.1 | DELTA SYNTH & Gemini AI | Fixed Thai UI build blockers, added 658-key `StringsThai.kt`, restored `LanguageDetectTest.kt`, optimized `ClickableTag.kt` + added `ClickableTagTest.kt`, fixed cross-platform `FileUtilTest.kt`, verified `compileKotlinJvm`, `jvmTest` (121/121), `ktlintCheck` = PASS |
| 2026-12-16 | 1.2 | DELTA SYNTH & Gemini AI | Full 373-file audit (0 BOM, 0 extensionless, 0 invalid JSON), eliminated last compiler warning in `ContextMenu.kt` (`0 Errors, 0 Warnings`), compiled Windows native distributable `vLabeler.exe`, and packaged `dist/vlabeler-1.5.0-thai-win64.zip` (140 MB) |
| 2026-12-27 | 2.0.0 | DELTA SYNTH & Gemini AI | Full bug audit (`/check-and-fix-all-bug`), fixed hardcoded `2.4.0` & buffer issues in `Run to launch vLabeler.bat` and `vlabeler-launcher.c`, synced `app.version=2.0.0` to Window Title (`Main.kt`) and `Starter.kt`, created clean-first `Build_Publish.bat` (`Publish\`), created auto-versioning (+0.2 / rollover >=0.9) `Build_Installer.bat` + NSIS MUI2 `tools/vLabeler_Installer.nsi`, created `My_Mapping.md`, updated `About_Project.md`, `Handoff.md`, and `History/` |
| 2026-12-28 | 2.2.0 | DELTA SYNTH & Gemini AI | Fixed critical JDK 17 `PNGImageWriter` signed-byte crash (`Index -26 out of bounds for length 256`) via Skia native PNG encoding + atomic cache writes (`ChartRepository.kt`) and `ColorPalette` clamping; eliminated per-chunk `System.gc()` freezes and boxed audio/chart allocation bottlenecks (`ChartStore.kt`, `Wave.kt`, `Spectrogram.kt`, `Power.kt`, `SampleInfo.kt`, `Player.kt`, `Theme.kt`, `JavaScript.kt`); added portable per-session Markdown logger (`logs/log-dd-MM-yy_HH-mm-ss.md`) placed alongside `vLabeler.exe` (`Log.kt`, `Menu.kt`, `Main.kt`, `Build_Publish.bat`, `vLabeler_Installer.nsi`); passed 127/127 JUnit 5 tests & `ktlintCheck`, packaged v2.2.0 Setup Installer & Portable Zip, pushed to GitHub and uploaded First Release |
