package hi3.hashkit.adapters.magicminer

import hi3.hashkit.adapters.espminer.EspMinerParser
import hi3.hashkit.domain.model.MinerStatus
import hi3.hashkit.domain.model.ValueSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MagicMinerParserTest {

    // Recorded from a real HQ01 on the user's network (wallet, SSID, MAC, IP redacted).
    private val real: String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/magicminer/real_hq01_v1.0.1_overview.json"))
            .bufferedReader().readText()

    private fun edited(vararg replacements: Pair<String, String>): String =
        replacements.fold(real) { body, (from, to) ->
            check(from in body) { "fixture no longer contains $from" }
            body.replace(from, to)
        }

    @Test
    fun `parses the real HQ01 overview`() {
        val parsed = MagicMinerParser.parseOverview(real)!!
        with(parsed.identity) {
            assertEquals("02:00:00:00:08:12", macAddress)
            assertEquals("HQ01", model)
            assertEquals("BM1370", asicModel)
            assertEquals("v1.0.1", firmwareVersion)
            assertEquals("Magicminer", manufacturer)
            assertEquals("mac:02:00:00:00:08:12", stableKey("192.168.1.50"))
        }
        with(parsed.telemetry) {
            assertEquals(MinerStatus.ONLINE, status)
            assertEquals(30553.68, hashrateGhs.value!!, 0.01)
            assertEquals(30600.0, expectedHashrateGhs.value!!, 0.01)
            assertEquals(492.587, powerW.value!!, 0.001)
            assertEquals(ValueSource.MEASURED, powerW.source)
            assertEquals(16.12, efficiencyJTh.value!!, 0.01)
            // Absent core sensors report -1 and must not drag the reading down.
            assertEquals(65.0, chipTempC.value!!, 0.001)
            // temp_vr of 0 means "no sensor" on this board.
            assertNull(vrTempC.value)
            assertEquals(listOf(2413, 2323), fans.map { it.rpm })
            assertEquals(listOf(46, 46), fans.map { it.percent })
            assertEquals(true, autoFanEnabled)
            assertEquals(500.0, frequencyMhz.value!!, 0.001)
            assertEquals(11010.0, inputVoltageMv.value!!, 0.001)
            assertNull(coreVoltageMv.value)
            assertEquals(30, asicCount)
            assertEquals(9939L, sharesAccepted)
            assertEquals(5L, sharesRejected)
            assertEquals(414788724.0, bestDifficulty!!, 0.5)
            assertEquals(34880L, uptimeSeconds)
            assertEquals(145088938867954.0, networkDifficulty!!, 1.0)
            assertEquals("solo.ckpool.org", poolUrl)
            assertEquals(3333, poolPort)
            assertEquals(false, usingFallbackPool)
            assertNotNull(workerName)
        }
    }

    @Test
    fun `reports the secondary pool when the miner has failed over`() {
        val t = MagicMinerParser.parseOverview(edited("\"using_secondary\": 0" to "\"using_secondary\": 1"))!!.telemetry
        assertEquals("public-pool.io", t.poolUrl)
        assertEquals(true, t.usingFallbackPool)
    }

    @Test
    fun `paused, overheated or a dead chip is degraded`() {
        fun status(vararg r: Pair<String, String>) = MagicMinerParser.parseOverview(edited(*r))!!.telemetry.status
        assertEquals(MinerStatus.DEGRADED, status("\"mining_active\": true" to "\"mining_active\": false"))
        assertEquals(MinerStatus.DEGRADED, status("\"overheat_mode\": 0" to "\"overheat_mode\": 1"))
        assertEquals(MinerStatus.DEGRADED, status("\"total_ghs\": 986.7910156" to "\"total_ghs\": 0"))
        // A chip at zero right after boot is still spinning up, not dead.
        assertEquals(
            MinerStatus.ONLINE,
            status("\"total_ghs\": 986.7910156" to "\"total_ghs\": 0", "\"uptime_sec\": 34880" to "\"uptime_sec\": 30"),
        )
    }

    @Test
    fun `declines bodies that are not a Magicminer overview`() {
        assertNull(MagicMinerParser.parseOverview("<html>login</html>"))
        assertNull(MagicMinerParser.parseOverview("{\"hashRate\": 500, \"ASICModel\": \"BM1366\", \"version\": \"v2.15.1\"}"))
        // And the ESP-Miner parser does not claim a Magicminer body as one of its own.
        val asEsp = EspMinerParser.parseSystemInfo(real)
        assertNull(asEsp?.identity?.asicModel)
        assertNull(asEsp?.identity?.firmwareVersion)
    }
}
