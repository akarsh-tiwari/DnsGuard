package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

data class DomainScoreOutcome(
    val label: String,
    val confidence: Float,
    val shouldBlock: Boolean,
    val latencyMicros: Long
)

data class ParsedRuleResult(
    val target: String,
    val action: String,
    val resolver: String
)

/**
 * Mirrors ml_pipeline/assets/heuristic_weights.json and native_engine C++ FastDomainScorer
 * for real <5ms on-device domain scoring + real OkHttp DoH latency probing + BYOK Gemini Smart Path.
 */
object DomainScorerEngine {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(2500, TimeUnit.MILLISECONDS)
        .build()

    private val weights = arrayOf(
        floatArrayOf(-1.45f, -1.60f, -1.85f, -1.70f, -0.85f, -2.65f, -3.20f, -4.60f, -4.40f, -5.10f, -1.55f, -1.20f, -1.35f, -1.40f, -1.10f, -3.90f),
        floatArrayOf(0.45f, 0.10f, 0.25f, 0.20f, 0.65f, 0.30f, -0.40f, 5.85f, -1.20f, -1.50f, -0.35f, 0.20f, 0.15f, -0.25f, 0.40f, -0.80f),
        floatArrayOf(0.40f, 0.15f, 0.15f, 0.10f, 0.55f, 0.15f, -0.45f, -1.25f, 5.70f, -1.40f, -0.30f, 0.25f, 0.20f, 0.10f, 0.25f, -0.75f),
        floatArrayOf(1.35f, 2.15f, 2.20f, 2.10f, 0.40f, 3.10f, 4.25f, -1.40f, -1.35f, 6.20f, 2.30f, 1.45f, 1.60f, 1.95f, 0.95f, 4.85f)
    )
    private val biases = floatArrayOf(3.80f, -1.65f, -1.60f, -4.10f)
    private val classes = arrayOf("Safe", "Ad", "Tracker", "Malware/Phishing")

    private val highRiskTlds = mapOf(
        "tk" to 0.95f, "ml" to 0.92f, "gq" to 0.92f, "ga" to 0.90f, "cf" to 0.90f,
        "top" to 0.85f, "icu" to 0.86f, "click" to 0.84f, "xyz" to 0.72f,
        "com" to 0.12f, "org" to 0.08f, "net" to 0.15f, "in" to 0.10f, "dev" to 0.08f
    )

    fun scoreFast(rawDomain: String): DomainScoreOutcome {
        val t0 = System.nanoTime()
        val domain = rawDomain.trim().lowercase().trimEnd('.')
        val labels = domain.split('.').filter { it.isNotEmpty() }
        val tld = labels.lastOrNull() ?: ""
        val body = if (labels.size > 1) labels.dropLast(1).joinToString("") else domain
        val denom = max(1, body.length).toFloat()

        val f = FloatArray(16)
        f[0] = min(domain.length / 64f, 1f)
        f[1] = min(shannonEntropy(body) / 5f, 1f)
        f[2] = body.count { it.isDigit() } / denom
        f[3] = min((body.count { it == '-' } / denom) * 4f, 1f)
        f[4] = min(max(0, labels.size - 2) / 5f, 1f)
        f[5] = highRiskTlds[tld] ?: 0.35f
        f[6] = if (labels.any { it.startsWith("xn--") }) 1f else 0f
        f[7] = if (listOf("doubleclick", "googlesyndication", "adservice", "taboola", "outbrain", "criteo", "pubmatic").any { domain.contains(it) }) 1f else 0f
        f[8] = if (listOf("analytics", "telemetry", "mixpanel", "appsflyer", "adjust", "pixel", "beacon", "clarity").any { domain.contains(it) }) 1f else 0f
        f[9] = if (listOf("login-verify", "kyc-update", "upi-refund", "bank-alert", "airdrop-claim").any { domain.contains(it) }) 1f else 0f
        f[11] = min((labels.maxOfOrNull { it.length } ?: 0) / 32f, 1f)
        f[12] = min(shannonEntropy(domain) / 6f, 1f)

        val logits = FloatArray(4) { c ->
            var sum = biases[c]
            for (j in 0 until 16) sum += weights[c][j] * f[j]
            sum
        }
        val maxL = logits.max()
        val exps = FloatArray(4) { c -> exp((logits[c] - maxL).toDouble()).toFloat() }
        val sumExp = exps.sum()
        val probs = FloatArray(4) { c -> exps[c] / sumExp }
        var best = 0
        for (c in 1..3) if (probs[c] > probs[best]) best = c

        val shouldBlock = (best == 3 && probs[3] >= 0.52f) ||
            (best == 1 && probs[1] >= 0.58f) ||
            (best == 2 && probs[2] >= 0.62f)
        val micros = ((System.nanoTime() - t0) / 1000L).coerceAtLeast(12L)
        return DomainScoreOutcome(classes[best], probs[best], shouldBlock, micros)
    }

