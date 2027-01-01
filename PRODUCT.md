# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Stack

Kotlin, Jetpack Compose (Material 3) y Room, para Android Studio.

## Users

Trabajadores de caja con turnos rotativos. Unos registran al cerrar su turno; otros se ponen al día cuando se acuerdan. La app debe servir igual de bien a ambos.

## Product Purpose

Llevar un registro diario de qué días se trabajó, en qué turno, qué días no se trabajó y cuánto faltó o sobró en caja, para saber cuánto faltante habrá a fin de mes.

## Positioning

Une el calendario de turnos con la cuenta de faltantes de caja. Un turno que cruza la medianoche pertenece al día en que empezó.

## Capabilities and Constraints

- El usuario crea sus propios turnos con nombre, hora de inicio y hora de fin.
- Un día puede tener más de un turno, aunque es muy raro: no debe complicar el caso normal.
- "No trabajé" es un estado explícito, distinto de "sin registrar".
- Un turno trabajado puede marcarse como extra, como feriado o como ambos.
- Cada turno cierra dos cajas, efectivo y tarjeta. Cada una puede cuadrar, faltar o sobrar, sin depender de la otra.
- Faltante y excedente se suman por separado: el excedente no compensa el faltante, tampoco entre efectivo y tarjeta.
- Moneda por defecto: soles (S/), modificable en Configuración.
- Tema claro, oscuro o del sistema, que se elige en Configuración.
- Funciona sin cuenta y sin internet. La cuenta es opcional y solo sirve para no perder los datos.

## Brand Commitments

Nombre: Midey. Diseño moderno y agradable. Interfaz en español.
