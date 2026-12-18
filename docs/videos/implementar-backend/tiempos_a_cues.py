"""Pone en cues.json los tiempos reales de la narracion, frase por frase.

Uso, dentro de la carpeta del tutorial:
    python3 tiempos_a_cues.py tiempos.json

narracion-tts.txt tiene una frase por linea y cues.json una entrada por frase, en el mismo orden (la linea N de la
narracion es el cue N). Este script deja los textos de cues.json tal cual (son los subtitulos) y cambia solo los
tiempos de inicio y fin.

tiempos.json puede ser:
- La respuesta de ElevenLabs "text-to-speech with timestamps": {"alignment": {"characters": [...],
  "character_start_times_seconds": [...], "character_end_times_seconds": [...]}}.
- Una transcripcion de narracion.mp3 con tiempos por palabra (ElevenLabs Scribe u otra):
  {"words": [{"text": "Hola", "start": 0.12, "end": 0.40}, ...]}.
Las palabras se emparejan sin importar tildes, mayusculas ni signos, asi que una transcripcion con pequenas
diferencias (p. ej. "200" en vez de "doscientos") igual calza por las palabras vecinas.
"""
import difflib
import json
import re
import sys
import unicodedata


def normalizar(palabra):
    sin_tildes = "".join(c for c in unicodedata.normalize("NFKD", palabra) if not unicodedata.combining(c))
    return re.sub(r"[^a-z0-9]", "", sin_tildes.lower())


def palabras_con_tiempo(datos):
    """Lista de (palabra normalizada, inicio, fin) desde cualquiera de los dos formatos."""
    if "words" in datos:
        return [(normalizar(w["text"]), w["start"], w["end"]) for w in datos["words"]
                if w.get("type", "word") == "word" and normalizar(w["text"])]
    al = datos.get("alignment") or datos.get("normalized_alignment") or datos
    salida, actual, ini, fin = [], "", None, None
    for c, a, b in zip(al["characters"], al["character_start_times_seconds"], al["character_end_times_seconds"]):
        if c.isspace():
            if normalizar(actual):
                salida.append((normalizar(actual), ini, fin))
            actual, ini = "", None
            continue
        if ini is None:
            ini = a
        actual, fin = actual + c, b
    if normalizar(actual):
        salida.append((normalizar(actual), ini, fin))
    return salida


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    fuente = palabras_con_tiempo(json.load(open(sys.argv[1], encoding="utf-8")))
    lineas = [re.sub(r"<[^>]+>", " ", l).strip() for l in open("narracion-tts.txt", encoding="utf-8")]
    lineas = [l for l in lineas if l]
    cues = json.load(open("cues.json", encoding="utf-8"))
    if len(lineas) != len(cues):
        sys.exit(f"narracion-tts.txt tiene {len(lineas)} frases y cues.json {len(cues)}: deben ser las mismas")

    tts, linea_de = [], []
    for n, l in enumerate(lineas):
        for p in l.split():
            if normalizar(p):
                tts.append(normalizar(p))
                linea_de.append(n)

    # Empareja palabra por palabra; cada palabra de la narracion toma el tiempo de su pareja en la fuente
    pareja = {}
    for bloque in difflib.SequenceMatcher(None, tts, [w for w, _, _ in fuente], autojunk=False).get_matching_blocks():
        for k in range(bloque.size):
            pareja[bloque.a + k] = bloque.b + k

    # Por frase: sus palabras y, de ellas, las emparejadas (indices en la fuente)
    todas = [[i for i, ln in enumerate(linea_de) if ln == n] for n in range(len(cues))]
    emparejadas = [[pareja[i] for i in t if i in pareja] for t in todas]
    sin_tiempo = [n + 1 for n, e in enumerate(emparejadas) if not e]
    if sin_tiempo:
        sys.exit(f"No se encontraron en el audio las frases {sin_tiempo}: revisa que la narracion sea la del texto")

    for n, cue in enumerate(cues):
        ini, fin = emparejadas[n][0], emparejadas[n][-1]
        # Si la primera o la ultima palabra no calzo (la transcripcion la escribio distinto), la frase se extiende
        # hasta las palabras de la fuente que quedan entre ella y la frase vecina.
        if todas[n][0] not in pareja and n > 0:
            ini = min(ini, emparejadas[n - 1][-1] + 1)
        if todas[n][-1] not in pareja:
            fin = max(fin, (emparejadas[n + 1][0] if n + 1 < len(cues) else len(fuente)) - 1)
        cue[0] = round(fuente[ini][1], 2)
        cue[1] = round(fuente[fin][2], 2)

    with open("cues.json", "w", encoding="utf-8") as f:
        f.write("[\n" + ",\n".join("  " + json.dumps(c, ensure_ascii=False) for c in cues) + "\n]\n")
    print(f"cues.json: {len(cues)} frases con los tiempos del audio ({len(pareja)}/{len(tts)} palabras emparejadas)")


if __name__ == "__main__":
    main()
