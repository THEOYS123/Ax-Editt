# Ax-Edit — Advanced Android Code Editor

**Ax-Edit** adalah editor kode dan text editor Android native bernuansa monokrom hitam-putih yang dirancang sebagai ruang kerja pemrograman ringan, cepat, offline, dan profesional langsung di smartphone.

- **Application ID**: `com.ax.edit`
- **Developer / Owner**: THEOYS123
- **GitHub**: https://github.com/THEOYS123
- **Telegram**: https://t.me/flood1233
- **Bahasa**: Bahasa Indonesia (utama) & English (alternatif)

## Fitur Utama

1. **One-Time Opening Screen (`Welcome To Ax-Edit`)**
   - Tampil **hanya satu kali** setelah instalasi pertama selama **2 detik**.
   - Disimpan secara permanen di DataStore Preferences (`has_seen_welcome`).
   - Tidak mengulang saat rotasi layar, kembali dari background, atau pembersihan cache.
2. **Desain Monokrom Hitam & Putih**
   - **Dark Theme (Default)**: `#090909`, `#141414`, `#1D1D1D`, `#303030`, `#FFFFFF`, `#A6A6A6`, `#666666`.
   - **Light Theme**: `#FFFFFF`, `#F5F5F5`, `#EBEBEB`, `#DADADA`, `#111111`, `#666666`, `#A0A0A0`.
3. **Advanced Code Editor**
   - Multi-tab dengan indikator perubahan belum tersimpan (`dirty`), peringatan sebelum menutup tab.
   - Syntax highlighting monokrom tonal (via `VisualTransformation`), nomor baris, sorot baris aktif, bracket matching, optional minimap, whitespace & line-ending visualization.
   - Undo/Redo per tab, Auto-Indentation, Auto-Closing Brackets/Quotes, Find & Replace (Case, Whole Word, Regex, Replace All), Go to Line, Duplicate/Delete/Move Line Up & Down, Comment/Uncomment, Format Document.
   - Scrollable Coding Toolbar di atas keyboard dengan shortcut kontekstual per bahasa.
   - Autosave debounced dengan atomic write & crash recovery draft.
4. **Automatic Language Detection (27+ Bahasa)**
   - Mendeteksi berdasarkan ekstensi file, shebang, signature konten, dan heuristik sintaks secara langsung saat kode ditempel.
   - Mendukung HTML, CSS, JavaScript, TypeScript, JSX, TSX, JSON, XML, PHP, Python, Java, Kotlin, C, C++, C#, Go, Rust, Swift, Dart, Ruby, Lua, Shell, Bash, SQL, YAML, Markdown, dan Plain Text.
5. **Localhost Website Preview (`127.0.0.1`)**
   - Embedded lightweight HTTP/1.1 server yang **hanya mendengarkan di `127.0.0.1`** (port lokal acak).
   - Perlindungan path traversal (`canonicalFile` check), MIME type lengkap, header `Cache-Control: no-store`.
   - WebView hardened (`allowFileAccess = false`, `allowContentAccess = false`, tanpa JS native bridge).
   - Kontrol Start/Stop, Refresh, Back/Forward, Home, Copy URL, Open in Browser, Fullscreen, Live Preview (Manual / Auto / After Save).
6. **File Manager & Project Workspace**
   - Storage Access Framework (SAF) dengan persistable URI permissions — tanpa meminta izin penyimpanan luas.
   - 7 template proyek nyata (`Basic HTML Website`, `HTML + CSS + JS`, `Landing Page`, `Simple Portfolio`, `JSON Config`, `Python Script`, `PHP Project Structure`).
   - Impor/Ekspor ZIP dengan proteksi Zip-Slip, copy/move/rename/duplicate/delete, multi-select, favorite folders, share via `FileProvider`.
7. **Snippet Manager & Global Search**
   - 6 snippet bawaan + buat/edit/hapus/cari/impor/ekspor JSON dan sisipkan langsung ke posisi cursor.
   - Global search & replace lintas workspace dengan dukungan Case Sensitive, Whole Word, dan Regex.
