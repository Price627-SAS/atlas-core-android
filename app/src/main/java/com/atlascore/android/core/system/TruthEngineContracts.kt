package com.atlascore.android.core.system

import com.atlascore.android.core.model.ThermalZone
import com.atlascore.android.core.security.ThermalGuard
import kotlin.math.round

/**
 * Fase 2 — "Verdad del motor" (Atlas Core v4.4.1)
 * Contratos puros verificables en JVM: fuente única de verdad para
 * semáforo honesto, Shizuku, batería, térmica, pantalla, redirecciones OEM
 * y matriz de compatibilidad (Honor / Samsung / Xiaomi / Pixel / Motorola).
 */
enum class TrafficLightStatus(
    val beginnerLabel: String,
    val advancedLabel: String,
    val countsAsVerified: Boolean
) {
    VERIFIED_GREEN("Comprobado", "VERIFIED_GREEN (read-back OK)", true),
    UNVERIFIED_YELLOW("Sin comprobar", "UNVERIFIED_YELLOW (sin sonda)", false),
    UNAVAILABLE_GRAY("No disponible", "UNAVAILABLE_GRAY (no expuesto)", false),
    FAILED_RED("Falló", "FAILED_RED (con causa)", false);

    companion object {
        /**
         * Guarantees an unverified action is NEVER promoted to green.
         */
        fun fromProbe(
            applied: Boolean,
            readBackConfirmed: Boolean,
            available: Boolean = true,
            failed: Boolean = false
        ): TrafficLightStatus = when {
            !available -> UNAVAILABLE_GRAY
            failed -> FAILED_RED
            applied && readBackConfirmed -> VERIFIED_GREEN
            applied -> UNVERIFIED_YELLOW
            else -> UNAVAILABLE_GRAY
        }
    }
}

data class FunctionContract(
    val id: String,
    val title: String,
    val whatChanges: String,
    val previousValue: String,
    val nextValue: String,
    val howToRevert: String,
    val requiredPermission: String,
    val readBackVerified: Boolean,
    val status: TrafficLightStatus,
    val causeDetail: String = ""
)

enum class BatteryFlowState(val label: String) {
    CHARGING("Cargando"),
    DISCHARGING("En descarga"),
    FULL("Carga completa"),
    NOT_CHARGING("Conectado sin cargar"),
    UNKNOWN("No disponible")
}

data class UnifiedBatteryTruth(
    val percent: Int?,
    val state: BatteryFlowState,
    val statusLabel: String,
    val detailLabel: String
)

enum class ShizukuHealthState {
    ACTIVE_UID2000,
    PERMISSION_DENIED,
    NOT_RUNNING,
    NOT_INSTALLED,
    UNKNOWN
}

data class UnifiedShizukuTruth(
    val state: ShizukuHealthState,
    val ready: Boolean,
    val shortBadge: String,
    val plainLabel: String,
    val techDetail: String,
    val trafficLight: TrafficLightStatus
)

data class UnifiedThermalTruth(
    val tempCelsius: Float?,
    val zone: ThermalZone,
    val label: String,
    val shouldPauseHeavyTasks: Boolean,
    val plainAdvice: String,
    val trafficLight: TrafficLightStatus
)

data class UnifiedDisplayTruth(
    val widthPx: Int,
    val heightPx: Int,
    val resolutionLabel: String,
    val dpi: Int,
    val smallestWidthDp: Int,
    val isResolutionOverridden: Boolean,
    val isDpiOverridden: Boolean,
    val coherenceExplanation: String
)

enum class RedirectDestination(val label: String, val plainPurpose: String) {
    RUNNING_SERVICES("Servicios en ejecución", "Ver procesos activos reales en Ajustes del sistema."),
    BATTERY_OPTIMIZATION("Batería sin restricciones", "Evitar que el sistema cierre la app en segundo plano."),
    APP_PERMISSIONS("Permisos de Atlas Core", "Revisar o revocar permisos otorgados a la app."),
    ACCESSIBILITY("Accesibilidad", "Opcional para detectar cuándo abres un juego."),
    PRIVATE_DNS("Filtro seguro de internet", "Abrir la opción de DNS privado del sistema."),
    DISPLAY("Pantalla", "Ajustar brillo, fluidez o tamaño de elementos."),
    APPS_LIST("Aplicaciones", "Ver y gestionar aplicaciones instaladas."),
    DATA_USAGE("Uso de datos", "Consultar consumo de datos móviles o Wi-Fi."),
    NOTIFICATIONS("Notificaciones", "Configurar avisos discretos de control."),
    DEVELOPER_OPTIONS("Opciones de desarrollador", "Abrir los ajustes avanzados del sistema.")
}

