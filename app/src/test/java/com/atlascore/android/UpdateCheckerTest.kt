package com.atlascore.android

import com.atlascore.android.core.model.UpdateChannel
import com.atlascore.android.core.system.UpdateChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun releaseSelectionHonorsPreviewChannels() {
        assertTrue(UpdateChecker.isEligibleForChannel("v4.3.0-canary.1", "", true, UpdateChannel.CANARY))
        assertTrue(UpdateChecker.isEligibleForChannel("v4.3.0-alpha.1", "", true, UpdateChannel.ALFA))
        assertFalse(UpdateChecker.isEligibleForChannel("v4.3.0-alpha.1", "", true, UpdateChannel.ESTABLE))
        assertTrue(UpdateChecker.isEligibleForChannel("v4.3.0-beta.1", "", true, UpdateChannel.BETA))
        assertTrue(UpdateChecker.isEligibleForChannel("v4.2.0", "", false, UpdateChannel.ESTABLE))
        assertFalse(UpdateChecker.isEligibleForChannel("v4.2.0-rc.1", "", true, UpdateChannel.ESTABLE))
    }
}
