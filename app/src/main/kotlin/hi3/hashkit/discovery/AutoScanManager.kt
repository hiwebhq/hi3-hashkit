package hi3.hashkit.discovery

import hi3.hashkit.data.poll.PollingEngine
import hi3.hashkit.data.prefs.SettingsRepository
import hi3.hashkit.data.repo.AddMinerResult
import hi3.hashkit.data.repo.FarmRepository
import hi3.hashkit.data.repo.MinerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-level background scanner for the local subnet. It runs independently of any screen
 * so a scan kicked off at launch keeps going while the user reads the dashboard — by the
 * time they open Add Miner, LAN devices are already discovered and tracked.
 *
 * The user controls it directly: start / stop / restart, and change the target CIDR. The
 * device's current LAN IP is surfaced so it's clear which network is being scanned. When a
 * farm/site is active, its subnets are scanned and discovered miners are tagged to it — the
 * same primitive intended to back future ASIC-discovery and log-audit tooling.
 *
 * Same safety envelope as the manual scan: only private/CGNAT hosts are probed, on the
 * adapters' known ports, and each CIDR is capped by [SubnetUtils.DEFAULT_MAX_PREFIX].
 */
@Singleton
class AutoScanManager @Inject constructor(
    private val scanner: MinerScanner,
    private val repository: MinerRepository,
    private val pollingEngine: PollingEngine,
    private val networkInspector: NetworkInspector,
    private val settingsRepository: SettingsRepository,
    private val farmRepository: FarmRepository,
) {
    data class State(
        /** The device's current LAN IPv4 address, or null when off-network. */
        val localIp: String? = null,
        /** Target range(s), e.g. "10.0.0.0/24, 10.0.1.0/24". Empty until a network is detected. */
        val cidr: String = "",
        val running: Boolean = false,
        val scanned: Int = 0,
        val total: Int = 0,
        val found: Int = 0,
        val message: String? = null,
        /** Farm being populated by the current/last scan, if any. */
        val farmId: Long? = null,
        val farmName: String? = null,
        /** Wall-clock of the last completed scan, for an honest "last scan" line. */
        val lastFinishedAtMs: Long? = null,
    )

    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var scanJob: Job? = null

    /** Refresh the detected IP/CIDR without starting a scan (call when a screen opens). */
    fun refreshNetwork() {
        val ip = networkInspector.localPrivateAddresses().firstOrNull()
        val detected = networkInspector.defaultScanCidr()?.let { "${it.baseIp}/${it.prefix}" }
        _state.value = _state.value.copy(
            localIp = ip,
            cidr = _state.value.cidr.ifBlank { detected ?: "" },
        )
    }

    /** Start a scan only if one isn't already running — the launch-time entry point. */
    fun startIfEnabled() {
        scope.launch {
            if (!settingsRepository.current().autoScanOnStartup) return@launch
            // Prefer the active farm's subnets; fall back to the detected /24.
            val farm = farmRepository.activeOrDefaultFarm()
            val farmCidr = farm?.subnetsCsv?.let(SubnetUtils::normalizeRanges)
            if (farm != null && farmCidr != null) {
                _state.value = _state.value.copy(cidr = farmCidr, farmId = farm.id, farmName = farm.name)
                start(farmCidr, farm.id, farm.name)
            } else {
                start()
            }
        }
    }

    /**
     * Start a scan. [cidrOverride] targets specific ranges (e.g. a farm's subnets, comma-separated); when
     * [assignFarmId] is set, discovered miners are tagged to that farm.
     */
    fun start(cidrOverride: String? = null, assignFarmId: Long? = null, farmName: String? = null) {
        if (_state.value.running) return
        refreshNetwork()
        val target = cidrOverride?.trim()?.ifBlank { null } ?: _state.value.cidr
        val ranges = SubnetUtils.parseRanges(target)
        if (ranges !is SubnetUtils.Ranges.Ok) {
            _state.value = _state.value.copy(message = rangeProblem(ranges, onNetwork = _state.value.localIp != null))
            return
        }
        _state.value = _state.value.copy(cidr = target)
        runScan(ranges.hosts, assignFarmId, farmName)
    }

    /**
     * Scan a specific set of hosts (e.g. addresses discovered via mDNS) with the same
     * probe pipeline and result handling as a subnet scan.
     */
    fun startWithHosts(hosts: List<String>, sourceLabel: String = "mDNS") {
        if (_state.value.running) return
        if (hosts.isEmpty()) {
            _state.value = _state.value.copy(message = "$sourceLabel found no candidate hosts.")
            return
        }
        runScan(hosts, assignFarmId = null, farmName = null, sourceLabel = sourceLabel)
    }

    private fun runScan(
        hosts: List<String>,
        assignFarmId: Long?,
        farmName: String?,
        sourceLabel: String? = null,
    ) {
        _state.value = _state.value.copy(
            running = true, message = null, scanned = 0, total = hosts.size, found = 0,
            farmId = assignFarmId, farmName = farmName,
        )
        scanJob = scope.launch {
            scanner.scan(hosts).collect { event ->
                when (event) {
                    is ScanEvent.Progress ->
                        _state.value = _state.value.copy(scanned = event.scanned, total = event.total)
                    is ScanEvent.Found -> {
                        val result = repository.upsertDiscovered(
                            host = event.host,
                            port = 0,
                            adapterType = event.probe.adapterType,
                            identity = event.probe.identity,
                        )
                        val minerId = when (result) {
                            is AddMinerResult.Added -> result.minerId
                            is AddMinerResult.AlreadyKnown -> result.minerId
                            else -> null
                        }
                        if (assignFarmId != null && minerId != null) {
                            farmRepository.assignMiner(minerId, assignFarmId)
                        }
                        _state.value = _state.value.copy(found = _state.value.found + 1)
                    }
                    is ScanEvent.Finished -> {
                        val via = sourceLabel?.let { " via $it" } ?: ""
                        _state.value = _state.value.copy(
                            running = false,
                            message = "Found ${event.found} miner(s) across ${event.scanned} hosts$via.",
                            lastFinishedAtMs = System.currentTimeMillis(),
                        )
                        pollingEngine.pollAllOnce()
                    }
                }
            }
        }
    }

    /** Scan a specific farm's subnets and tag everything found to it. */
    fun scanFarm(farmId: Long) {
        scope.launch {
            val farm = farmRepository.byId(farmId) ?: return@launch
            val cidr = SubnetUtils.normalizeRanges(farm.subnetsCsv)
            if (cidr == null) {
                _state.value = _state.value.copy(message = "${farm.name} has no subnet set.")
                return@launch
            }
            start(cidr, farm.id, farm.name)
        }
    }

    fun stop() {
        scanJob?.cancel()
        scanJob = null
        if (_state.value.running) {
            _state.value = _state.value.copy(running = false, message = "Scan stopped.")
        }
    }

    fun restart() {
        val cidr = _state.value.cidr
        val farmId = _state.value.farmId
        val farmName = _state.value.farmName
        stop()
        start(cidr, farmId, farmName)
    }

    /** Change the target range; a running scan is left alone until the user restarts it. */
    fun setCidr(value: String) {
        _state.value = _state.value.copy(cidr = value.trim(), message = null)
    }
}

/** Status text for a range list that cannot be scanned (English, like the rest of this status line). */
private fun rangeProblem(ranges: SubnetUtils.Ranges, onNetwork: Boolean): String = when (ranges) {
    is SubnetUtils.Ranges.Invalid -> "\"${ranges.token}\" is not a private range — use e.g. 192.168.1.0/24."
    is SubnetUtils.Ranges.TooLarge ->
        "${ranges.token} is larger than /${SubnetUtils.DEFAULT_MAX_PREFIX} — narrow it first."
    is SubnetUtils.Ranges.TooManyHosts ->
        "${ranges.count} hosts in total — the limit per scan is ${SubnetUtils.MAX_TOTAL_HOSTS}."
    else ->
        if (onNetwork) "Enter a private CIDR like 192.168.1.0/24."
        else "Not on a Wi-Fi/LAN network — connect and try again."
}