data class RedirectIntentSpec(
    val packageName: String?,
    val className: String?,
    val action: String?,
    val dataUri: String? = null,
    val extras: Map<String, String> = emptyMap(),
    val routeLabel: String,
    val isExactDestination: Boolean,
    val honestExplanation: String
)

data class OemFeatureCompat(
    val feature: String,
    val status: TrafficLightStatus,
    val note: String,
    val honestAlternative: String
)

data class OemCompatMatrixEntry(
    val id: String,
    val vendor: String,
    val skin: String,
    val features: List<OemFeatureCompat>
)

object TruthEngine {

    /**
     * Single canonical battery state derivation.
     * NEVER outputs both "En uso" and "En descarga" for the same snapshot.
     */
    fun deriveBatteryTruth(
        percent: Int?,
        isCharging: Boolean,
        isFull: Boolean = false,
        pluggedButNotCharging: Boolean = false
    ): UnifiedBatteryTruth {
        if (percent == null || percent !in 0..100) {
            return UnifiedBatteryTruth(
                percent = null,
                state = BatteryFlowState.UNKNOWN,
                statusLabel = BatteryFlowState.UNKNOWN.label,
                detailLabel = "El sistema no expone el estado de la batería."
            )
        }
        val state = when {
            isFull || (isCharging && percent >= 100) -> BatteryFlowState.FULL
            isCharging -> BatteryFlowState.CHARGING
            pluggedButNotCharging -> BatteryFlowState.NOT_CHARGING
            else -> BatteryFlowState.DISCHARGING
        }
        val detail = when (state) {
            BatteryFlowState.FULL -> "Batería llena ($percent%)."
            BatteryFlowState.CHARGING -> "Recibiendo carga ($percent%)."
            BatteryFlowState.NOT_CHARGING -> "Conectado sin carga activa ($percent%)."
            BatteryFlowState.DISCHARGING -> "Alimentando el teléfono ($percent%)."
            BatteryFlowState.UNKNOWN -> "No disponible."
        }
        return UnifiedBatteryTruth(percent, state, state.label, detail)
    }

    /**
     * Single source of truth for Shizuku status across Home, Top Bar, System, and Diagnostics.
     * If binder is alive and permission is granted, NO card may ever show "Shizuku: No".
     */
    fun deriveShizukuTruth(
        installed: Boolean,
        binderAlive: Boolean,
        permissionGranted: Boolean,
        permissionDeniedByUser: Boolean = false,
        uid: Int? = null
    ): UnifiedShizukuTruth {
        return when {
            binderAlive && permissionGranted -> UnifiedShizukuTruth(
                state = ShizukuHealthState.ACTIVE_UID2000,
                ready = true,
                shortBadge = "Asistente activo",
                plainLabel = "Listo para aplicar ajustes verificados.",
                techDetail = "Shizuku Binder activo · UID ${uid ?: 2000} · permiso concedido",
                trafficLight = TrafficLightStatus.VERIFIED_GREEN
            )
            binderAlive && permissionDeniedByUser -> UnifiedShizukuTruth(
                state = ShizukuHealthState.PERMISSION_DENIED,
                ready = false,
                shortBadge = "Permiso denegado",
                plainLabel = "Rechazaste el permiso; toca para volver a pedirlo manualmente.",
                techDetail = "Shizuku Binder activo · DENIED (sin fallback silencioso)",
                trafficLight = TrafficLightStatus.FAILED_RED
            )
            binderAlive -> UnifiedShizukuTruth(
                state = ShizukuHealthState.NOT_RUNNING,
                ready = false,
                shortBadge = "Falta autorizar",
                plainLabel = "El asistente está encendido, solo falta conceder permiso.",
                techDetail = "Shizuku Binder activo · permiso pendiente",
                trafficLight = TrafficLightStatus.UNVERIFIED_YELLOW
            )
            installed -> UnifiedShizukuTruth(
                state = ShizukuHealthState.NOT_RUNNING,
                ready = false,
                shortBadge = "Asistente pausado",
                plainLabel = "Está instalado pero aún no iniciado. Abre el asistente para activarlo.",
                techDetail = "Shizuku instalado · Binder inactivo",
                trafficLight = TrafficLightStatus.UNAVAILABLE_GRAY
            )
            else -> UnifiedShizukuTruth(
                state = ShizukuHealthState.NOT_INSTALLED,
                ready = false,
                shortBadge = "Solo lectura",
                plainLabel = "No instalado. Puedes usar funciones seguras sin él o instalarlo si deseas más control.",
                techDetail = "Shizuku no instalado · modo solo lectura",
                trafficLight = TrafficLightStatus.UNAVAILABLE_GRAY
            )
        }
    }

