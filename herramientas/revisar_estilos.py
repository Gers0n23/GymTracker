#!/usr/bin/env python3
"""Revisa que las pantallas migradas al rediseño Brasa + Instrumento no escriban estilos a mano.

Uso:
    python3 herramientas/revisar_estilos.py             # revisa lo listado en estilos_migrados.txt
    python3 herramientas/revisar_estilos.py --progreso  # cuenta lo que falta migrar por archivo

En una pantalla migrada no puede aparecer:
  - `fontSize =` o tamaños en sp sueltos: se usa un estilo de `BrasaType`.
  - `Color(0x...)`: se usa `BrasaColors`.
  - `RoundedCornerShape(<número>)`: se usa `BrasaShapes`.
  - colores o tipos del tema antiguo (`ui.theme.*`), salvo `Spacing` y `GymDimens`.

Sale con código 1 si encuentra algo, para poder usarlo antes de cada commit o en CI.
"""
import re
import sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
LISTA = RAIZ / "herramientas" / "estilos_migrados.txt"
UI = RAIZ / "app/src/main/java/com/gcordero/gymtracker/ui"

REGLAS = [
    ("tamaño de letra a mano (usa BrasaType)", re.compile(r"\bfontSize\s*=|\b\d+(\.\d+)?\.sp\b")),
    ("color a mano (usa BrasaColors)", re.compile(r"\bColor\(\s*0x")),
    ("radio a mano (usa BrasaShapes)", re.compile(r"RoundedCornerShape\(\s*\d")),
    ("tema antiguo (usa ui.design)", re.compile(r"import\s+com\.gcordero\.gymtracker\.ui\.theme\.(?!Spacing\b|GymDimens\b)\w+")),
]


def archivos_listados():
    if not LISTA.exists():
        return []
    rutas = []
    for linea in LISTA.read_text(encoding="utf-8").splitlines():
        linea = linea.strip()
        if not linea or linea.startswith("#"):
            continue
        p = RAIZ / linea
        if p.is_dir():
            rutas.extend(sorted(p.rglob("*.kt")))
        elif p.is_file():
            rutas.append(p)
        else:
            print(f"Aviso: no existe {linea}", file=sys.stderr)
    return rutas


def problemas(archivo):
    salida = []
    for n, texto in enumerate(archivo.read_text(encoding="utf-8").splitlines(), start=1):
        sin_comentario = texto.split("//", 1)[0]
        for nombre, regla in REGLAS:
            if regla.search(sin_comentario):
                salida.append((n, nombre, texto.strip()))
    return salida


def revisar():
    total = 0
    for archivo in archivos_listados():
        for n, nombre, texto in problemas(archivo):
            total += 1
            print(f"{archivo.relative_to(RAIZ)}:{n}: {nombre}\n    {texto}")
    if total:
        print(f"\n{total} problema(s) en pantallas migradas.")
        return 1
    print("Pantallas migradas sin estilos a mano.")
    return 0


def progreso():
    filas = []
    for archivo in sorted((UI / "screens").rglob("*.kt")) + sorted((UI / "components").rglob("*.kt")):
        n = len(problemas(archivo))
        if n:
            filas.append((n, archivo.relative_to(UI)))
    filas.sort(reverse=True)
    for n, ruta in filas:
        print(f"{n:5d}  {ruta}")
    print(f"{sum(n for n, _ in filas):5d}  en total por migrar")
    return 0


if __name__ == "__main__":
    sys.exit(progreso() if "--progreso" in sys.argv else revisar())
