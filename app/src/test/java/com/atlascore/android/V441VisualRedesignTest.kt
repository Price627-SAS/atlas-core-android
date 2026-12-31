package com.atlascore.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V441VisualRedesignTest {

    private fun resolveRepoFile(relativeFromModule: String, relativeFromRoot: String): File {
        val candidates = listOf(File(relativeFromModule), File(relativeFromRoot))
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not find $relativeFromModule or $relativeFromRoot from ${File(".").absolutePath}")
    }

    @Test
    fun allTwelveAdaptiveOrbitalLogoAndBackdropDrawablesExistWithoutLegacyTriangle() {
        val drawableNames = listOf(
            "ic_atlas_bg.xml",
            "ic_atlas_logo.xml",
            "ic_atlas_bg_obsidian.xml",
            "ic_atlas_logo_obsidian.xml",
            "ic_atlas_bg_cyber.xml",
            "ic_atlas_logo_cyber.xml",
            "ic_atlas_bg_mono.xml",
            "ic_atlas_logo_mono.xml",
            "ic_atlas_bg_solar.xml",
            "ic_atlas_logo_solar.xml",
            "ic_atlas_bg_classic.xml",
            "ic_atlas_logo_classic.xml"
        )
        for (name in drawableNames) {
            val file = resolveRepoFile("src/main/res/drawable/$name", "app/src/main/res/drawable/$name")
            assertTrue("$name must exist", file.exists())
            val content = file.readText()
            assertTrue("$name must be valid XML vector", content.contains("<vector"))
            assertFalse("$name must not contain legacy triangle path", content.contains("M54,29 L76,74"))
        }

        val defaultLogo = resolveRepoFile(
            "src/main/res/drawable/ic_atlas_logo.xml",
            "app/src/main/res/drawable/ic_atlas_logo.xml"
        ).readText()
        assertTrue("ic_atlas_logo.xml must render Orbital Core tilted ring", defaultLogo.contains("-28"))

        val monoLogo = resolveRepoFile(
            "src/main/res/drawable/ic_atlas_logo_mono.xml",
            "app/src/main/res/drawable/ic_atlas_logo_mono.xml"
        ).readText()
        assertFalse("Monochrome icon foreground must stay transparent (no full-bleed square)", monoLogo.contains("M0,0 h108 v108"))
    }

    @Test
    fun customExpressiveIconsLivingBackdropAndNavigationAreWiredAcrossComposeUi() {
        val iconsFile = resolveRepoFile(
            "src/main/java/com/atlascore/android/ui/components/AtlasExpressiveIcons.kt",
            "app/src/main/java/com/atlascore/android/ui/components/AtlasExpressiveIcons.kt"
        ).readText()
        assertTrue(iconsFile.contains("enum class AtlasIconKind"))
        assertTrue(iconsFile.contains("fun AtlasExpressiveIcon("))

        val backdropFile = resolveRepoFile(
            "src/main/java/com/atlascore/android/ui/components/AtlasLivingBackdrop.kt",
            "app/src/main/java/com/atlascore/android/ui/components/AtlasLivingBackdrop.kt"
        ).readText()
        assertTrue(backdropFile.contains("ANIMATOR_DURATION_SCALE"))
        assertTrue(backdropFile.contains("Lifecycle.Event.ON_RESUME"))
        assertTrue(backdropFile.contains("fun AtlasLivingBackdrop("))
        assertTrue(backdropFile.contains("fun AtlasSkeletonBlock("))

        val visualsFile = resolveRepoFile(
            "src/main/java/com/atlascore/android/ui/components/AtlasVisuals.kt",
            "app/src/main/java/com/atlascore/android/ui/components/AtlasVisuals.kt"
        ).readText()
        assertTrue(visualsFile.contains("AtlasSculptedHeroShape"))
        assertTrue(visualsFile.contains("AtlasSculptedCardShape"))
        assertTrue(visualsFile.contains("AtlasSculptedButtonShape"))
        assertTrue(visualsFile.contains("fun AtlasOrbitalHeroGauge("))
        assertTrue(visualsFile.contains("degrees = -28f"))

        val navFile = resolveRepoFile(
            "src/main/java/com/atlascore/android/ui/components/FloatingNavBar.kt",
            "app/src/main/java/com/atlascore/android/ui/components/FloatingNavBar.kt"
        ).readText()
        assertTrue(navFile.contains("iconKind: AtlasIconKind"))
        assertTrue(navFile.contains("AtlasExpressiveIcon("))
        assertTrue(navFile.contains("animateDpAsState"))

        val scaffoldFile = resolveRepoFile(
            "src/main/java/com/atlascore/android/ui/AtlasCoreScaffold.kt",
            "app/src/main/java/com/atlascore/android/ui/AtlasCoreScaffold.kt"
        ).readText()
        assertTrue(scaffoldFile.contains("import com.atlascore.android.ui.components.AtlasSculptedCardShape"))
        assertTrue(scaffoldFile.contains("import com.atlascore.android.ui.components.AtlasSculptedButtonShape"))
        assertTrue(scaffoldFile.contains("import com.atlascore.android.ui.components.AtlasSculptedHeroShape"))
        assertTrue(scaffoldFile.contains("AtlasLivingBackdrop("))
        assertTrue(scaffoldFile.contains("AtlasOrbitalHeroGauge("))
        assertTrue(scaffoldFile.contains("AtlasSkeletonBlock("))
        assertTrue(scaffoldFile.contains("AtlasIconKind.CLEAN"))
        assertTrue(scaffoldFile.contains("AtlasIconKind.GAMES"))
        assertTrue(scaffoldFile.contains("AtlasIconKind.SYSTEM"))
    }

    @Test
    fun themeSelectorCardProvidesInteractivePreviewStageAndUncroppedIconGallery() {
        val v4Components = resolveRepoFile(
            "src/main/java/com/atlascore/android/ui/components/V4SingularityComponents.kt",
            "app/src/main/java/com/atlascore/android/ui/components/V4SingularityComponents.kt"
        ).readText()
        assertTrue(v4Components.contains("Escenario en vivo"))
        assertTrue(v4Components.contains("AtlasSculptedHeroShape"))
        assertTrue(v4Components.contains("AtlasSculptedButtonShape"))
        assertTrue(v4Components.contains("AtlasSculptedCardShape"))
        assertTrue(v4Components.contains("AtlasExpressiveIcon("))
        assertTrue(v4Components.contains("LauncherIconManager.variants.chunked(2)"))
        assertTrue(v4Components.contains("AtlasMark("))

        val galleryStart = v4Components.indexOf("LauncherIconManager.variants.chunked(2)")
        assertTrue("Launcher icon gallery block must exist", galleryStart >= 0)
        val galleryEnd = v4Components.indexOf("SessionBenchmarkCard", galleryStart)
            .let { if (it > galleryStart) it else v4Components.length }
        val galleryBlock = v4Components.substring(galleryStart, galleryEnd)
        assertFalse("Launcher icon gallery must not truncate names with ellipsis", galleryBlock.contains("TextOverflow.Ellipsis"))
        assertFalse("Launcher icon gallery must not clip names or subtitles with maxLines", galleryBlock.contains("maxLines"))
    }
}