    /**
     * Single canonical thermal evaluation tied exclusively to ThermalGuard thresholds.
     * Guarantees 29 °C is NEVER paused as hot when Normal is <= 38 °C.
     */
    fun deriveThermalTruth(tempCelsius: Float?): UnifiedThermalTruth {
        if (tempCelsius == null || tempCelsius.isNaN() || tempCelsius <= 0f) {
            return UnifiedThermalTruth(
                tempCelsius = null,
                zone = ThermalZone.NORMAL,
                label = "No disponible",
                shouldPauseHeavyTasks = false,
                plainAdvice = "No se pudo leer la temperatura real del sensor en este momento.",
                trafficLight = TrafficLightStatus.UNAVAILABLE_GRAY
            )
        }
        val zone = ThermalGuard.classify(tempCelsius)
        return when (zone) {
            ThermalZone.CRITICAL -> UnifiedThermalTruth(
                tempCelsius = tempCelsius,
                zone = zone,
                label = "Crítico (≥42 °C)",
                shouldPauseHeavyTasks = true,
                plainAdvice = "El equipo está muy caliente. Pausamos tareas pesadas para proteger batería y pantalla.",
                trafficLight = TrafficLightStatus.FAILED_RED
            )
            ThermalZone.CAUTION -> UnifiedThermalTruth(
                tempCelsius = tempCelsius,
                zone = zone,
                label = "Precaución (38.1–41.9 °C)",
                shouldPauseHeavyTasks = true,
                plainAdvice = "La temperatura está subiendo. Conviene pausar pruebas y tareas exigentes unos minutos.",
                trafficLight = TrafficLightStatus.UNVERIFIED_YELLOW
            )
            ThermalZone.NORMAL -> UnifiedThermalTruth(
                tempCelsius = tempCelsius,
                zone = zone,
                label = "Normal (≤38 °C)",
                shouldPauseHeavyTasks = false,
                plainAdvice = "Temperatura fresca y segura para usar tu equipo con normalidad.",
                trafficLight = TrafficLightStatus.VERIFIED_GREEN
            )
        }
    }

    /**
     * Stale thermal pause guard: if temperature is safely back in NORMAL (<= 38 C),
     * a persisted pause flag from an earlier warm reading must NOT contradict the live reading.
     */
    fun resolveEffectiveThermalPause(
        tempCelsius: Float?,
        persistedPausedByThermal: Boolean,
        manualUserPause: Boolean = false
    ): Boolean {
        if (manualUserPause) return true
        val truth = deriveThermalTruth(tempCelsius)
        if (truth.shouldPauseHeavyTasks) return true
        if (tempCelsius != null && !tempCelsius.isNaN() && tempCelsius > 0f && truth.zone == ThermalZone.NORMAL) {
            return false
        }
        return persistedPausedByThermal
    }

    /**
     * Coherent display geometry summary linking resolution, DPI, and smallest width (sw dp).
     */
    fun deriveDisplayTruth(
        widthPx: Int,
        heightPx: Int,
        dpi: Int,
        resolutionOverride: String? = null,
        dpiOverride: Int? = null
    ): UnifiedDisplayTruth {
        val safeW = widthPx.coerceAtLeast(480)
        val safeH = heightPx.coerceAtLeast(800)
        val safeDpi = dpi.coerceIn(120, 960)
        val swDp = round(minOf(safeW, safeH) * 160.0 / safeDpi).toInt()
        val resLabel = "${safeW}×${safeH}"
        val isResOverridden = !resolutionOverride.isNullOrBlank() && resolutionOverride != "reset"
        val isDpiOverridden = dpiOverride != null
        val explanation = buildString {
            append("Con ancho de ${minOf(safeW, safeH)} px y densidad $safeDpi dpi, el ancho útil resulta $swDp dp.")
            if (isResOverridden || isDpiOverridden) {
                append(" Hay un ajuste activo aplicado por ti; puedes volver al valor de fábrica cuando quieras.")
            } else {
                append(" Valores nativos del panel actual.")
            }
        }
        return UnifiedDisplayTruth(
            widthPx = safeW,
            heightPx = safeH,
            resolutionLabel = resLabel,
            dpi = safeDpi,
            smallestWidthDp = swDp,
            isResolutionOverridden = isResOverridden,
            isDpiOverridden = isDpiOverridden,
            coherenceExplanation = explanation
        )
    }

