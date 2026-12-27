package com.atlascore.android.core.content

import kotlin.math.abs

enum class DailyPhraseKind(val label: String) {
    FRASE("Frase"),
    CONSEJO("Consejo"),
    DATO("Dato curioso")
}

data class DailyPhraseItem(
    val id: String,
    val kind: DailyPhraseKind,
    val text: String
)

/**
 * Local Spanish bank of short, jargon-free daily phrases, tips and fun facts.
 * Zero network calls and zero external services.
 */
object DailyPhrases {

    val bank: List<DailyPhraseItem> = listOf(
        DailyPhraseItem("f1", DailyPhraseKind.FRASE, "Un teléfono ordenado responde mejor y te distrae menos."),
        DailyPhraseItem("f2", DailyPhraseKind.FRASE, "La mejor optimización es la que puedes deshacer en un toque."),
        DailyPhraseItem("f3", DailyPhraseKind.FRASE, "Menos ruido en segundo plano significa más batería para lo que importa."),
        DailyPhraseItem("f4", DailyPhraseKind.FRASE, "Cada pequeño ajuste suma cuando está medido con honestidad."),
        DailyPhraseItem("f5", DailyPhraseKind.FRASE, "Tu dispositivo trabaja para ti, no al revés."),
        DailyPhraseItem("f6", DailyPhraseKind.FRASE, "Mantener calma térmica alarga la vida de tu batería."),
        DailyPhraseItem("f7", DailyPhraseKind.FRASE, "La simplicidad también es velocidad."),
        DailyPhraseItem("f8", DailyPhraseKind.FRASE, "Primero revisa, después decide: siempre tienes el control."),
        DailyPhraseItem("c1", DailyPhraseKind.CONSEJO, "Si tu pantalla baja a 60 Hz al estar quieto, suele ser ahorro automático del sistema."),
        DailyPhraseItem("c2", DailyPhraseKind.CONSEJO, "Revisa la papelera antes de vaciarla: siempre puedes restaurar un archivo por error."),
        DailyPhraseItem("c3", DailyPhraseKind.CONSEJO, "En juegos largos, bajar un poco el brillo evita que el teléfono se caliente rápido."),
        DailyPhraseItem("c4", DailyPhraseKind.CONSEJO, "Usa el modo «Sin restricciones» en batería para evitar que el sistema cierre tus perfiles."),
        DailyPhraseItem("c5", DailyPhraseKind.CONSEJO, "Antes de un cambio fuerte en pantalla, recuerda que puedes pulsar «Restaurar anterior»."),
        DailyPhraseItem("c6", DailyPhraseKind.CONSEJO, "El HUD en modo píldora mínima ocupa casi nada y se pega solo al borde con imán."),
        DailyPhraseItem("c7", DailyPhraseKind.CONSEJO, "Mantén al menos un 15 % de espacio libre para que las apps abran con soltura."),
        DailyPhraseItem("c8", DailyPhraseKind.CONSEJO, "En modo Principiante todo el diario se muestra en palabras claras, sin códigos técnicos."),
        DailyPhraseItem("d1", DailyPhraseKind.DATO, "Las pantallas AMOLED apagan por completo los píxeles negros y consumen menos energía."),
        DailyPhraseItem("d2", DailyPhraseKind.DATO, "Cerrar apps una y otra vez no siempre ahorra batería: Android gestiona muchas en pausa."),
        DailyPhraseItem("d3", DailyPhraseKind.DATO, "Un grado menos de temperatura en carga rápida ayuda a cuidar la salud de la batería."),
        DailyPhraseItem("d4", DailyPhraseKind.DATO, "Los iconos con variantes permiten cambiar el aspecto del lanzador sin reinstalar nada."),
        DailyPhraseItem("d5", DailyPhraseKind.DATO, "La escala de animaciones cambia cómo sientes la fluidez aunque el procesador sea el mismo."),
        DailyPhraseItem("d6", DailyPhraseKind.DATO, "Mover el HUD unos píxeles de vez en cuando ayuda a evitar marcas fijas en pantallas OLED."),
        DailyPhraseItem("d7", DailyPhraseKind.DATO, "Las carpetas protegidas de Android existen para evitar que una app borre datos de otra."),
        DailyPhraseItem("d8", DailyPhraseKind.DATO, "En pantallas modernas, 120 Hz dibuja el doble de cuadros por segundo que 60 Hz.")
    )

    fun pickForContext(daySeed: Int, tabKey: String, offset: Int = 0): DailyPhraseItem {
        val hash = abs(daySeed * 31 + tabKey.hashCode() + offset)
        return bank[hash % bank.size]
    }

    fun pickNextRandom(currentId: String?, seed: Int): DailyPhraseItem {
        if (bank.size <= 1) return bank.first()
        val candidates = bank.filter { it.id != currentId }
        val idx = abs(seed) % candidates.size
        return candidates[idx]
    }

    fun filterByKind(kind: DailyPhraseKind): List<DailyPhraseItem> =
        bank.filter { it.kind == kind }
}
