package hi3.hashkit.adapters.magicminer

import hi3.hashkit.core.Units
import hi3.hashkit.domain.model.FanReading
import hi3.hashkit.domain.model.MinerIdentity
import hi3.hashkit.domain.model.MinerStatus
import hi3.hashkit.domain.model.MinerTelemetry
import hi3.hashkit.domain.model.Sourced
import java.time.Instant
import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Parser for the Magicminer web API's `GET /api/overview` body. Field names and units follow
 * a capture from a real HQ01 (30× BM1370, firmware v1.0.1): hashrate in GH/s, power in W,
 * temperatures in °C with -1 for an absent sensor, voltages in mV, frequency in MHz.
 */
object MagicMinerParser {

    data class Parsed(val identity: MinerIdentity, val telemetry: MinerTelemetry)

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Null when the body is not JSON or lacks the fields every Magicminer overview carries. */
    fun parseOverview(body: String, now: Instant = Instant.now()): Parsed? {
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (FINGERPRINT_KEYS.any { it !in obj }) return null
        return Parsed(identityOf(obj), telemetryOf(obj, now))
    }

    private fun identityOf(obj: JsonObject) = MinerIdentity(
        macAddress = obj.str("mac_addr"),
        hostname = obj.str("hostname"),
        manufacturer = MANUFACTURER,
        model = obj.str("model_name"),
        asicModel = obj.str("asic_model"),
        firmwareFamily = MANUFACTURER,
        firmwareVersion = obj.str("fw_version"),
    )

    private fun telemetryOf(obj: JsonObject, now: Instant): MinerTelemetry {
        val hashrate = obj.num("hashrate_ghs")
        val power = obj.num("power_watts")?.takeIf { it > 0 }
        val asics = (obj["hash_stats"] as? JsonObject)?.get("asics") as? JsonArray
        val onSecondary = obj.num("using_secondary")?.let { it != 0.0 }
        val pool = if (onSecondary == true) "secondary" else "stratum"
        val fanPercent = obj.num("fan_speed_pct")?.roundToInt()
        return MinerTelemetry(
            timestamp = now,
            status = statusOf(obj, asics),
            hashrateGhs = Sourced.reported(hashrate),
            expectedHashrateGhs = Sourced.reported(obj.num("hashrate_expected_ghs")?.takeIf { it > 0 }),
            powerW = Sourced.measured(power),
            efficiencyJTh = Sourced.calculated(Units.efficiencyJTh(power, hashrate)),
            chipTempC = Sourced.measured(hottestCore(obj)),
            vrTempC = Sourced.measured(obj.num("temp_vr")?.takeIf { it > 0 }),
            fans = listOf("fan1_rpm", "fan2_rpm").mapIndexedNotNull { i, key ->
                obj.num(key)?.let { FanReading(index = i, rpm = it.roundToInt(), percent = fanPercent) }
            },
            autoFanEnabled = obj.num("fan_auto")?.let { it != 0.0 },
            frequencyMhz = Sourced.reported(obj.num("freq_actual_mhz") ?: obj.num("freq_target_mhz")),
            // The hash chain's supply rail (about 11 V on the HQ01), not a per-chip core voltage.
            inputVoltageMv = Sourced.measured(obj.num("voltage_actual_mv")?.takeIf { it > 0 }),
            asicCount = asics?.size,
            sharesAccepted = obj.num("shares_accepted")?.toLong(),
            sharesRejected = obj.num("shares_rejected")?.toLong(),
            bestDifficulty = obj.num("best_diff"),
            bestSessionDifficulty = obj.num("best_diff_session"),
            uptimeSeconds = obj.num("uptime_sec")?.toLong(),
            networkDifficulty = obj.num("network_diff")?.takeIf { it > 0 },
            poolUrl = obj.str("${pool}_url"),
            poolPort = obj.num("${pool}_port")?.toInt(),
            workerName = obj.str("${pool}_user"),
            usingFallbackPool = onSecondary,
        )
    }

    /**
     * ONLINE while hashing normally. DEGRADED when hashing is paused, the firmware is in its
     * overheat mode, or — once it has run long enough to settle — a chip reports no hashrate.
     */
    private fun statusOf(obj: JsonObject, asics: JsonArray?): MinerStatus {
        val paused = (obj["mining_active"] as? JsonPrimitive)?.booleanOrNull == false
        val overheated = (obj.num("overheat_mode") ?: 0.0) != 0.0
        val settled = (obj.num("uptime_sec") ?: 0.0) >= SETTLE_SECONDS
        val deadChip = settled && asics.orEmpty().any { chip ->
            ((chip as? JsonObject)?.num("total_ghs") ?: 1.0) <= 0.0
        }
        return if (paused || overheated || deadChip) MinerStatus.DEGRADED else MinerStatus.ONLINE
    }

    private fun hottestCore(obj: JsonObject): Double? =
        (obj["temp_cores"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }
            ?.filter { it > 0 }
            ?.maxOrNull()
            ?: obj.num("temp_core_1")?.takeIf { it > 0 }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

    private fun JsonObject.num(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

    const val MANUFACTURER = "Magicminer"
    private const val SETTLE_SECONDS = 600.0

    /** Present in every overview and, together, in no other supported family's API. */
    private val FINGERPRINT_KEYS = listOf("hashrate_ghs", "mining_active", "fw_version", "model_name")
}