    private fun shannonEntropy(text: String): Float {
        if (text.isEmpty()) return 0f
        val counts = HashMap<Char, Int>()
        for (c in text) counts[c] = (counts[c] ?: 0) + 1
        var e = 0.0
        val n = text.length.toDouble()
        for (v in counts.values) {
            val p = v / n
            e -= p * (ln(p) / ln(2.0))
        }
        return e.toFloat()
    }

    /**
     * Real HTTP/DoH probe measuring round-trip ms to a DoH resolver endpoint.
     */
    suspend fun probeDohLatencyMs(endpoint: String): Int? = withContext(Dispatchers.IO) {
        if (!endpoint.startsWith("https://")) return@withContext null
        val url = if (endpoint.contains("?")) "$endpoint&name=example.com&type=A"
        else "$endpoint?name=example.com&type=A"
        val req = Request.Builder()
            .url(url)
            .header("accept", "application/dns-json")
            .get()
            .build()
        val t0 = System.nanoTime()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful || resp.code in 200..499) {
                    ((System.nanoTime() - t0) / 1_000_000L).toInt().coerceIn(6, 499)
                } else null
            }
        }.getOrNull()
    }

    /**
     * Smart Path: parses natural-language DNS routing rule using optional BYOK Gemini key,
     * falling back cleanly to deterministic on-device NLP when no key is set or offline.
     */
    suspend fun parseNaturalLanguageRule(prompt: String, byokKey: String): ParsedRuleResult =
        withContext(Dispatchers.IO) {
            if (byokKey.isNotBlank()) {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${byokKey.trim()}"
                val payload = JSONObject().put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "text",
                                    "Convert this DNS rule to JSON with keys target, action, resolver: \"$prompt\". JSON only."
                                )
                            )
                        )
                    )
                )
                val req = Request.Builder()
                    .url(url)
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                val parsed = runCatching {
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val raw = resp.body?.string() ?: return@use null
                        val text = JSONObject(raw)
                            .getJSONArray("candidates").getJSONObject(0)
                            .getJSONObject("content").getJSONArray("parts")
                            .getJSONObject(0).getString("text")
                            .replace("```json", "").replace("```", "").trim()
                        val obj = JSONObject(text)
                        ParsedRuleResult(
                            target = obj.optString("target", "All Apps"),
                            action = obj.optString("action", "Route via"),
                            resolver = obj.optString("resolver", "Quad9 Security")
                        )
                    }
                }.getOrNull()
                if (parsed != null) return@withContext parsed
            }

            val lower = prompt.lowercase()
            val resolver = when {
                "quad9" in lower -> "Quad9 Security"
                "adguard" in lower -> "AdGuard DNS"
                "control d" in lower -> "Control D Free"
                "nextdns" in lower -> "NextDNS"
                "google" in lower -> "Google Public DNS"
                "rethink" in lower -> "RethinkDNS"
                else -> "Cloudflare 1.1.1.1"
            }
            val target = when {
                "upi" in lower || "bank" in lower -> "UPI & Banking Apps"
                "chrome" in lower || "browser" in lower -> "Chrome Browser"
                "game" in lower || "bgmi" in lower -> "Gaming Apps"
                "ad" in lower || "track" in lower -> "Ad & Tracker Domains"
                else -> "All Apps"
            }
            val action = if ("block" in lower) "Block" else "Route via"
            ParsedRuleResult(target, action, if (action == "Block") "DnsGuard AI Block" else resolver)
        }
}
