package hi3.hashkit.adapters.magicminer

import hi3.hashkit.discovery.MinerHostValidator
import hi3.hashkit.domain.adapter.MinerAdapter
import hi3.hashkit.domain.adapter.MinerHost
import hi3.hashkit.domain.adapter.ProbeResult
import hi3.hashkit.domain.adapter.TelemetryResult
import hi3.hashkit.domain.model.MinerCapabilities
import hi3.hashkit.domain.model.MinerIdentity
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Monitoring adapter for Magicminer machines (verified live on an HQ01, firmware v1.0.1).
 *
 * The device serves a web UI on port 80 backed by an unauthenticated JSON API under `/api`.
 * Everything this adapter reads comes from one `GET /api/overview`; a host that answers that
 * path with the Magicminer field set is recognized, anything else is declined. ESP-Miner's
 * `/api/system/info` is a 404 here, so the two families never claim each other's devices.
 *
 * The API also has write endpoints (`POST /api/restart`, `/api/mining/stop`, `/api/mining/start`,
 * `/api/overview` for settings, firmware uploads). Their request bodies and effects have not
 * been exercised against hardware, so this adapter is read-only and never sends a POST.
 */
@Singleton
class MagicMinerAdapter @Inject constructor(
    private val client: OkHttpClient,
) : MinerAdapter {

    override val adapterType: String = TYPE
    override val displayName: String = "Magicminer"
    override val defaultPort: Int = DEFAULT_PORT

    override suspend fun probe(host: MinerHost): ProbeResult = withContext(Dispatchers.IO) {
        when (val fetched = overview(host)) {
            is Fetched.Ok -> MagicMinerParser.parseOverview(fetched.body)
                ?.let { ProbeResult.Supported(TYPE, it.identity, fetched.body) }
                ?: ProbeResult.NotThisDevice
            is Fetched.HttpError -> ProbeResult.NotThisDevice
            is Fetched.NetworkError -> ProbeResult.Unreachable(fetched.cause)
        }
    }

    override suspend fun getIdentity(host: MinerHost): MinerIdentity? =
        (probe(host) as? ProbeResult.Supported)?.identity

    override suspend fun getTelemetry(host: MinerHost): TelemetryResult = withContext(Dispatchers.IO) {
        when (val fetched = overview(host)) {
            is Fetched.Ok -> MagicMinerParser.parseOverview(fetched.body)
                ?.let { TelemetryResult.Success(it.telemetry, fetched.body) }
                ?: TelemetryResult.ParseError("Unparseable /api/overview body", fetched.body)
            is Fetched.HttpError -> TelemetryResult.Offline("HTTP ${fetched.code}")
            is Fetched.NetworkError -> TelemetryResult.Offline(fetched.cause)
        }
    }

    override fun getCapabilities(identity: MinerIdentity?): MinerCapabilities =
        MinerCapabilities.monitoringOnly(
            "Magicminer controls (restart, pause, pools, fan, tuning) are not yet verified against " +
                "real hardware; monitoring shows hashrate, power, temps, fans, shares and pool.",
        )

    private fun overview(host: MinerHost): Fetched {
        if (!MinerHostValidator.resolvesToAllowed(host.host)) {
            return Fetched.NetworkError("Refused: ${host.host} is not a private/Tailscale address")
        }
        val port = if (host.port > 0) host.port else DEFAULT_PORT
        val request = Request.Builder().url("http://${host.host}:$port$OVERVIEW_PATH").get().build()
        return try {
            client.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) Fetched.Ok(resp.body?.string().orEmpty()) else Fetched.HttpError(resp.code)
            }
        } catch (e: IOException) {
            Fetched.NetworkError(e.message ?: e.javaClass.simpleName)
        }
    }

    private sealed interface Fetched {
        data class Ok(val body: String) : Fetched
        data class HttpError(val code: Int) : Fetched
        data class NetworkError(val cause: String) : Fetched
    }

    companion object {
        const val TYPE = "magicminer"
        const val DEFAULT_PORT = 80
        const val OVERVIEW_PATH = "/api/overview"
    }
}
