package com.atlascore.android.core.system

import android.os.Build
import com.atlascore.android.core.model.RiskLevel

enum class DevOptionCategory(val label: String) {
    ANIMACIONES("Animaciones"),
    DEPURACION("Depuración"),
    RED("Red"),
    RENDERIZADO("Renderizado"),
    ENTRADA("Entrada"),
    AUDIO("Audio"),
    ENERGIA("Energía"),
    PANTALLA("Pantalla"),
    DIAGNOSTICO("Diagnóstico")
}

enum class DevOptionRequirement(val label: String) {
    STANDARD("Solo lectura / Ajustes"),
    WRITE_SECURE_OR_SHIZUKU("Shizuku o WRITE_SECURE_SETTINGS"),
    SHIZUKU_UID2000("Shizuku UID 2000"),
    SYSTEM_SETTINGS_ONLY("Solo Ajustes de Android")
}

data class DeveloperOptionSpec(
    val id: String,
    val category: DevOptionCategory,
    val title: String,
    val plainDescription: String,
    val normalValue: String,
    val optimalValue: String,
    val normalLabel: String,
    val optimalLabel: String,
    val risk: RiskLevel,
    val riskNote: String,
    val requirement: DevOptionRequirement,
    val minApi: Int = 29,
    val readCommand: List<String>? = null,
    val writeCommandPrefix: List<String>? = null,
    val doubleConfirmRecommended: Boolean = false
) {
    fun isCompatible(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= minApi
}

/**
 * Single authoritative registry of actionable and inspectable Android Developer Options
 * across all 9 categories with Normal / Recommended Optimal / Revert definitions.
 */
object DeveloperOptionsRegistry {

    val allOptions: List<DeveloperOptionSpec> = listOf(
        // 1. Animaciones
        DeveloperOptionSpec(
            id = "dev.anim_window",
            category = DevOptionCategory.ANIMACIONES,
            title = "Escala de animación de ventana",
            plainDescription = "Velocidad con la que se abren y cierran las ventanas.",
            normalValue = "1.0",
            optimalValue = "0.2",
            normalLabel = "1.0x (Normal)",
            optimalLabel = "0.2x (Ágil recomendado)",
            risk = RiskLevel.SEGURO,
            riskNote = "Totalmente reversible en cualquier momento.",
            requirement = DevOptionRequirement.WRITE_SECURE_OR_SHIZUKU,
            readCommand = listOf("settings", "get", "global", "window_animation_scale"),
            writeCommandPrefix = listOf("settings", "put", "global", "window_animation_scale")
        ),
        DeveloperOptionSpec(
            id = "dev.anim_transition",
            category = DevOptionCategory.ANIMACIONES,
            title = "Escala de animación de transición",
            plainDescription = "Duración del cambio al pasar de una pantalla a otra.",
            normalValue = "1.0",
            optimalValue = "0.2",
            normalLabel = "1.0x (Normal)",
            optimalLabel = "0.2x (Ágil recomendado)",
            risk = RiskLevel.SEGURO,
            riskNote = "Totalmente reversible.",
            requirement = DevOptionRequirement.WRITE_SECURE_OR_SHIZUKU,
            readCommand = listOf("settings", "get", "global", "transition_animation_scale"),
            writeCommandPrefix = listOf("settings", "put", "global", "transition_animation_scale")
        ),
        DeveloperOptionSpec(
            id = "dev.anim_animator",
            category = DevOptionCategory.ANIMACIONES,
            title = "Escala de duración de animador",
            plainDescription = "Ritmo de barras de progreso y efectos de botones.",
            normalValue = "1.0",
            optimalValue = "0.2",
            normalLabel = "1.0x (Normal)",
            optimalLabel = "0.2x (Ágil recomendado)",
            risk = RiskLevel.SEGURO,
            riskNote = "En 0.0x algunas apps pueden omitir transiciones visuales.",
            requirement = DevOptionRequirement.WRITE_SECURE_OR_SHIZUKU,
            readCommand = listOf("settings", "get", "global", "animator_duration_scale"),
            writeCommandPrefix = listOf("settings", "put", "global", "animator_duration_scale")
        ),

        // 2. Depuración
        DeveloperOptionSpec(
            id = "dev.adb_state",
            category = DevOptionCategory.DEPURACION,
            title = "Estado de depuración USB (ADB)",
            plainDescription = "Muestra si la depuración por USB está activa en este teléfono.",
            normalValue = "0",
            optimalValue = "0",
            normalLabel = "Desactivada (recomendada fuera de pruebas)",
            optimalLabel = "Abrir Ajustes de desarrollador",
            risk = RiskLevel.NORMAL,
            riskNote = "Por seguridad, Android exige activar o desactivar ADB manualmente desde Ajustes.",
            requirement = DevOptionRequirement.SYSTEM_SETTINGS_ONLY,
            readCommand = listOf("settings", "get", "global", "adb_enabled")
        ),
        DeveloperOptionSpec(
            id = "dev.stay_on_plugged",
            category = DevOptionCategory.DEPURACION,
            title = "Pantalla activa al cargar",
            plainDescription = "Evita que la pantalla se apague mientras está conectada por USB/AC.",
            normalValue = "0",
            optimalValue = "3",
            normalLabel = "Apagar normal (0)",
            optimalLabel = "Activa en AC/USB (3)",
            risk = RiskLevel.NORMAL,
            riskNote = "En pantallas OLED mantener imagen fija mucho tiempo puede aumentar desgaste.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            readCommand = listOf("settings", "get", "global", "stay_on_while_plugged_in"),
            writeCommandPrefix = listOf("settings", "put", "global", "stay_on_while_plugged_in")
        ),

        // 3. Red
        DeveloperOptionSpec(
            id = "dev.wifi_throttle",
            category = DevOptionCategory.RED,
            title = "Limitación de búsqueda Wi-Fi",
            plainDescription = "Limita la frecuencia con que las apps escanean redes Wi-Fi en segundo plano.",
            normalValue = "1",
            optimalValue = "1",
            normalLabel = "Activa (ahorro de batería)",
            optimalLabel = "0 (Máxima frecuencia en pruebas)",
            risk = RiskLevel.SEGURO,
            riskNote = "Desactivarla aumenta escaneos Wi-Fi en fondo y consumo leve de batería.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            readCommand = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"),
            writeCommandPrefix = listOf("settings", "put", "global", "wifi_scan_throttle_enabled")
        ),
        DeveloperOptionSpec(
            id = "dev.private_dns",
            category = DevOptionCategory.RED,
            title = "Modo de DNS privado",
            plainDescription = "Controla si el cifrado DNS sobre TLS está desactivado, automático o fijo.",
            normalValue = "opportunistic",
            optimalValue = "opportunistic",
            normalLabel = "Automático (opportunistic)",
            optimalLabel = "Automático (recomendado)",
            risk = RiskLevel.AVANZADO,
            riskNote = "Cambiar a hostname o apagar DNS puede afectar redes públicas o captivas.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            readCommand = listOf("settings", "get", "global", "private_dns_mode"),
            writeCommandPrefix = listOf("settings", "put", "global", "private_dns_mode"),
            doubleConfirmRecommended = true
        ),

        // 4. Renderizado
        DeveloperOptionSpec(
            id = "dev.hwui_renderer",
            category = DevOptionCategory.RENDERIZADO,
            title = "Motor de renderizado 2D (HWUI)",
            plainDescription = "Elige entre OpenGL ES (SkiaGL), Vulkan o ANGLE según soporte real.",
            normalValue = "skiagl",
            optimalValue = "skiavk",
            normalLabel = "OpenGL ES (skiagl)",
            optimalLabel = "Vulkan (skiavk)",
            risk = RiskLevel.AVANZADO,
            riskNote = "En algunos fabricantes un motor distinto puede causar parpadeos hasta revertir o reiniciar la app.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            readCommand = listOf("getprop", "debug.hwui.renderer"),
            writeCommandPrefix = listOf("setprop", "debug.hwui.renderer"),
            doubleConfirmRecommended = true
        ),
        DeveloperOptionSpec(
            id = "dev.window_blurs",
            category = DevOptionCategory.RENDERIZADO,
            title = "Desactivar desenfoques de ventana",
            plainDescription = "Apaga transparencias y desenfoque de fondo para reducir carga de GPU en UI.",
            normalValue = "0",
            optimalValue = "1",
            normalLabel = "Desenfoques activos (0)",
            optimalLabel = "Sin desenfoques (1 · más ligero)",
            risk = RiskLevel.SEGURO,
            riskNote = "Solo cambia estética de fondos translúcidos en Android 12+.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            minApi = 31,
            readCommand = listOf("settings", "get", "global", "disable_window_blurs"),
            writeCommandPrefix = listOf("settings", "put", "global", "disable_window_blurs")
        ),

        // 5. Entrada
        DeveloperOptionSpec(
            id = "dev.show_touches",
            category = DevOptionCategory.ENTRADA,
            title = "Mostrar toques en pantalla",
            plainDescription = "Muestra un punto visual cada vez que tocas la pantalla.",
            normalValue = "0",
            optimalValue = "1",
            normalLabel = "Oculto (0)",
            optimalLabel = "Visible (1 · útil al grabar)",
            risk = RiskLevel.SEGURO,
            riskNote = "Visual únicamente; sin riesgo.",
            requirement = DevOptionRequirement.WRITE_SECURE_OR_SHIZUKU,
            readCommand = listOf("settings", "get", "system", "show_touches"),
            writeCommandPrefix = listOf("settings", "put", "system", "show_touches")
        ),
        DeveloperOptionSpec(
            id = "dev.pointer_location",
            category = DevOptionCategory.ENTRADA,
            title = "Ubicación del puntero",
            plainDescription = "Muestra barra superior con coordenadas X/Y y trazos táctiles en tiempo real.",
            normalValue = "0",
            optimalValue = "0",
            normalLabel = "Desactivado (0)",
            optimalLabel = "Activar para diagnóstico táctil (1)",
            risk = RiskLevel.SEGURO,
            riskNote = "Cubre la parte superior de la pantalla mientras esté activo.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            readCommand = listOf("settings", "get", "system", "pointer_location"),
            writeCommandPrefix = listOf("settings", "put", "system", "pointer_location")
        ),

        // 6. Audio
        DeveloperOptionSpec(
            id = "dev.audio_effects",
            category = DevOptionCategory.AUDIO,
            title = "Efectos y latencia de salida de audio",
            plainDescription = "Inspecciona hardware real de cancelación de ruido (NS/AEC/AGC) y salidas activas.",
            normalValue = "hardware",
            optimalValue = "hardware",
            normalLabel = "Inspección de hardware",
            optimalLabel = "Ajustes de desarrollador (Audio HD/BT)",
            risk = RiskLevel.SEGURO,
            riskNote = "El códec Bluetooth y audio absoluto requieren cambiarse en Ajustes del sistema por seguridad.",
            requirement = DevOptionRequirement.STANDARD
        ),

        // 7. Energía
        DeveloperOptionSpec(
            id = "dev.cached_freezer",
            category = DevOptionCategory.ENERGIA,
            title = "Suspensión de apps en caché",
            plainDescription = "Congela procesos en segundo plano para reducir consumo de CPU y batería.",
            normalValue = "device_default",
            optimalValue = "enabled",
            normalLabel = "Por defecto del equipo",
            optimalLabel = "Activo (enabled · recomendado)",
            risk = RiskLevel.NORMAL,
            riskNote = "Recomendado en Android 11+; puede volver a device_default al instante.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            minApi = 30,
            readCommand = listOf("settings", "get", "global", "cached_apps_freezer"),
            writeCommandPrefix = listOf("settings", "put", "global", "cached_apps_freezer")
        ),
        DeveloperOptionSpec(
            id = "dev.adaptive_battery",
            category = DevOptionCategory.ENERGIA,
            title = "Batería adaptativa del sistema",
            plainDescription = "Limita el consumo en segundo plano de aplicaciones poco usadas.",
            normalValue = "1",
            optimalValue = "1",
            normalLabel = "Activada (1)",
            optimalLabel = "Activada (1 · recomendado)",
            risk = RiskLevel.SEGURO,
            riskNote = "Ajuste nativo reversible.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            readCommand = listOf("settings", "get", "global", "adaptive_battery_management_enabled"),
            writeCommandPrefix = listOf("settings", "put", "global", "adaptive_battery_management_enabled")
        ),
        DeveloperOptionSpec(
            id = "dev.fixed_perf",
            category = DevOptionCategory.ENERGIA,
            title = "Modo rendimiento sostenido (power HAL)",
            plainDescription = "Solicita relojes de CPU/GPU estables cuando la temperatura es segura.",
            normalValue = "false",
            optimalValue = "true",
            normalLabel = "Automático (false)",
            optimalLabel = "Sostenido (true · juegos)",
            risk = RiskLevel.AVANZADO,
            riskNote = "Eleva consumo energético y temperatura; no usar con equipo caliente.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            minApi = 30,
            writeCommandPrefix = listOf("cmd", "power", "set-fixed-performance-mode-enabled"),
            doubleConfirmRecommended = true
        ),

        // 8. Pantalla
        DeveloperOptionSpec(
            id = "dev.peak_refresh_rate",
            category = DevOptionCategory.PANTALLA,
            title = "Frecuencia máxima de refresco",
            plainDescription = "Fija el techo de Hz del panel (60 / 90 / 120 Hz según pantalla compatible).",
            normalValue = "60",
            optimalValue = "120",
            normalLabel = "60 Hz (Ahorro)",
            optimalLabel = "120 Hz / Máximo soportado",
            risk = RiskLevel.NORMAL,
            riskNote = "Mayor refresco consume algo más de batería; en paneles LTPO el OEM controla mínimos.",
            requirement = DevOptionRequirement.WRITE_SECURE_OR_SHIZUKU,
            readCommand = listOf("settings", "get", "system", "peak_refresh_rate"),
            writeCommandPrefix = listOf("settings", "put", "system", "peak_refresh_rate")
        ),
        DeveloperOptionSpec(
            id = "dev.force_rtl",
            category = DevOptionCategory.PANTALLA,
            title = "Forzar diseño derecha a izquierda (RTL)",
            plainDescription = "Invierte la alineación de interfaces para pruebas de accesibilidad.",
            normalValue = "0",
            optimalValue = "0",
            normalLabel = "Normal (0)",
            optimalLabel = "Activar prueba RTL (1)",
            risk = RiskLevel.NORMAL,
            riskNote = "Invierte botones y menús de todas las apps hasta revertirlo a 0.",
            requirement = DevOptionRequirement.SHIZUKU_UID2000,
            readCommand = listOf("settings", "get", "global", "debug.force_rtl"),
            writeCommandPrefix = listOf("settings", "put", "global", "debug.force_rtl")
        ),

        // 9. Diagnóstico
        DeveloperOptionSpec(
            id = "dev.running_services",
            category = DevOptionCategory.DIAGNOSTICO,
            title = "Servicios en ejecución (Android)",
            plainDescription = "Abre el visor integrado de RAM (Sistema / Apps / Libre), procesos y servicios reales. En Honor/MagicOS el acceso del sistema abre «Todas las aplicaciones».",
            normalValue = "intent",
            optimalValue = "intent",
            normalLabel = "Solo inspección",
            optimalLabel = "Ver Servicios y RAM en Atlas",
            risk = RiskLevel.SEGURO,
            riskNote = "Acceso directo seguro; si el fabricante oculta la ruta abre Opciones de desarrollador.",
            requirement = DevOptionRequirement.SYSTEM_SETTINGS_ONLY
        )
    )
}
