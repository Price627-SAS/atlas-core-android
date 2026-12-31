package com.atlascore.android

import com.atlascore.android.core.system.AtlasRamBooster
import com.atlascore.android.core.system.BoostProtectionCategory
import com.atlascore.android.core.system.BoostProtectionSnapshot
import com.atlascore.android.core.system.RamCleanLevel
import com.atlascore.android.core.system.RedirectDestination
import com.atlascore.android.core.system.RunningServicesInspector
import com.atlascore.android.core.system.TruthEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V441BoostProtectionAndServicesTest {

    private val fullProtectionSnapshot = BoostProtectionSnapshot(
        defaultLauncherPackage = "com.teslacoilsw.launcher",
        installedLauncherPackages = setOf("com.teslacoilsw.launcher", "com.hihonor.android.launcher"),
        enabledAccessibilityPackages = setOf("com.teslacoilsw.launcher", "com.example.reader.a11y"),
        activeDeviceAdminPackages = setOf("com.teslacoilsw.launcher"),
        activeImePackages = setOf("com.google.android.inputmethod.latin"),
        activeVpnPackages = setOf("com.atlascore.android", "com.example.wireguard"),
        activeCallOrAlarmPackages = setOf("com.hihonor.deskclock", "com.android.dialer"),
        bankingPackages = setOf("com.bbva.bbvacontigo"),
        messagingPackages = setOf("com.whatsapp")
    )

    @Test
    fun maximaProtectsLauncherNovaAccessibilityImeAdminVpnShizukuBanksCallsAndAtlasByDefault() {
        val protectedCases = listOf(
            "com.teslacoilsw.launcher" to BoostProtectionCategory.LAUNCHER,
            "com.hihonor.android.launcher" to BoostProtectionCategory.LAUNCHER,
            "com.example.reader.a11y" to BoostProtectionCategory.ACCESSIBILITY,
            "com.google.android.inputmethod.latin" to BoostProtectionCategory.IME_KEYBOARD,
            "moe.shizuku.privileged.api" to BoostProtectionCategory.SHIZUKU_BRIDGE,
            "com.rosan.dhizuku" to BoostProtectionCategory.SHIZUKU_BRIDGE,
            "com.example.wireguard" to BoostProtectionCategory.VPN_ACTIVE,
            "com.bbva.bbvacontigo" to BoostProtectionCategory.BANKING,
            "com.hihonor.deskclock" to BoostProtectionCategory.CALL_ALARM,
            "com.android.phone" to BoostProtectionCategory.CALL_ALARM,
            "com.whatsapp" to BoostProtectionCategory.MESSAGING,
            "com.atlascore.android" to BoostProtectionCategory.ATLAS_SELF,
            "com.android.systemui" to BoostProtectionCategory.SYSTEM_ESSENTIAL
        )

        for (level in RamCleanLevel.entries) {
            for ((pkg, expectedCat) in protectedCases) {
                if (level == RamCleanLevel.FUERTE && expectedCat == BoostProtectionCategory.MESSAGING) continue
                val dec = AtlasRamBooster.classifyBoostTarget(
                    packageName = pkg,
                    isSystem = false,
                    isPersistent = false,
                    isGame = false,
                    selfPackageName = "com.atlascore.android",
                    level = level,
                    includeGamesInMaxima = true,
                    protectionSnapshot = fullProtectionSnapshot
                )
                assertFalse("Expected $pkg to stay protected in $level", dec.shouldAttemptStop)
                assertNotNull("Expected skipReason for $pkg in $level", dec.skipReason)
            }
        }
    }

    @Test
    fun individualOverrideUnlocksOnlyApprovedNonCoreAppAndNeverCore() {
        // Explicit individual unlock allows user-chosen launcher override
        val unlockedNova = AtlasRamBooster.classifyBoostTarget(
            packageName = "com.teslacoilsw.launcher",
            isSystem = false,
            isPersistent = false,
            isGame = false,
            selfPackageName = "com.atlascore.android",
            level = RamCleanLevel.MAXIMA,
            protectionSnapshot = fullProtectionSnapshot,
            explicitlyUnlockedProtectedPackages = setOf("com.teslacoilsw.launcher")
        )
        assertTrue(unlockedNova.shouldAttemptStop)

        // Core packages can NEVER be unlocked even if passed in override set
        for (core in listOf("android", "com.android.systemui", "com.android.phone", "com.atlascore.android")) {
            val dec = AtlasRamBooster.classifyBoostTarget(
                packageName = core,
                isSystem = true,
                isPersistent = true,
                isGame = false,
                selfPackageName = "com.atlascore.android",
                level = RamCleanLevel.MAXIMA,
                protectionSnapshot = fullProtectionSnapshot,
                explicitlyUnlockedProtectedPackages = setOf(core)
            )
            assertFalse("Core package $core must never be unlockable", dec.shouldAttemptStop)
        }
    }

    @Test
    fun blindKillAllIsSkippedWhenCriticalLauncherOrAccessibilityExists() {
        assertTrue(AtlasRamBooster.shouldSkipBlindKillAll(fullProtectionSnapshot))
        assertFalse(AtlasRamBooster.shouldSkipBlindKillAll(BoostProtectionSnapshot()))
    }

    @Test
    fun parseEnabledAccessibilityAndImePackages_handleRealSettingStrings() {
        val a11y = AtlasRamBooster.parseEnabledAccessibilityPackages(
            "com.teslacoilsw.launcher/.NovaAccessibilityService:com.atlascore.android/.service.GameDetectorService"
        )
        assertEquals(setOf("com.teslacoilsw.launcher", "com.atlascore.android"), a11y)
        assertEquals(
            "com.google.android.inputmethod.latin",
            AtlasRamBooster.parseImePackage("com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME")
        )
    }

    @Test
    fun buildReadBackStatus_reportsAliveAndMissingAccessibilityHonestly() {
        val okStatus = AtlasRamBooster.buildReadBackStatus(
            defaultLauncherPackage = "com.teslacoilsw.launcher",
            defaultLauncherAlive = true,
            accessibilityBefore = setOf("com.teslacoilsw.launcher"),
            accessibilityAfter = setOf("com.teslacoilsw.launcher")
        )
        assertTrue(okStatus.missingAccessibilityServices.isEmpty())
        assertTrue(okStatus.honestSummary.contains("activo"))

        val alertStatus = AtlasRamBooster.buildReadBackStatus(
            defaultLauncherPackage = "com.teslacoilsw.launcher",
            defaultLauncherAlive = false,
            accessibilityBefore = setOf("com.teslacoilsw.launcher"),
            accessibilityAfter = emptySet()
        )
        assertEquals(setOf("com.teslacoilsw.launcher"), alertStatus.missingAccessibilityServices)
        assertTrue(alertStatus.honestSummary.contains("Alerta"))
    }

    @Test
    fun novaRecoverySteps_arePlainBeginnerSpanish() {
        assertTrue(AtlasRamBooster.NOVA_RECOVERY_STEPS_BEGINNER.size >= 4)
        val joined = AtlasRamBooster.NOVA_RECOVERY_STEPS_BEGINNER.joinToString(" ").lowercase()
        assertFalse(joined.contains("binder"))
        assertFalse(joined.contains("aidl"))
        assertFalse(joined.contains("api_v23"))
        assertFalse(joined.contains("subsettings"))
    }

    @Test
    fun dumpsysMeminfoParser_extractsRealBreakdownAndPerPackagePss() {
        val sample = """
            Total RAM: 11,920,000K (status normal)
             Free RAM:  3,100,000K (  900,000K cached pss)
             Used RAM:  8,200,000K (6,000,000K used pss + 2,200,000K kernel)
             Lost RAM:    620,000K
            Total PSS by process:
              512,000K: com.teslacoilsw.launcher (pid 1234)
              256,000K: com.whatsapp (pid 2345)
              128,000K: com.whatsapp:service (pid 2346)
            Total PSS by OOM adjustment:
              900,000K: Native
        """.trimIndent()

        val (mem, pkgMap) = RunningServicesInspector.parseDumpsysMeminfo(sample)
        assertTrue(mem.isMeasured)
        assertTrue(mem.totalBytes > 10_000_000_000L)
        assertTrue(mem.freeBytes > 2_500_000_000L)
        assertTrue(mem.appsBytes > 800_000_000L)
        assertTrue(mem.systemBytes > 0L)
        assertEquals(2, pkgMap["com.whatsapp"]?.second?.size)
        assertTrue((pkgMap["com.teslacoilsw.launcher"]?.first ?: 0L) > 500_000_000L)
    }

    @Test
    fun dumpsysActivityServicesParser_keepsMissingUptimeNullHonestly() {
        val sample = """
            * ServiceRecord{a1b2c3 u0 com.teslacoilsw.launcher/.NovaAccessibilityService}
              createTime=-1h23m45s10ms startingBgTimeout=--
            * ServiceRecord{d4e5f6 u0 com.example.nosuptime/.WorkerService}
              intent={cmp=com.example.nosuptime/.WorkerService}
            * ServiceRecord{f7a8b9 u0 com.example.nosuptime/.SecondService}
        """.trimIndent()

        val parsed = RunningServicesInspector.parseDumpsysActivityServices(sample)
        assertEquals(1, parsed["com.teslacoilsw.launcher"]?.first)
        assertEquals("1h23m45s10ms", parsed["com.teslacoilsw.launcher"]?.second)
        assertEquals(2, parsed["com.example.nosuptime"]?.first)
        assertNull(parsed["com.example.nosuptime"]?.second)
    }

    @Test
    fun honorRunningServicesAndAllRedirects_remainHonestAndAudited() {
        val honorSpecs = TruthEngine.buildRedirectIntentSpecs(
            destination = RedirectDestination.RUNNING_SERVICES,
            vendor = "Honor",
            appPackageName = "com.atlascore.android"
        )
        assertTrue(honorSpecs.isNotEmpty())
        assertTrue(honorSpecs.none { it.className == "com.android.settings.Settings\$RunningServicesActivity" && it.isExactDestination })
        assertTrue(honorSpecs.all { !it.isExactDestination })

        for (dest in RedirectDestination.values()) {
            val specs = TruthEngine.buildRedirectIntentSpecs(dest, "Honor", "com.atlascore.android")
            assertTrue("Empty specs for $dest", specs.isNotEmpty())
            assertTrue(specs.all { it.honestExplanation.isNotBlank() && it.routeLabel.isNotBlank() })
        }
    }

    @Test
    fun genericRoleProtection_protectsAnyFictionalPackageByRoleNotByFixedName() {
        val emptySnapshot = BoostProtectionSnapshot()
        // Without runtime role assignment, NO third-party launcher/accessibility/IME/VPN package is hardcoded.
        listOf(
            "org.fictional.launcher",
            "com.teslacoilsw.launcher",
            "org.fictional.a11ytool",
            "org.fictional.keyboard",
            "org.fictional.lockadmin",
            "org.fictional.tunnelvpn",
            "org.fictional.chatapp"
        ).forEach { pkg ->
            val dec = AtlasRamBooster.classifyBoostTarget(
                packageName = pkg,
                isSystem = false,
                isPersistent = false,
                isGame = false,
                selfPackageName = "com.atlascore.android",
                level = RamCleanLevel.MAXIMA,
                protectionSnapshot = emptySnapshot
            )
            assertTrue("Package $pkg must NOT depend on a hardcoded name list", dec.shouldAttemptStop)
        }

        // With dynamic runtime roles assigned, EVERY level (SUAVE / FUERTE / MAXIMA) protects them.
        val fictionalSnapshot = BoostProtectionSnapshot(
            defaultLauncherPackage = "org.fictional.launcher",
            installedLauncherPackages = setOf("org.fictional.launcher", "org.fictional.altlauncher"),
            enabledAccessibilityPackages = setOf("org.fictional.a11ytool"),
            activeDeviceAdminPackages = setOf("org.fictional.lockadmin"),
            activeImePackages = setOf("org.fictional.keyboard"),
            activeVpnPackages = setOf("org.fictional.tunnelvpn"),
            vpnCandidatePackages = setOf("org.fictional.vpnservice"),
            activeCallOrAlarmPackages = setOf("org.fictional.dialer", "org.fictional.alarm"),
            ongoingCallActive = true,
            bankingPackages = setOf("org.fictional.bankapp"),
            messagingPackages = setOf("org.fictional.chatapp")
        )

        val roleCases = listOf(
            "org.fictional.launcher" to BoostProtectionCategory.LAUNCHER,
            "org.fictional.altlauncher" to BoostProtectionCategory.LAUNCHER,
            "org.fictional.a11ytool" to BoostProtectionCategory.ACCESSIBILITY,
            "org.fictional.lockadmin" to BoostProtectionCategory.DEVICE_ADMIN,
            "org.fictional.keyboard" to BoostProtectionCategory.IME_KEYBOARD,
            "org.fictional.tunnelvpn" to BoostProtectionCategory.VPN_ACTIVE,
            "org.fictional.vpnservice" to BoostProtectionCategory.VPN_ACTIVE,
            "org.fictional.dialer" to BoostProtectionCategory.CALL_ALARM,
            "org.fictional.alarm" to BoostProtectionCategory.CALL_ALARM,
            "org.fictional.bankapp" to BoostProtectionCategory.BANKING
        )

        for (level in RamCleanLevel.entries) {
            for ((pkg, expectedCat) in roleCases) {
                val dec = AtlasRamBooster.classifyBoostTarget(
                    packageName = pkg,
                    isSystem = false,
                    isPersistent = false,
                    isGame = false,
                    selfPackageName = "com.atlascore.android",
                    level = level,
                    includeGamesInMaxima = true,
                    protectionSnapshot = fictionalSnapshot
                )
                assertFalse("Fictional $pkg ($expectedCat) must stay protected in $level", dec.shouldAttemptStop)
                assertEquals(expectedCat, dec.protectionCategory)
            }
        }

        // Ongoing call prevents even individual override of the active dialer.
        val dialerEntry = AtlasRamBooster.evaluateProtectedEntry(
            packageName = "org.fictional.dialer",
            protectionSnapshot = fictionalSnapshot,
            level = RamCleanLevel.MAXIMA
        )
        assertNotNull(dialerEntry)
        assertFalse(dialerEntry!!.canOverrideIndividually)
    }

    @Test
    fun readBack_flagsDeadAccessibilityServiceEvenWhenSwitchRemainsEnabled() {
        val status = AtlasRamBooster.buildReadBackStatus(
            defaultLauncherPackage = "org.fictional.launcher",
            defaultLauncherAlive = true,
            accessibilityBefore = setOf("org.fictional.a11ytool"),
            accessibilityAfter = setOf("org.fictional.a11ytool"),
            accessibilityAliveByPackage = mapOf("org.fictional.a11ytool" to false)
        )
        assertTrue(status.missingAccessibilityServices.isEmpty())
        assertEquals(setOf("org.fictional.a11ytool"), status.deadAccessibilityPackages)
        assertTrue(status.hasServiceLossAlert)
        assertTrue(status.honestSummary.contains("interruptor siga encendido"))
        assertTrue(status.honestSummary.contains("reiniciar"))
    }

    @Test
    fun perAppOverrideWarning_mentionsRebootForLauncherAndAccessibility() {
        for (cat in listOf(BoostProtectionCategory.LAUNCHER, BoostProtectionCategory.ACCESSIBILITY, BoostProtectionCategory.DEVICE_ADMIN)) {
            val warning = AtlasRamBooster.buildPerAppOverrideWarning(
                com.atlascore.android.core.system.BoostProtectionEntry(
                    packageName = "org.fictional.app",
                    label = "App ficticia",
                    category = cat,
                    reasonBeginner = "Razón llana",
                    reasonAdvanced = "Rol",
                    canOverrideIndividually = true
                )
            )
            assertTrue("Warning for $cat must mention reinicio", warning.contains("reiniciar", ignoreCase = true))
        }
    }

    @Test
    fun dumpsysVpnAndLiveServiceParsers_extractActivePackages() {
        val vpnDump = """
            NetworkAgentInfo{ni{[type: VPN[], state: CONNECTED/CONNECTED]} ownerPkg=org.fictional.tunnelvpn}
            VPN mPackage: org.fictional.secondvpn
        """.trimIndent()
        val parsedVpn = AtlasRamBooster.parseActiveVpnPackagesFromDumpsys(vpnDump)
        assertTrue(parsedVpn.contains("org.fictional.tunnelvpn"))
        assertTrue(parsedVpn.contains("org.fictional.secondvpn"))

        val svcDump = """
            * ServiceRecord{a1b2c3 u0 org.fictional.a11ytool/.GestureService}
        """.trimIndent()
        assertEquals(setOf("org.fictional.a11ytool"), AtlasRamBooster.parseLiveServicePackagesFromDumpsys(svcDump))
    }

    @Test
    fun callProtection_remainsConservativeWithoutReadPhoneStateOrOnSecurityException() {
        val unverified = AtlasRamBooster.resolveCallProtectionStatus(
            audioCallActive = false,
            telecomInCall = null
        )
        assertFalse(unverified.ongoingCallActive)
        assertTrue(unverified.callStateUnverified)

        val unverifiedSnapshot = BoostProtectionSnapshot(
            activeCallOrAlarmPackages = setOf("org.fictional.dialer"),
            ongoingCallActive = unverified.ongoingCallActive,
            callStateUnverified = unverified.callStateUnverified
        )
        assertTrue(AtlasRamBooster.shouldSkipBlindKillAll(unverifiedSnapshot))
        val entry = AtlasRamBooster.evaluateProtectedEntry(
            packageName = "org.fictional.dialer",
            protectionSnapshot = unverifiedSnapshot,
            level = RamCleanLevel.MAXIMA
        )
        assertNotNull(entry)
        assertFalse("Unverified call state must lock dialer override conservatively", entry!!.canOverrideIndividually)

        val verifiedIdle = AtlasRamBooster.resolveCallProtectionStatus(
            audioCallActive = false,
            telecomInCall = false
        )
        assertFalse(verifiedIdle.ongoingCallActive)
        assertFalse(verifiedIdle.callStateUnverified)

        val audioActive = AtlasRamBooster.resolveCallProtectionStatus(
            audioCallActive = true,
            telecomInCall = null
        )
        assertTrue(audioActive.ongoingCallActive)
        assertFalse(audioActive.callStateUnverified)

        val candidates = listOf(
            java.io.File("src/main/java/com/atlascore/android/core/system/AtlasRamBooster.kt"),
            java.io.File("app/src/main/java/com/atlascore/android/core/system/AtlasRamBooster.kt")
        )
        val boosterSrc = candidates.first { it.exists() }.readText()
        assertFalse("Must not call permission-gated TelecomManager.isInCall without READ_PHONE_STATE", boosterSrc.contains("?.isInCall"))
    }
}
