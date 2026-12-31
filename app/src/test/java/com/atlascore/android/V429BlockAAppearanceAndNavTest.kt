package com.atlascore.android

import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.V4ThemePalette
import com.atlascore.android.core.system.LauncherIconManager
import com.atlascore.android.ui.theme.ThemeCategory
import com.atlascore.android.ui.theme.ThemeEngine
import com.atlascore.android.ui.theme.UnifiedThemeCatalog
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V429BlockAAppearanceAndNavTest {

    @Test
    fun versionMatchesV429AndSchema29() {
        val base = BuildConfig.VERSION_NAME.removeSuffix("-debug")
        assertEquals("4.4.0", base)
        assertEquals(4400, BuildConfig.VERSION_CODE)

        val state = AtlasPersistedState()
        assertEquals(29, state.schemaVersion)
        assertEquals("4.4.0", state.lastCatalogVersion)
        assertEquals(1.0f, state.uiScale, 0.001f)
        assertEquals(LauncherIconManager.DEFAULT_ICON_ID, state.launcherIconId)
    }

    @Test
    fun unifiedThemeCatalogContains13ThemesAndEveryCategory() {
        val all = UnifiedThemeCatalog.allThemes
        assertEquals(13, all.size)
        assertEquals(13, all.map { it.id }.distinct().size)

        listOf(
            ThemeCategory.MATERIAL_YOU,
            ThemeCategory.CLASSIC,
            ThemeCategory.MONOCHROME,
            ThemeCategory.ADAPTIVE,
            ThemeCategory.AMOLED
        ).forEach { cat ->
            assertTrue(
                "Categoría ${cat.name} debe tener al menos 1 tema",
                UnifiedThemeCatalog.filterByCategory(cat).isNotEmpty()
            )
        }
    }

    @Test
    fun unifiedThemeCatalogEnforcesSingleActiveThemeInvariant() {
        // V4 palette active
        V4ThemePalette.entries.forEach { pal ->
            val activeCount = UnifiedThemeCatalog.allThemes.count { entry ->
                UnifiedThemeCatalog.isEntryActive(
                    entry = entry,
                    useV4ExpressiveTheme = true,
                    v4Palette = pal,
                    themePreset = ThemePreset.CARBON,
                    activeCustomThemeId = null
                )
            }
            assertEquals("Debe haber exactamente 1 tema Activo para $pal", 1, activeCount)
        }

        // Classic / Material You preset active
        ThemePreset.entries.forEach { preset ->
            val activeCount = UnifiedThemeCatalog.allThemes.count { entry ->
                UnifiedThemeCatalog.isEntryActive(
                    entry = entry,
                    useV4ExpressiveTheme = false,
                    v4Palette = V4ThemePalette.APEX_CYBER,
                    themePreset = preset,
                    activeCustomThemeId = null
                )
            }
            assertEquals("Debe haber exactamente 1 tema Activo para $preset", 1, activeCount)
        }

        // Custom theme active => 0 built-in entries active
        val activeWithCustom = UnifiedThemeCatalog.allThemes.count { entry ->
            UnifiedThemeCatalog.isEntryActive(
                entry = entry,
                useV4ExpressiveTheme = false,
                v4Palette = V4ThemePalette.APEX_CYBER,
                themePreset = ThemePreset.CARBON,
                activeCustomThemeId = "custom_1"
            )
        }
        assertEquals(0, activeWithCustom)
    }

    @Test
    fun uiScaleResolvesCoherentCornerRadius() {
        assertTrue(ThemeEngine.resolveRadiusForUiScale(0.85f, false) < ThemeEngine.resolveRadiusForUiScale(1.0f, false))
        assertTrue(ThemeEngine.resolveRadiusForUiScale(1.25f, false) > ThemeEngine.resolveRadiusForUiScale(1.0f, false))
        assertTrue(ThemeEngine.resolveRadiusForUiScale(1.0f, true) < ThemeEngine.resolveRadiusForUiScale(1.0f, false))
        assertEquals(18, ThemeEngine.resolveRadiusForUiScale(1.0f, false))
        assertEquals(12, ThemeEngine.resolveRadiusForUiScale(1.0f, true))
    }

    @Test
    fun launcherIconVariantsAreUniqueAndManifestDeclaresAllAliases() {
        val variants = LauncherIconManager.variants
        assertEquals(6, variants.size)
        assertEquals(6, variants.map { it.id }.distinct().size)
        assertEquals(6, variants.map { it.aliasClassName }.distinct().size)
        assertEquals(1, variants.count { it.isDefault })
        assertEquals("default", LauncherIconManager.resolveVariant("inexistente").id)

        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() } ?: error("No se encontró AndroidManifest.xml")
        val manifest = manifestFile.readText()

        variants.forEach { variant ->
            val shortName = "." + variant.aliasClassName.substringAfterLast('.')
            assertTrue("Falta activity-alias $shortName en AndroidManifest.xml", manifest.contains("android:name=\"$shortName\""))
        }
        assertTrue(manifest.contains("android:name=\".MainActivityDefault\""))
        assertTrue(manifest.contains("android:enabled=\"true\""))
        assertEquals(
            1,
            Regex("android:name=\"\\.MainActivity[A-Za-z]+\"[\\s\\S]{0,200}?android:enabled=\"true\"").findAll(manifest).count()
        )
    }

    @Test
    fun uiScaleAndLauncherIconPersistAcrossSerialization() {
        val original = AtlasPersistedState(
            uiScale = 1.15f,
            launcherIconId = "obsidian"
        )
        val restored = Json.decodeFromString<AtlasPersistedState>(Json.encodeToString(original))
        assertEquals(1.15f, restored.uiScale, 0.001f)
        assertEquals("obsidian", restored.launcherIconId)
    }
}
