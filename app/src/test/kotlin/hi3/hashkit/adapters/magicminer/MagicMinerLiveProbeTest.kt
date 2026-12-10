package hi3.hashkit.adapters.magicminer

import hi3.hashkit.di.AppModule
import hi3.hashkit.domain.adapter.MinerHost
import hi3.hashkit.domain.adapter.ProbeResult
import hi3.hashkit.domain.adapter.TelemetryResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Opt-in LAN probe (skipped unless MAGICMINER_HOST is set): runs the real adapter, on the app's
 * own HTTP client, against a machine, e.g. `MAGICMINER_HOST=10.20.2.10 ./gradlew
 * :app:testDebugUnitTest --tests '*MagicMinerLiveProbeTest' -i | grep MAGIC_PROBE`.
 * Read-only: one GET of /api/overview per call. Verified 2026-12-10 on an HQ01, firmware v1.0.1.
 */
class MagicMinerLiveProbeTest {
    @Test
    fun probe() = runBlocking {
        val host = System.getenv("MAGICMINER_HOST"); assumeTrue(host != null)
        val adapter = MagicMinerAdapter(AppModule.okHttpClient())
        val probe = adapter.probe(MinerHost(host!!, adapter.defaultPort))
        assertTrue("probe was $probe", probe is ProbeResult.Supported)
        probe as ProbeResult.Supported
        assertEquals(MagicMinerAdapter.TYPE, probe.adapterType)
        val telemetry = adapter.getTelemetry(MinerHost(host, 0))
        assertTrue("telemetry was $telemetry", telemetry is TelemetryResult.Success)
        val t = (telemetry as TelemetryResult.Success).telemetry
        println(
            "MAGIC_PROBE model=${probe.identity.model} asic=${probe.identity.asicModel} " +
                "fw=${probe.identity.firmwareVersion} status=${t.status} " +
                "hashrate=${t.hashrateGhs.value} GH/s power=${t.powerW.value} W chip=${t.chipTempC.value} C " +
                "fans=${t.fans.map { it.rpm }} chips=${t.asicCount} pool=${t.poolUrl}:${t.poolPort}",
        )
    }
}
