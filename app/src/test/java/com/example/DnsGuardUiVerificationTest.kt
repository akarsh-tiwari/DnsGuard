package com.example

import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.helpers.EncryptedBackupHelper
import com.example.helpers.PacketPriorityQueueHelper
import com.example.ui.theme.DnsGuardThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class DnsGuardUiVerificationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun verifyAllFiveThemesAndFiveTabsAndWeakSignalBanner() {
        composeRule.onNodeWithText("DnsGuard").assertIsDisplayed()
        composeRule.onNodeWithTag("radar_shield_orb").assertIsDisplayed()
        composeRule.onNodeWithText("RADIO: AUTO").assertIsDisplayed()
        composeRule.onNodeWithText("Android → DnsGuard AI → Active DNS").assertIsDisplayed()

        // Cycle all 5 themes via top app bar swatches
        DnsGuardThemeId.entries.forEach { id ->
            composeRule.onNodeWithTag("theme_swatch_${id.name.lowercase()}").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("radar_shield_orb").assertIsDisplayed()
        }

        // Navigate Boost -> set High Packet Loss -> verify Home Weak-Network Auto-Boost banner
        composeRule.onNodeWithTag("nav_tab_boost").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("area_cond_high_packet_loss").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_tab_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Weak-network Auto-Boost active", substring = true).assertIsDisplayed()

        // Verify Net and Logs tabs switch cleanly without click-blocking overlays
        composeRule.onNodeWithTag("nav_tab_net").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Built-in VPN Tunnel").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_logs").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("logs_segment_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stream_filter_radio").assertIsDisplayed()
        composeRule.onNodeWithTag("logs_segment_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Theme Studio (5 Distinct Themes)").assertIsDisplayed()
    }

    @Test
    fun verifyAddDnsModalCustomAtTopAndProgressiveDisclosure() {
        composeRule.onNodeWithTag("nav_tab_pool").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_add_dns_modal").performClick()
        composeRule.waitForIdle()

        val customBtn = composeRule.onNodeWithTag("add_custom_dns_button").fetchSemanticsNode()
        val presetDropdown = composeRule.onNodeWithTag("preset_dns_dropdown_trigger").fetchSemanticsNode()
        assertTrue(
            "'+ Add your custom DNS' must be strictly above Preset DNS dropdown",
            customBtn.boundsInRoot.top < presetDropdown.boundsInRoot.top
        )

        // Form fields must remain strictly hidden initially
        assertEquals(0, composeRule.onAllNodesWithTag("dns_display_name_input").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("dns_endpoint_input").fetchSemanticsNodes().size)

        // Open preset dropdown & select NextDNS -> fields + Profile ID input disclosed
        composeRule.onNodeWithTag("preset_dns_dropdown_trigger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("NextDNS").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nextdns_profile_input").assertIsDisplayed()
        composeRule.onNodeWithTag("dns_display_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("dns_endpoint_input").assertIsDisplayed()
    }

    @Test
    fun verifyAes256GcmEncryptedBackupRoundtripAndTamperRejection() {
        val secretConfig = """{"app":"DnsGuard","version":"1.0.0","byok":"secret_rule_token_991"}"""
        val pass = "StrongPass#2026"

        val encryptedEnvelope = EncryptedBackupHelper.encryptWithPassphrase(secretConfig, pass)
        assertNotEquals(secretConfig, encryptedEnvelope)
        assertFalse("Ciphertext must not contain plaintext", encryptedEnvelope.contains("secret_rule_token_991"))
        val b64Plain = Base64.encodeToString(secretConfig.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        assertFalse("Ciphertext must not be mere Base64", encryptedEnvelope.contains(b64Plain))
        assertTrue(encryptedEnvelope.contains("\"cipher\": \"AES-256-GCM\""))
        assertTrue(encryptedEnvelope.contains("\"kdf\": \"PBKDF2WithHmacSHA256\""))

        val decrypted = EncryptedBackupHelper.decryptWithPassphrase(encryptedEnvelope, pass)
        assertEquals(secretConfig, decrypted)

        // Wrong passphrase must fail GCM authentication tag verification
        val wrongPassFailed = runCatching {
            EncryptedBackupHelper.decryptWithPassphrase(encryptedEnvelope, "WrongPass#0000")
        }.isFailure
        assertTrue("Decryption with wrong passphrase must fail GCM auth tag", wrongPassFailed)

        // Priority queue pacing verification
        val pq = PacketPriorityQueueHelper()
        pq.setPriority("com.phonepe.app", PacketPriorityQueueHelper.PriorityClass.FOREGROUND_PRIORITY)
        pq.setPriority("com.instagram.android", PacketPriorityQueueHelper.PriorityClass.BACKGROUND_THROTTLED)
        assertEquals(0L, pq.computePacingDelayMs("com.phonepe.app", true))
        assertEquals(360L, pq.computePacingDelayMs("com.instagram.android", true))
    }
}
