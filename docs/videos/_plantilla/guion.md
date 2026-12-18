# Videotutorial: <NOMBRE DEL FLUJO>

Estado: borrador. Voz: <David o Pamela>, es-PE. Flujo de NotiPay que se explica en este video.

Objetivo: <qué queda logrado cuando el usuario termina este video>.

## Flujo real (verificado en el celular)

Describe la app pantalla por pantalla, en el orden en que las toca el usuario. Anota el nombre exacto de cada pantalla
y botón tal como se ven. Ejemplo:

1. Pantalla principal: el switch de captura, el estado del servicio, el acceso al historial.
2. <siguiente pantalla / acción>.

## Dicción

La voz recibe el texto de `narracion-tts.txt`, una frase por línea: la línea N es el cue N de `cues.json`. «NotiPay» y
«Yape» verificados en la toma (ver `receta.md`). Verbos en táctil: «toca», «desliza». Tras «toca», el botón sin comillas
en el texto de la voz; en el subtítulo con su nombre tal como se ve.

## Escenas y narración (subtítulos)

| #   | Pantalla / acción | Narración (subtítulo)                      |
| --- | ----------------- | ------------------------------------------ |
| 1   | <pantalla>        | <lo que se dice y se muestra en esa parte> |
| 2   | <pantalla>        | <...>                                      |

## Efectos del montaje (opcional, `efectos.json`)

- Difuminar: zonas que no deben leerse (p. ej. la notificación del pago simulado), con un texto encima si hace falta.
- Láminas: imágenes a pantalla completa (p. ej. un diagrama) mientras la voz explica algo que no está en la app.

## Datos de la grabación (solo de prueba)

- Token y URL de prueba. Para un pago, el de Config > «Enviar pago de prueba», difuminado en el montaje. Nunca datos
  reales de terceros ni la URL de producción en pantalla.
