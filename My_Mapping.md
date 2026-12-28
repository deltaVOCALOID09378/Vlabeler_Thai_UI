# My_Mapping — แผนที่โครงสร้างโปรเจกต์ (Vlabeler_Thai_UI)

- **โปรเจกต์:** `Vlabeler_Thai_UI` (vLabeler Thai Edition v2.2.0)
- **อัปเดตล่าสุด:** 28-12-2026 เวลา 10:25 น.
- **อ้างอิงแบบแผนจาก:** `About_Project.md`, `AGENTS.md`
- **ไฟล์ในขอบเขต:** 540 ไฟล์ (รวมชุดทดสอบใหม่ 2 ไฟล์) | สแกนครบ 540/540 (100%) | ยกเว้น 9 โซนพิเศษ (ดูหัวข้อ 5)

## 1. โครงสร้างโฟลเดอร์ (Directory Tree)
```text
Vlabeler_Thai_UI/
├── Build_Publish.bat                # [Root Script] ล้างไฟล์เก่า/ขยะทั้งหมด -> คอมไพล์ .exe + .dll + icon ลง Publish\
├── Build_Installer.bat              # [Root Script] อัปเวอร์ชันอัตโนมัติ (+0.2, >=0.9 -> +1.0, เริ่ม 2.0.0) -> สร้างตัวติดตั้งมาตรฐานลง Installer\
├── Run to launch vLabeler.bat       # [Root Script] ตัวเปิดโปรแกรมพร้อมระบบ Log (รองรับ Publish\vLabeler.exe และ JAR ไดนามิก)
├── vlabeler-launcher.c              # [Native Launcher] ซอร์สโค้ด Win32 C99 Launcher (ไม่ฮาร์ดโค้ดเวอร์ชัน, bounds-checked)
├── build.gradle.kts                 # โครงสร้าง Gradle Build, Compose Desktop, ktlint, License Check
├── gradle.properties                # Single Source of Truth สำหรับเวอร์ชัน Kotlin, Compose และ app.version (2.0.0)
├── settings.gradle.kts              # การตั้งค่า Gradle Multiplatform Project
├── About_Project.md                 # แผนโครงการมาตรฐาน DELTA SYNTH 12 หัวข้อ (/project-planning)
├── Handoff.md                       # เอกสารส่งต่องานระดับมืออาชีพ
├── My_Mapping.md                    # แผนที่โครงสร้างและทะเบียนไฟล์ (ไฟล์นี้)
├── AGENTS.md                        # กฎเหล็กและแนวทางเฉพาะโปรเจกต์สำหรับ AI Agent
├── src/
│   ├── jvmMain/
│   │   ├── kotlin/com/sdercolin/vlabeler/
│   │   │   ├── Main.kt              # Entry Point + Window Title ซิงก์เวอร์ชันอัตโนมัติ (vLabeler vX.Y.Z)
│   │   │   ├── env/Version.kt       # อ่าน app.version จาก app.properties (Single Source of Truth)
│   │   │   ├── ui/starter/Starter.kt# หน้าเริ่มต้นแสดงชื่อโปรแกรมและเวอร์ชัน vX.Y.Z
│   │   │   ├── ui/dialog/AboutDialog.kt # หน้าต่างเกี่ยวกับโปรแกรมแสดง App version
│   │   │   └── ui/string/           # ระบบภาษา (Language.kt, Strings.kt, StringsThai.kt 658 คีย์, ClickableTag.kt)
│   │   └── resources/               # icon.ico, icon.png, icon.icns, licenses.json
│   └── jvmTest/kotlin/              # JUnit 5 Unit Tests (StringFormatTest, LanguageDetectTest, ClickableTagTest, FileUtilTest ฯลฯ)
├── resources/                       # Labelers, Macro/Template Plugins, app.conf.json
├── tools/
│   ├── resolve_jdk17.bat            # ค้นหาหรือดาวน์โหลด Portable Eclipse Temurin JDK 17 อัตโนมัติ
│   ├── bump_installer_version.ps1   # ระบบนับเวอร์ชันอัตโนมัติ (+0.2, >=0.9 ปัดขึ้น +1.0, เริ่ม 2.0.0)
│   ├── vLabeler_Installer.nsi       # สคริปต์ NSIS MUI2 สร้างตัวติดตั้ง Windows มาตรฐานสากล (EN/TH, Add/Remove Programs, Uninstaller)
│   ├── convertConstNames.kts        # สคริปต์ต้นน้ำแปลงชื่อค่าคงที่
│   └── release.sh                   # สคริปต์ต้นน้ำสร้าง Git release tag
├── Publish/                         # [Generated] ผลลัพธ์ vLabeler.exe + runtime\bin\*.dll + app\* + icon.ico (ล้างใหม่ทุกครั้งก่อนส่งออก)
├── Installer/                       # [Generated] แฟ้มแยกตามเวอร์ชัน เช่น Installer\vLabeler_v2.0.0\vLabeler_Setup_v2.0.0.exe
├── logs/                            # [Generated] บันทึกการทำงานของสคริปต์ .bat (ห้ามลบโดยไม่ขออนุญาต)
└── History/                         # บันทึกประวัติการทำงานตามมาตรฐาน save-and-summary
```