    /**
     * Pure-JVM verified intent redirect contract table for Honor/MagicOS and AOSP.
     * NEVER lies that a fallback opened the exact screen when it fell back to a broader tab.
     */
    fun buildRedirectIntentSpecs(
        destination: RedirectDestination,
        vendor: String,
        appPackageName: String
    ): List<RedirectIntentSpec> {
        val isHonor = vendor.contains("honor", ignoreCase = true) || vendor.contains("huawei", ignoreCase = true)
        val pkgUri = "package:$appPackageName"

        return when (destination) {
            RedirectDestination.RUNNING_SERVICES -> buildList {
                // On Honor/MagicOS, public RunningServices intents (SubSettings AND Settings$RunningServicesActivity)
                // succeed in startActivity() but silently land on the alphabetical "All apps" list!
                // Therefore NEVER mark them exact on Honor/MagicOS. Recommend the in-app Atlas inspector first.
                if (!isHonor) {
                    add(
                        RedirectIntentSpec(
                            packageName = "com.android.settings",
                            className = "com.android.settings.SubSettings",
                            action = null,
                            extras = mapOf(":settings:show_fragment" to "com.android.settings.applications.RunningServices"),
                            routeLabel = "Servicios en ejecución",
                            isExactDestination = true,
                            honestExplanation = "Se abrió la lista real de Servicios en ejecución del sistema."
                        )
                    )
                    add(
                        RedirectIntentSpec(
                            packageName = "com.android.settings",
                            className = "com.android.settings.Settings\$DevRunningServicesActivity",
                            action = null,
                            routeLabel = "Servicios en ejecución",
                            isExactDestination = true,
                            honestExplanation = "Se abrió Servicios en ejecución (actividad de desarrollador)."
                        )
                    )
                    add(
                        RedirectIntentSpec(
                            packageName = "com.android.settings",
                            className = "com.android.settings.Settings\$RunningServicesActivity",
                            action = null,
                            routeLabel = "Servicios en ejecución",
                            isExactDestination = true,
                            honestExplanation = "Se abrió la pantalla directa de Servicios en ejecución."
                        )
                    )
                    add(
                        RedirectIntentSpec(
                            packageName = "com.android.settings",
                            className = "com.android.settings.applications.RunningServicesActivity",
                            action = null,
                            routeLabel = "Servicios en ejecución",
                            isExactDestination = true,
                            honestExplanation = "Se abrió Servicios en ejecución."
                        )
                    )
                }
                // Honest non-exact fallback for Honor/MagicOS and OEMs that block direct RunningServices entry.
                add(
                    RedirectIntentSpec(
                        packageName = null,
                        className = null,
                        action = "android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
                        routeLabel = "Opciones de desarrollador (alternativa)",
                        isExactDestination = false,
                        honestExplanation = if (isHonor) {
                            "MagicOS redirige el salto directo a «Todas las aplicaciones». Dentro de Opciones de desarrollador toca «Servicios en ejecución», o usa el visor integrado de Atlas."
                        } else {
                            "Tu fabricante ocultó el acceso directo. Entra en «Servicios en ejecución» dentro de Opciones de desarrollador."
                        }
                    )
                )
            }
            RedirectDestination.BATTERY_OPTIMIZATION -> listOf(
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
                    dataUri = pkgUri,
                    routeLabel = "Batería sin restricciones",
                    isExactDestination = true,
                    honestExplanation = "Se abrió la confirmación directa de batería sin restricciones."
                ),
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS",
                    routeLabel = "Lista de batería",
                    isExactDestination = true,
                    honestExplanation = "Busca Atlas Core y selecciona «Sin restricciones»."
                ),
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.APPLICATION_DETAILS_SETTINGS",
                    dataUri = pkgUri,
                    routeLabel = "Información de Atlas Core (alternativa)",
                    isExactDestination = false,
                    honestExplanation = "El acceso directo está bloqueado. Entra en Batería → Sin restricciones."
                )
            )
            RedirectDestination.APP_PERMISSIONS -> listOf(
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.APPLICATION_DETAILS_SETTINGS",
                    dataUri = pkgUri,
                    routeLabel = "Permisos de Atlas Core",
                    isExactDestination = true,
                    honestExplanation = "Se abrió la ficha de Atlas Core. Entra en Permisos para revisar o revocar."
                )
            )
            RedirectDestination.ACCESSIBILITY -> listOf(
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.ACCESSIBILITY_SETTINGS",
                    routeLabel = "Accesibilidad",
                    isExactDestination = true,
                    honestExplanation = "Se abrió Accesibilidad. Es opcional para detectar cuándo abres un juego."
                )
            )
            RedirectDestination.PRIVATE_DNS -> listOf(
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.NETWORK_OPERATOR_SETTINGS",
                    routeLabel = "Red e internet (alternativa)",
                    isExactDestination = false,
                    honestExplanation = "Android no ofrece un salto universal a DNS privado; ve a Red e internet → DNS privado."
                ),
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.WIRELESS_SETTINGS",
                    routeLabel = "Conexiones inalámbricas (alternativa)",
                    isExactDestination = false,
                    honestExplanation = "En Conexiones busca «Más ajustes de red» → «DNS privado»."
                )
            ).let { fallbacks ->
                listOf(
                    RedirectIntentSpec(
                        packageName = "com.android.settings",
                        className = "com.android.settings.Settings\$NetworkDashboardActivity",
                        action = null,
                        routeLabel = "Red e internet",
                        isExactDestination = !isHonor,
                        honestExplanation = if (isHonor) {
                            "En MagicOS entra en Más conexiones → DNS privado."
                        } else {
                            "Se abrió Red e internet para ajustar el DNS privado."
                        }
                    )
                ) + fallbacks
            }
            RedirectDestination.DISPLAY -> listOf(
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.DISPLAY_SETTINGS",
                    routeLabel = "Pantalla",
                    isExactDestination = true,
                    honestExplanation = "Se abrió Pantalla del sistema."
                )
            )
            RedirectDestination.APPS_LIST -> listOf(
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.APPLICATION_SETTINGS",
                    routeLabel = "Aplicaciones",
                    isExactDestination = true,
                    honestExplanation = "Se abrió la lista de aplicaciones instaladas."
                )
            )
            RedirectDestination.DATA_USAGE -> listOf(
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.DATA_USAGE_SETTINGS",
                    routeLabel = "Uso de datos",
                    isExactDestination = true,
                    honestExplanation = "Se abrió Uso de datos del sistema."
                ),
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.WIRELESS_SETTINGS",
                    routeLabel = "Redes inalámbricas (alternativa)",
                    isExactDestination = false,
                    honestExplanation = "Tu fabricante ocultó Uso de datos directo; ábrelo desde Red móvil."
                )
            )
            RedirectDestination.NOTIFICATIONS -> listOf(
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.APP_NOTIFICATION_SETTINGS",
                    extras = mapOf("android.provider.extra.APP_PACKAGE" to appPackageName),
                    routeLabel = "Notificaciones de Atlas Core",
                    isExactDestination = true,
                    honestExplanation = "Se abrió la configuración de notificaciones de Atlas Core."
                ),
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.APPLICATION_DETAILS_SETTINGS",
                    dataUri = pkgUri,
                    routeLabel = "Información de Atlas Core (alternativa)",
                    isExactDestination = false,
                    honestExplanation = "Entra en Notificaciones desde la ficha de Atlas Core."
                )
            )
            RedirectDestination.DEVELOPER_OPTIONS -> listOf(
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
                    routeLabel = "Opciones de desarrollador",
                    isExactDestination = true,
                    honestExplanation = "Se abrió Opciones de desarrollador."
                ),
                RedirectIntentSpec(
                    packageName = null,
                    className = null,
                    action = "android.settings.DEVICE_INFO_SETTINGS",
                    routeLabel = "Acerca del teléfono (alternativa)",
                    isExactDestination = false,
                    honestExplanation = "Opciones de desarrollador está oculto. Toca «Número de compilación» 7 veces."
                )
            )
        }
    }

    val OEM_COMPAT_MATRIX_V44: List<OemCompatMatrixEntry> = listOf(
        OemCompatMatrixEntry(
            id = "honor",
            vendor = "Honor",
            skin = "MagicOS",
            features = listOf(
                OemFeatureCompat("Animaciones y escala", TrafficLightStatus.VERIFIED_GREEN, "Compatible con asistente de permisos.", "Ajuste manual en Opciones de desarrollador."),
                OemFeatureCompat("Servicios en ejecución", TrafficLightStatus.UNVERIFIED_YELLOW, "MagicOS redirige el salto directo a «Todas las aplicaciones». Atlas incluye visor propio en vivo.", "Usa el visor de Servicios en Atlas o entra manualmente desde Opciones de desarrollador."),
                OemFeatureCompat("Escaneo de Android/data", TrafficLightStatus.UNVERIFIED_YELLOW, "Requiere carpeta autorizada o permisos de archivos.", "Usar selector de carpeta o limpieza del sistema."),
                OemFeatureCompat("Reinicio de barra superior", TrafficLightStatus.FAILED_RED, "Bloqueado sin root en MagicOS.", "Contraer cortina o bloquear/desbloquear pantalla.")
            )
        ),
        OemCompatMatrixEntry(
            id = "samsung",
            vendor = "Samsung",
            skin = "One UI",
            features = listOf(
                OemFeatureCompat("Animaciones y filtro de red", TrafficLightStatus.VERIFIED_GREEN, "Soportado con asistente de permisos.", "Ajustes de pantalla y conexiones."),
                OemFeatureCompat("Fluidez de pantalla", TrafficLightStatus.UNVERIFIED_YELLOW, "Motion Smoothness puede volver a adaptativo.", "Elegir Estándar/Adaptable en Pantalla."),
                OemFeatureCompat("Apps que nunca duermen", TrafficLightStatus.UNAVAILABLE_GRAY, "No verificable por API pública.", "Añadir manualmente en Cuidado del dispositivo.")
            )
        ),
        OemCompatMatrixEntry(
            id = "xiaomi",
            vendor = "Xiaomi / Redmi / POCO",
            skin = "HyperOS / MIUI",
            features = listOf(
                OemFeatureCompat("Escritura de ajustes", TrafficLightStatus.UNVERIFIED_YELLOW, "Requiere Ajustes de seguridad USB activos.", "Activar la casilla en Opciones de desarrollador."),
                OemFeatureCompat("Inicio automático", TrafficLightStatus.UNAVAILABLE_GRAY, "No verificable automáticamente.", "Activar en Seguridad → Permisos → Inicio automático."),
                OemFeatureCompat("Reinicio de barra superior", TrafficLightStatus.FAILED_RED, "Restringido sin root.", "Usar atajo de pantalla segura.")
            )
        ),
        OemCompatMatrixEntry(
            id = "pixel",
            vendor = "Google Pixel",
            skin = "Pixel UI (AOSP)",
            features = listOf(
                OemFeatureCompat("Ajustes y filtro de red", TrafficLightStatus.VERIFIED_GREEN, "Referencia principal compatible.", "Reversión inmediata desde el Diario."),
                OemFeatureCompat("Servicios en ejecución", TrafficLightStatus.VERIFIED_GREEN, "Acceso directo estándar AOSP.", "Opciones de desarrollador → Servicios en ejecución."),
                OemFeatureCompat("Kernel / gobernadores", TrafficLightStatus.UNAVAILABLE_GRAY, "Solo lectura sin root.", "Usar perfiles de energía estándar.")
            )
        ),
        OemCompatMatrixEntry(
            id = "motorola",
            vendor = "Motorola",
            skin = "MyUX / Hello UI",
            features = listOf(
                OemFeatureCompat("Ajustes y pantalla", TrafficLightStatus.VERIFIED_GREEN, "Muy cercano a AOSP.", "Ajustes → Pantalla."),
                OemFeatureCompat("Modo 144 Hz", TrafficLightStatus.UNVERIFIED_YELLOW, "Depende de la configuración de pantalla OEM.", "Elegir frecuencia en Pantalla → Frecuencia de actualización.")
            )
        )
    )
}
