package com.ax.edit.data

object DefaultSnippets {
    val builtIn: List<SnippetItem> = listOf(
        SnippetItem(
            id = "builtin_html_boilerplate",
            title = "HTML Boilerplate",
            category = "Web",
            language = "HTML",
            description = "Struktur HTML5 dasar responsif",
            isBuiltIn = true,
            code = """<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Ax-Edit Document</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <main>
    <h1>Hello Ax-Edit</h1>
    <p>Mulai edit kode Anda dari sini.</p>
  </main>
  <script src="app.js"></script>
</body>
</html>""",
        ),
        SnippetItem(
            id = "builtin_css_reset",
            title = "CSS Reset",
            category = "Web",
            language = "CSS",
            description = "Reset gaya monokrom modern",
            isBuiltIn = true,
            code = """*, *::before, *::after {
  box-sizing: border-box;
  margin: 0;
  padding: 0;
}

body {
  background: #090909;
  color: #ffffff;
  font-family: system-ui, -apple-system, sans-serif;
  line-height: 1.5;
  -webkit-font-smoothing: antialiased;
}""",
        ),
        SnippetItem(
            id = "builtin_js_function",
            title = "JavaScript Function",
            category = "Web",
            language = "JavaScript",
            description = "Fungsi async dengan penanganan error",
            isBuiltIn = true,
            code = """async function handleAction(payload) {
  try {
    if (!payload) {
      throw new Error('Payload kosong');
    }
    const result = { ok: true, data: payload };
    return result;
  } catch (err) {
    console.error('Error:', err.message);
    return { ok: false, error: err.message };
  }
}""",
        ),
        SnippetItem(
            id = "builtin_php_basic",
            title = "PHP Basic",
            category = "Backend",
            language = "PHP",
            description = "Template skrip PHP dasar",
            isBuiltIn = true,
            code = """<?php
declare(strict_types=1);

header('Content-Type: application/json; charset=utf-8');

${'$'}response = [
    'app' => 'Ax-Edit',
    'status' => 'ready',
    'timestamp' => time(),
];

echo json_encode(${'$'}response, JSON_PRETTY_PRINT);""",
        ),
        SnippetItem(
            id = "builtin_json_structure",
            title = "JSON Structure",
            category = "Config",
            language = "JSON",
            description = "Konfigurasi JSON dasar",
            isBuiltIn = true,
            code = """{
  "name": "ax-edit-project",
  "version": "1.0.0",
  "private": true,
  "author": "THEOYS123",
  "settings": {
    "theme": "dark",
    "tabSize": 4
  }
}""",
        ),
        SnippetItem(
            id = "builtin_python_basic",
            title = "Python Basic",
            category = "Scripting",
            language = "Python",
            description = "Entry point skrip Python 3",
            isBuiltIn = true,
            code = """#!/usr/bin/env python3
from dataclasses import dataclass


@dataclass
class WorkspaceConfig:
    name: str
    version: str = "1.0.0"


def main() -> None:
    cfg = WorkspaceConfig(name="Ax-Edit")
    print(f"Running {cfg.name} v{cfg.version}")


if __name__ == "__main__":
    main()""",
        ),
    )
}
