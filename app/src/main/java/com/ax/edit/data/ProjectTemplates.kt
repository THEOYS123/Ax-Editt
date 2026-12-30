package com.ax.edit.data

data class ProjectTemplate(
    val id: String,
    val name: String,
    val descriptionId: String,
    val descriptionEn: String,
    val mainFile: String,
    val files: Map<String, String>,
)

object ProjectTemplates {
    val all: List<ProjectTemplate> = listOf(
        ProjectTemplate(
            id = "html_basic",
            name = "Basic HTML Website",
            descriptionId = "Halaman HTML5 tunggal siap preview",
            descriptionEn = "Single HTML5 page ready for preview",
            mainFile = "index.html",
            files = mapOf(
                "index.html" to """<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Ax-Edit Site</title>
  <style>
    body { margin: 0; font-family: system-ui, sans-serif; background: #090909; color: #fff; display: grid; place-items: center; min-height: 100vh; }
    .card { border: 1px solid #303030; background: #141414; padding: 32px; border-radius: 12px; max-width: 420px; text-align: center; }
    p { color: #a6a6a6; }
  </style>
</head>
<body>
  <div class="card">
    <h1>&lt;AX&gt;</h1>
    <p>Website lokal berjalan melalui 127.0.0.1 di Ax-Edit.</p>
  </div>
</body>
</html>""",
            ),
        ),
        ProjectTemplate(
            id = "html_css_js",
            name = "HTML + CSS + JavaScript",
            descriptionId = "Struktur web modular 3 file dengan counter interaktif",
            descriptionEn = "Modular 3-file web project with interactive counter",
            mainFile = "index.html",
            files = mapOf(
                "index.html" to """<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Ax-Edit Web App</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <main class="panel">
    <span class="badge">AX-EDIT LOCALHOST</span>
    <h1>Web App Starter</h1>
    <p>Edit <code>index.html</code>, <code>style.css</code>, atau <code>script.js</code> lalu preview.</p>
    <div class="counter">
      <button id="dec" type="button">-</button>
      <span id="val">0</span>
      <button id="inc" type="button">+</button>
    </div>
  </main>
  <script src="script.js"></script>
</body>
</html>""",
                "style.css" to """* { box-sizing: border-box; }
body {
  margin: 0;
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: #090909;
  color: #ffffff;
  font-family: system-ui, -apple-system, sans-serif;
  padding: 20px;
}
.panel {
  width: 100%;
  max-width: 400px;
  border: 1px solid #303030;
  background: #141414;
  border-radius: 14px;
  padding: 28px;
}
.badge {
  font-size: 11px;
  letter-spacing: 0.12em;
  color: #a6a6a6;
  border: 1px solid #303030;
  padding: 4px 10px;
  border-radius: 99px;
}
h1 { margin: 16px 0 8px; font-size: 24px; }
p { color: #a6a6a6; font-size: 14px; line-height: 1.5; }
code { background: #1d1d1d; padding: 2px 6px; border-radius: 4px; color: #fff; }
.counter { display: flex; align-items: center; gap: 16px; margin-top: 24px; }
button {
  width: 44px; height: 44px; border-radius: 8px;
  border: 1px solid #303030; background: #fff; color: #090909;
  font-size: 20px; font-weight: 700; cursor: pointer;
}
#val { font-size: 24px; font-weight: 700; min-width: 40px; text-align: center; }""",
                "script.js" to """let count = 0;
const valEl = document.getElementById('val');
document.getElementById('inc').addEventListener('click', () => {
  count += 1;
  valEl.textContent = String(count);
});
document.getElementById('dec').addEventListener('click', () => {
  count -= 1;
  valEl.textContent = String(count);
});""",
            ),
        ),
        ProjectTemplate(
            id = "landing_page",
            name = "Landing Page",
            descriptionId = "Halaman landing monokrom modern",
            descriptionEn = "Modern monochrome landing page",
            mainFile = "index.html",
            files = mapOf(
                "index.html" to """<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Landing Page — Ax-Edit</title>
  <link rel="stylesheet" href="assets/style.css" />
</head>
<body>
  <header>
    <div class="logo">&lt;AX&gt;</div>
    <nav><a href="#features">Fitur</a></nav>
  </header>
  <section class="hero">
    <h1>Bangun lebih cepat langsung dari Android.</h1>
    <p>Workspace monokrom ringan untuk kode, file, dan preview localhost.</p>
    <a class="cta" href="#features">Mulai Sekarang</a>
  </section>
  <section id="features" class="grid">
    <article><h3>Offline First</h3><p>Semua file tersimpan lokal tanpa akun.</p></article>
    <article><h3>Auto Detect</h3><p>27+ bahasa dikenali secara otomatis.</p></article>
    <article><h3>Localhost</h3><p>Preview HTML, CSS, dan JS di 127.0.0.1.</p></article>
  </section>
</body>
</html>""",
                "assets/style.css" to """* { box-sizing: border-box; margin: 0; padding: 0; }
body { background: #090909; color: #fff; font-family: system-ui, sans-serif; padding: 24px; }
header { display: flex; justify-content: space-between; align-items: center; padding-bottom: 24px; border-bottom: 1px solid #303030; }
.logo { font-weight: 800; letter-spacing: 0.08em; }
nav a { color: #a6a6a6; text-decoration: none; font-size: 14px; }
.hero { padding: 56px 0; max-width: 560px; }
.hero h1 { font-size: 32px; line-height: 1.15; margin-bottom: 14px; }
.hero p { color: #a6a6a6; margin-bottom: 24px; }
.cta { display: inline-block; background: #fff; color: #090909; padding: 12px 22px; border-radius: 8px; text-decoration: none; font-weight: 600; }
.grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 14px; }
article { border: 1px solid #303030; background: #141414; padding: 18px; border-radius: 10px; }
article p { color: #a6a6a6; font-size: 13px; margin-top: 6px; }""",
            ),
        ),
        ProjectTemplate(
            id = "portfolio",
            name = "Simple Portfolio",
            descriptionId = "Portofolio developer minimalis hitam putih",
            descriptionEn = "Minimalist black & white developer portfolio",
            mainFile = "index.html",
            files = mapOf(
                "index.html" to """<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Portfolio</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <main>
    <p class="eyebrow">DEVELOPER PORTFOLIO</p>
    <h1>THEOYS123</h1>
    <p class="bio">Membangun aplikasi Android native dan tools pemrograman yang ringan.</p>
    <div class="links">
      <a href="https://github.com/THEOYS123">GitHub</a>
      <a href="https://t.me/flood12333">Telegram</a>
    </div>
    <section class="projects">
      <div class="item"><strong>Ax-Edit</strong><span>Advanced Android Code Editor</span></div>
    </section>
  </main>
</body>
</html>""",
                "style.css" to """body { background: #090909; color: #fff; font-family: system-ui, sans-serif; margin: 0; padding: 32px 20px; }
main { max-width: 540px; margin: auto; }
.eyebrow { color: #a6a6a6; font-size: 11px; letter-spacing: 0.16em; }
h1 { font-size: 36px; margin: 8px 0; }
.bio { color: #a6a6a6; line-height: 1.6; }
.links { display: flex; gap: 12px; margin: 20px 0 32px; }
.links a { color: #090909; background: #fff; padding: 10px 16px; border-radius: 6px; text-decoration: none; font-size: 13px; font-weight: 600; }
.item { border: 1px solid #303030; background: #141414; padding: 16px; border-radius: 10px; display: flex; justify-content: space-between; }
.item span { color: #a6a6a6; font-size: 13px; }""",
            ),
        ),
        ProjectTemplate(
            id = "json_config",
            name = "JSON Configuration",
            descriptionId = "Konfigurasi proyek JSON terstruktur",
            descriptionEn = "Structured JSON configuration files",
            mainFile = "config.json",
            files = mapOf(
                "config.json" to """{
  "app": "Ax-Edit Project",
  "version": "1.0.0",
  "environment": "local",
  "features": {
    "autoDetect": true,
    "autosave": true
  }
}""",
                "schema.json" to """{
  "${'$'}schema": "https://json-schema.org/draft/2020-12/schema",
  "title": "AppConfig",
  "type": "object",
  "required": ["app", "version"]
}""",
            ),
        ),
        ProjectTemplate(
            id = "python_script",
            name = "Python Script",
            descriptionId = "Struktur skrip Python (edit saja, tanpa runtime)",
            descriptionEn = "Python script layout (edit only, no built-in runtime)",
            mainFile = "main.py",
            files = mapOf(
                "main.py" to """#!/usr/bin/env python3
from utils import format_banner


def main() -> None:
    print(format_banner("Ax-Edit Python Project"))


if __name__ == "__main__":
    main()""",
                "utils.py" to """def format_banner(title: str) -> str:
    line = "=" * (len(title) + 4)
    return f"{line}\n| {title} |\n{line}" """,
                "README.md" to "# Python Project\n\nDibuat dengan Ax-Edit. Catatan: aplikasi mengedit kode Python tetapi tidak menyertakan runtime Python.\n",
            ),
        ),
        ProjectTemplate(
            id = "php_structure",
            name = "PHP Project Structure",
            descriptionId = "Struktur folder PHP dasar (edit saja, tanpa server PHP)",
            descriptionEn = "Basic PHP project layout (edit only, no PHP runtime)",
            mainFile = "public/index.php",
            files = mapOf(
                "public/index.php" to """<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/bootstrap.php';

echo render_status('Ax-Edit PHP Starter');""",
                "src/bootstrap.php" to """<?php
declare(strict_types=1);

function render_status(string ${'$'}title): string {
    return json_encode([
        'title' => ${'$'}title,
        'status' => 'ok',
    ], JSON_PRETTY_PRINT) ?: '{}';
}""",
                "config/app.php" to """<?php
return [
    'name' => 'Ax-Edit PHP Project',
    'debug' => true,
];""",
            ),
        ),
        ProjectTemplate(
            id = "simple_web_app",
            name = "Simple Web App",
            descriptionId = "Aplikasi web multi-halaman (Home, About, Contact, CSS, JS)",
            descriptionEn = "Multi-page web app (Home, About, Contact, CSS, JS)",
            mainFile = "index.html",
            files = mapOf(
                "index.html" to """<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Ax-Edit Web App</title>
  <link rel="stylesheet" href="css/style.css" />
</head>
<body>
  <nav><a href="index.html">Home</a><a href="pages/about.html">About</a><a href="pages/contact.html">Contact</a></nav>
  <main class="card"><h1>Home</h1><p id="status">Memuat...</p></main>
  <script src="js/app.js"></script>
</body>
</html>""",
                "pages/about.html" to """<!DOCTYPE html>
<html lang="id">
<head><meta charset="UTF-8" /><title>About</title><link rel="stylesheet" href="../css/style.css" /></head>
<body>
  <nav><a href="../index.html">Home</a><a href="about.html">About</a><a href="contact.html">Contact</a></nav>
  <main class="card"><h1>About</h1><p>Halaman nested dengan stylesheet relatif.</p></main>
</body>
</html>""",
                "pages/contact.html" to """<!DOCTYPE html>
<html lang="id">
<head><meta charset="UTF-8" /><title>Contact</title><link rel="stylesheet" href="../css/style.css" /></head>
<body>
  <nav><a href="../index.html">Home</a><a href="about.html">About</a><a href="contact.html">Contact</a></nav>
  <main class="card"><h1>Contact</h1><p>GitHub: THEOYS123 • Telegram: @flood12333</p></main>
</body>
</html>""",
                "css/style.css" to """body { margin: 0; font-family: system-ui, sans-serif; background: #090909; color: #fff; padding: 20px; }
nav { display: flex; gap: 14px; margin-bottom: 20px; }
nav a { color: #a6a6a6; text-decoration: none; }
.card { border: 1px solid #303030; background: #141414; border-radius: 12px; padding: 24px; }""",
                "js/app.js" to """const statusEl = document.getElementById('status');
if (statusEl) statusEl.textContent = 'Multi-page Localhost Preview aktif!';""",
            ),
        ),
        ProjectTemplate(
            id = "java_project",
            name = "Java Project",
            descriptionId = "Struktur proyek Java dasar (edit saja, tanpa compiler JDK)",
            descriptionEn = "Basic Java project structure (edit only, no bundled JDK)",
            mainFile = "src/Main.java",
            files = mapOf(
                "src/Main.java" to """public class Main {
    public static void main(String[] args) {
        System.out.println("Hello from Ax-Edit Java Project!");
    }
}""",
                "README.md" to "# Java Project\n\nDibuat di Ax-Edit. Catatan: aplikasi tidak menyertakan compiler/runtime JDK.\n",
            ),
        ),
        ProjectTemplate(
            id = "kotlin_project",
            name = "Kotlin Project",
            descriptionId = "Struktur proyek Kotlin dasar (edit saja, tanpa compiler kotlinc)",
            descriptionEn = "Basic Kotlin project structure (edit only, no bundled kotlinc)",
            mainFile = "src/Main.kt",
            files = mapOf(
                "src/Main.kt" to """fun main() {
    println("Hello from Ax-Edit Kotlin Project!")
}""",
                "README.md" to "# Kotlin Project\n\nDibuat di Ax-Edit. Catatan: aplikasi tidak menyertakan compiler/runtime Kotlin.\n",
            ),
        ),
    )
}