8. **22 Developer Tools (100% Offline & Fungsional)**
   - JSON Formatter & Validator, HTML Formatter & Preview, CSS Formatter & Minifier, JS Minifier, Base64 Encode/Decode, URL Encode/Decode, Text Formatter, Line Sorter, Duplicate Remover, Whitespace Cleaner, Case Converter, Char/Word Counter, Diff Checker, Hash Calculator (MD5/SHA-1/SHA-256/SHA-512), File Info Viewer, Encoding Converter.
9. **Developer & Owner Page**
   - Identitas resmi **THEOYS123** dengan tombol Visit GitHub, Contact via Telegram, Copy GitHub Username, Copy Telegram Username.

## Batasan Runtime

Ax-Edit merender dan menjalankan **HTML, CSS, dan JavaScript** melalui localhost WebView. Bahasa server atau terkompilasi seperti **Python, PHP, Java, Kotlin, C, C++** dapat dibuka, diedit, dan diberi syntax highlighting secara penuh, tetapi runtime eksekusi lokal untuk bahasa tersebut tidak disertakan.

## Teknologi

- Kotlin + Jetpack Compose + Material 3
- MVVM (`ViewModel` + `StateFlow`)
- Android DataStore Preferences
- Navigation Compose
- Storage Access Framework (`DocumentsContract`, `OpenDocument`, `OpenDocumentTree`)
- Embedded `ServerSocket` HTTP/1.1 Loopback Server + Android WebView
- Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`)

## Struktur Project

```text
.
├── .github/workflows/android-apk.yml   # GitHub Actions build & upload APK
├── app/
│   ├── build.gradle.kts                # Konfigurasi app (applicationId = com.ax.edit)
│   └── src/
│       ├── main/java/com/
│       │   ├── example/MainActivity.kt # Entry point & NavHost
│       │   └── ax/edit/
│       │       ├── data/               # Models, DataStore, WorkspaceRepo, Templates, Snippets
│       │       ├── engine/             # LanguageDetector, SyntaxHighlighter, EditorOps, JsonLite, DevTools
│       │       ├── server/             # LocalhostServer (127.0.0.1)
│       │       └── ui/                 # Theme, i18n, ViewModel, Components, Screens
│       ├── main/res/                   # Adaptive icon, vector logo, fonts, XML configs
│       └── test/java/com/ax/edit/      # Unit & Robolectric tests
├── gradle/libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

## Membuka di Android Studio

1. Clone atau ekstrak repository ini.
2. Buka folder root di Android Studio.
3. Tunggu Gradle sync selesai.
4. Pilih perangkat atau emulator dan tekan **Run** (`app`).

## Push ke GitHub & GitHub Actions APK Workflow

```bash
git init
git add .
git commit -m "Initial Ax-Edit Android release"
git branch -M main
git remote add origin https://github.com/THEOYS123/Ax-Edit.git
git push -u origin main
```

### Menjalankan Workflow Manual

1. Buka repository Anda di GitHub.
2. Masuk ke tab **Actions**.
3. Pilih workflow **Ax-Edit Android APK**.
4. Klik **Run workflow** → pilih branch → **Run workflow**.

### Mengunduh & Menginstal APK

1. Tunggu workflow selesai hingga berstatus hijau (berhasil).
2. Buka run workflow tersebut.
3. Gulir ke bagian **Artifacts**.
4. Unduh **Ax-Edit-Android-APK** (berisi `app-debug.apk`).
5. Ekstrak file ZIP di perangkat Android dan instal `app-debug.apk` (izinkan *Install unknown apps* bila diminta).

## Troubleshooting

- **`gradlew: Permission denied`**: Jalankan `chmod +x gradlew` sebelum menjalankan build.
- **Konflik SDK / Java**: Pastikan menggunakan JDK 17 di Android Studio dan CI.
- **WebView preview kosong**: Pastikan proyek memiliki `index.html` atau pilih file HTML secara manual dari menu `HTML ▾` di toolbar Preview.
