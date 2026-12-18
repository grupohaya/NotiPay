#!/usr/bin/env bash
# Montaje de un videotutorial de NotiPay: grabacion.mp4 (celular, vertical) + narracion.mp3 + subtitulos quemados.
# Uso, dentro de la carpeta del tutorial (con grabacion.mp4 y narracion.mp3 presentes):
#   TRIM=1.5 ./montage.sh
# TRIM = segundos a recortar del inicio de la grabacion (lo que tarda en empezar la accion). Ajusta y reejecuta.
# Efectos opcionales (difuminar una zona, laminas a pantalla completa): efectos.json, ver efectos.py.
# Para medir una zona a difuminar: CUADRO=<segundo de la narracion> TRIM=1.5 ./montage.sh guarda cuadro.png y sale.
set -euo pipefail
cd "$(dirname "$0")"

OUT="$(basename "$PWD")" # el video sale con el nombre de la carpeta del tutorial
REC=grabacion.mp4
NARR_MP3=narracion.mp3
TRIM=${TRIM:-0}  # recorte del arranque (segundos)
OFFSET_MS=500    # la narracion entra medio segundo despues del arranque
TAIL=1.0         # cola al final (segundos)
mkdir -p work

# 1) Grabacion a CFR 25, encuadrada a 1080x1920 (escala y rellena si hiciera falta)
ffmpeg -y -v error -i "$REC" \
  -vf "scale=1080:1920:force_original_aspect_ratio=decrease,pad=1080:1920:(ow-iw)/2:(oh-ih)/2,fps=25,format=yuv420p" \
  -an work/cfr.mp4

# Modo medicion: el cuadro que se vera en el segundo CUADRO de la narracion, para ubicar las zonas de efectos.json
if [[ -n "${CUADRO:-}" ]]; then
  T=$(python3 -c "print(round($CUADRO + $OFFSET_MS/1000 + $TRIM, 3))")
  ffmpeg -y -v error -ss "$T" -i work/cfr.mp4 -frames:v 1 cuadro.png
  echo "cuadro.png: segundo $CUADRO de la narracion (1080x1920)"
  exit 0
fi

# 2) Subtitulos desde cues.json
python3 make_subs.py

# 3) Duraciones
CFR=$(ffprobe -v error -show_entries format=duration -of csv=p=0 work/cfr.mp4)
NARR=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$NARR_MP3")
DUR=$(python3 -c "print(round(min($CFR-$TRIM, $OFFSET_MS/1000+$NARR+$TAIL),3))")

# 4) Audio: narracion con el desfase, rellenada y recortada a DUR
ffmpeg -y -v error -i "$NARR_MP3" -af "adelay=${OFFSET_MS}|${OFFSET_MS},apad,atrim=0:${DUR}" -ar 48000 -ac 2 work/audio.wav

# 5) Montaje final: recorta el arranque, mezcla el audio, aplica los efectos (si hay efectos.json) y quema los
#    subtitulos. Ajusta FontSize/MarginV en efectos.py mirando el resultado (vertical, 1920 de alto).
FILTRO=$(OFFSET=$(python3 -c "print($OFFSET_MS/1000)") python3 efectos.py)
ffmpeg -y -v error -ss "$TRIM" -i work/cfr.mp4 -i work/audio.wav -t "$DUR" \
  -filter_complex "$FILTRO" -map "[v]" -map 1:a \
  -c:v libx264 -preset slow -crf 20 -r 25 -c:a aac -b:a 160k -movflags +faststart \
  "${OUT}.mp4"
ffprobe -v error -show_entries format=duration -of csv=p=0 "${OUT}.mp4"
echo "Listo: ${OUT}.mp4"