## 2. ทะเบียนไฟล์สำคัญ (Core File Registry)
| Path | ประเภท | หน้าที่ | เวอร์ชัน | พึ่งพา (Depends on) | ถูกใช้โดย (Used by) | สถานะ |
|---|---|---|---|---|---|---|
| `gradle.properties` | Properties | Single Source of Truth สำหรับ `app.version` (`2.2.0`) และเวอร์ชัน toolchain | 2.2.0 | — | `build.gradle.kts`, `Build_Publish.bat`, `Build_Installer.bat` | Verified |
| `build.gradle.kts` | Kotlin DSL | คอมไพล์ Compose Desktop, สร้าง `app.properties`, แพ็กเกจ `.exe`/`.msi`, รัน `ktlint` | 1.0 | `gradle.properties` | `gradlew.bat`, `Build_Publish.bat` | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/Main.kt` | Kotlin | Application Entry Point + Window Title (`vLabeler v$appVersion`) + Session Log shutdown hook | 1.2 | `env/Version.kt`, `env/Log.kt`, `ui/App.kt`, `ui/string/*` | JVM Main Class | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/env/Log.kt` | Kotlin | ระบบบันทึก Session Markdown Log (`logs/log-dd-MM-yy_HH-mm-ss.md`) คู่กับไฟล์โปรแกรม + Upstream Log | 1.1 | `util/Path.kt`, `env/Version.kt` | ทุกโมดูล | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/repository/ChartRepository.kt` | Kotlin | เข้ารหัส PNG ด้วย Skia native encoder (แก้ `Index -26 OOB`), atomic write, thread-safe cache map | 1.1 | `org.jetbrains.skia.*`, `model/SampleInfo.kt` | `ui/editor/ChartStore.kt`, `ui/editor/labeler/Canvas.kt` | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/ui/editor/ChartStore.kt` | Kotlin | เรนเดอร์ Waveform/Spectrogram/Power/Fundamental แบบ primitive loop ไร้ `System.gc()` กระตุก | 1.1 | `ChartRepository.kt`, `io/Wave.kt`, `model/palette/ColorPalette.kt` | `EditorState.kt`, `Canvas.kt` | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/io/Wave.kt` | Kotlin | โหลดเสียงแบบ Zero-allocation primitive buffer decoding (`getSampleValueFromBuffer`) | 1.1 | `javax.sound.sampled.*`, `Spectrogram.kt`, `Power.kt` | `ChartStore.kt`, `SampleInfo.kt` | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/io/Spectrogram.kt` | Kotlin | คำนวณ STFT สเปกโตรแกรมแบบ primitive single-pass ลด RAM และเร่งความเร็ว | 1.1 | `jdsp`, `Wave.kt` | `Wave.kt` | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/io/Power.kt` | Kotlin | คำนวณ Power RMS แบบ primitive array ไม่สร้าง List ชั่วคราว | 1.1 | `Wave.kt` | `Wave.kt` | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/audio/Player.kt` | Kotlin | เล่นเสียงอย่างปลอดภัย (ปิด line เก่า, clamp offset/length, ปิด extraLine ใน finally) | 1.1 | `javax.sound.sampled.*` | `AppState.kt`, `EditorState.kt` | Verified |
| `src/jvmTest/kotlin/ChartAndAudioRegressionTest.kt` | Kotlin Test | Regression tests สำหรับ Skia PNG encoder, ColorPalette bounds, PCM decoding, Spectrogram/Power | 1.0 | `ChartRepository`, `ColorPalette`, `Wave`, `Spectrogram`, `Power` | `gradlew jvmTest` | Verified |
| `src/jvmTest/kotlin/env/SessionLogTest.kt` | Kotlin Test | Unit tests สำหรับ `logs/log-dd-MM-yy_HH-mm-ss.md` path resolution, collision safety, error capture | 1.0 | `env/Log.kt` | `gradlew jvmTest` | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/ui/starter/Starter.kt` | Kotlin | หน้าเริ่มต้นแสดงหัวเรื่องโปรแกรมพร้อมหมายเลขเวอร์ชัน `v$appVersion` | 1.1 | `env/Version.kt`, `ui/AppState.kt` | `ui/App.kt` | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/env/Version.kt` | Kotlin | โหลดและแยกส่วน `appVersion` จาก `app.properties` | 1.0 | `app.properties` | `Main.kt`, `Starter.kt`, `AboutDialog.kt` | Verified |
| `src/jvmMain/kotlin/com/sdercolin/vlabeler/ui/string/StringsThai.kt` | Kotlin | คำแปล UI ภาษาไทยครบ 658 คีย์ พร้อมตัวแปรจัดรูปแบบครบถ้วน | 1.0 | `Strings.kt` | `Strings.kt` | Verified |
| `Build_Publish.bat` | Batch | ล้างไฟล์ `.dll`/`.exe`/ขยะเก่าทั้งหมด คอมไพล์ใหม่พร้อมไอคอน และส่งออกลง `Publish\` | 1.0 | `tools/resolve_jdk17.bat`, `gradlew.bat` | ผู้ใช้, `Build_Installer.bat` | Active |
| `Build_Installer.bat` | Batch | อัปเวอร์ชันอัตโนมัติ (+0.2, >=0.9 -> +1.0, เริ่ม 2.0.0) และสร้างตัวติดตั้งมาตรฐานลง `Installer\vLabeler_vX.Y.Z\` | 1.0 | `tools/bump_installer_version.ps1`, `Build_Publish.bat`, `tools/vLabeler_Installer.nsi` | ผู้ใช้ | Active |
| `Run to launch vLabeler.bat` | Batch | เปิดโปรแกรมจาก `Publish\vLabeler.exe` หรือ JAR ไดนามิก พร้อมบันทึก `logs\launcher.log` | 1.1 | `Publish\vLabeler.exe` | ผู้ใช้ | Verified |
| `vlabeler-launcher.c` | C99 Win32 | Native Launcher แบบ bounds-checked ค้นหา `Publish\vLabeler.exe` หรือ `vlabeler-jvm-*.jar` อัตโนมัติ | 1.1 | Win32 API | Optional Native Build | Verified |
| `tools/resolve_jdk17.bat` | Batch | ตรวจหา JDK 17 หรือดาวน์โหลด Portable Temurin JDK 17 ลง `tools\jdk-17` อัตโนมัติ | 1.0 | `curl.exe`, PowerShell | `Build_Publish.bat`, `Build_Installer.bat` | Active |
| `tools/bump_installer_version.ps1` | PowerShell | คำนวณเวอร์ชันรอบถัดไปตามกฎ +0.2 / rollover >=0.9 และซิงก์ `gradle.properties` | 1.0 | `gradle.properties`, `tools/installer_version.state` | `Build_Installer.bat` | Verified |
| `tools/vLabeler_Installer.nsi` | NSIS Script | สคริปต์สร้างตัวติดตั้ง Windows มาตรฐานสากล (MUI2, EN/TH, Shortcuts, Uninstaller) | 1.0 | `Publish\*`, `src/jvmMain/resources/icon.ico`, `LICENSE` | `Build_Installer.bat` | Active |

## 3. จุดเริ่มต้นและเส้นทางการทำงานหลัก (Entry Points & Main Flows)
- **App Runtime Flow:** `vLabeler.exe` -> `Main.kt` -> `Version.kt` (อ่าน `app.properties`) -> `AppTheme` + `Window(title = "vLabeler v$appVersion")` -> `Starter.kt` / `Editor.kt` / `AboutDialog.kt`
- **Publish Compile Flow:** `Build_Publish.bat` -> `tools/resolve_jdk17.bat` -> Deep Clean (`Publish\`, `build\`, `gradlew clean`) -> `gradlew createDistributable` -> Export (`Publish\vLabeler.exe`, `Publish\runtime\bin\*.dll`, `Publish\app\*`, `Publish\icon.ico`)
- **Installer Release Flow:** `Build_Installer.bat` -> `tools/bump_installer_version.ps1` (อัป `gradle.properties`) -> `Build_Publish.bat --no-pause` -> `makensis tools/vLabeler_Installer.nsi` -> `Installer\vLabeler_vX.Y.Z\vLabeler_Setup_vX.Y.Z.exe` + `SHA256SUMS.txt` -> Commit `tools/installer_version.state`

## 4. แผนผังความเชื่อมโยงโมดูล (Module Dependency Map)
- `gradle.properties` -> `build.gradle.kts` -> `app.properties` -> `env/Version.kt` -> (`Main.kt`, `Starter.kt`, `AboutDialog.kt`)
- `Build_Installer.bat` -> (`tools/bump_installer_version.ps1`, `Build_Publish.bat`, `tools/vLabeler_Installer.nsi`)
- `Build_Publish.bat` -> (`tools/resolve_jdk17.bat`, `gradlew.bat`) -> `Publish/`

## 5. พื้นที่พิเศษ (Read-only / Generated / External / Excluded)
| Path | ประเภท | เหตุผล |
|---|---|---|
| `.git/` | VCS Metadata | ระบบควบคุมเวอร์ชัน ห้ามแก้ไขโดยตรง |
| `.gradle/` | Build Cache | แคชภายในของ Gradle |
| `build/` | Generated | ผลลัพธ์การคอมไพล์ชั่วคราว (ถูกล้างและสร้างใหม่โดย `Build_Publish.bat`) |
| `Publish/` | Generated | แฟ้มส่งออก `.exe`, `.dll`, `app\*` (ถูกล้างใหม่ทุกครั้งก่อนส่งออก) |
| `Installer/` | Generated | แฟ้มเก็บไฟล์ติดตั้งแยกตามเวอร์ชัน (`Installer\vLabeler_vX.Y.Z\`) |
| `dist/` | Generated | แฟ้มเก็บแพ็กเกจ Zip เดิม (`vlabeler-1.5.0-thai-win64.zip`) |
| `_snapshots/` | Backup | จุดสำรองความปลอดภัยก่อนแก้ไขไฟล์พร้อม SHA-256 Manifest |
| `logs/` | Logs | บันทึกการทำงานของสคริปต์ `.bat` (ห้ามลบโดยไม่ได้รับอนุญาต) |
| `tools/jdk-17/` | External Runtime | Portable JDK 17 สำหรับเครื่องที่ยังไม่ได้ติดตั้ง JDK 17 (`.gitignore`d) |

## 6. บันทึกการย้าย เปลี่ยนชื่อ และลบไฟล์ (Relocation Log — ต่อท้ายเท่านั้น)
| วันที่ | Path เดิม | Path ใหม่ / การดำเนินการ | เหตุผล | จุดอ้างอิงที่อัปเดตแล้ว |
|---|---|---|---|---|
| 27-12-2026 | — | สร้าง `Build_Publish.bat`, `Build_Installer.bat`, `tools/resolve_jdk17.bat`, `tools/bump_installer_version.ps1`, `tools/vLabeler_Installer.nsi`, `My_Mapping.md` | รองรับระบบคอมไพล์ `Publish\` ล้างของเก่าอัตโนมัติ และระบบสร้าง Installer พร้อม Auto-Versioning เริ่มต้น 2.0.0 | `.gitignore`, `About_Project.md`, `Handoff.md` |
| 28-12-2026 | — | สร้าง `src/jvmTest/kotlin/ChartAndAudioRegressionTest.kt`, `src/jvmTest/kotlin/env/SessionLogTest.kt`, `History/28-12-2026_10-25.น.md` | เพิ่มชุดทดสอบป้องกันบั๊ก `Index -26 out of bounds` และยืนยันระบบ Portable Markdown Session Logger (`logs/log-dd-MM-yy_HH-mm-ss.md`) | `My_Mapping.md`, `Handoff.md`, `About_Project.md` |

## 7. หมายเหตุจากผู้ใช้ (Manual Notes — ห้ามลบ)
- 
