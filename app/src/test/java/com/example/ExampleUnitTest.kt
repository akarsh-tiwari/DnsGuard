package com.example

import com.example.engine.DomainScorerEngine
import com.example.model.DnsPresetCatalog
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun fastDomainScorer_classifiesThreatsAndSafeDomains() {
        val safe = DomainScorerEngine.scoreFast("api.github.com")
        assertEquals("Safe", safe.label)
        assertFalse(safe.shouldBlock)

        val ad = DomainScorerEngine.scoreFast("googleads.g.doubleclick.net")
        assertEquals("Ad", ad.label)
        assertTrue(ad.shouldBlock)

        val tracker = DomainScorerEngine.scoreFast("events.appsflyer.com")
        assertEquals("Tracker", tracker.label)
        assertTrue(tracker.shouldBlock)

        val phish = DomainScorerEngine.scoreFast("hdfc-kyc-update-verify.tk")
        assertEquals("Malware/Phishing", phish.label)
        assertTrue(phish.shouldBlock)
        assertTrue("Expected < 5ms inference", phish.latencyMicros < 5000L)
    }

    @Test
    fun presetCatalog_excludesDisallowedResolversAndIncludesRequiredOnes() {
        val allText = DnsPresetCatalog.items.joinToString(" ") {
            "${it.displayName} ${it.hostname} ${it.endpoint}".lowercase()
        }
        assertFalse("Mullvad must be excluded", allText.contains("mullvad"))
        assertFalse("dns0.eu must be excluded", allText.contains("dns0.eu"))
        assertTrue(allText.contains("p2.freedns.controld.com"))
        assertTrue(allText.contains("noads.joindns4.eu"))
        assertTrue(allText.contains("dot.sb"))
        assertTrue(DnsPresetCatalog.items.any { it.id == "nextdns" && it.requiresProfileId })
    }
}
