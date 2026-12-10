package hi3.hashkit.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import hi3.hashkit.domain.alerts.AlertThresholds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "settings")

enum class CardDensity { LARGE, MEDIUM, COMPACT, GRID }

/** Which make-tag action the Fleet table offers for labelling inventory. */
enum class InventoryTagType {
    QR, NFC, BOTH;
    val showQr: Boolean get() = this == QR || this == BOTH
    val showNfc: Boolean get() = this == NFC || this == BOTH

    companion object {
        fun fromName(name: String?): InventoryTagType =
            entries.firstOrNull { it.name == name } ?: BOTH
    }
}

/** Default URL the Hash rental "Rent" button opens; a blank setting resets to this. */
const val DEFAULT_HASH_RENTAL_URL = "https://hashpower.braiins.com"

data class AppSettings(
    val useFahrenheit: Boolean = false,
    val demoModeEnabled: Boolean = false,
    val pollIntervalMs: Long = 15_000,
    /** Background polling via WorkManager (>=15-minute Android minimum). */
    val backgroundMonitoringEnabled: Boolean = false,
    /** Electricity price per kWh in [currencyCode]; 0 disables cost estimates. */
    val electricityRatePerKwh: Double = 0.0,
    val currencyCode: String = "USD",
    /** Manually entered network difficulty for solo probability (no network fetch by default). */
    val networkDifficulty: Double = 0.0,
    /** Opt-in fetch of network difficulty from mempool.space (documented external request). */
    val difficultyAutoFetch: Boolean = false,
    /** Opt-in fetch of the BTC fiat price from mempool.space, for profitability estimates. */
    val btcPriceAutoFetch: Boolean = false,
    /** Last fetched/entered BTC price in [currencyCode]; 0 disables revenue estimates. */
    val btcPrice: Double = 0.0,
    /** Days of telemetry history to keep. */
    val retentionDays: Int = 30,
    /** User-defined extra scan subnets (CSV of CIDRs), e.g. remote Tailscale-routed LANs. */
    val extraSubnetsCsv: String = "",
    /** Honeypot/decoy IPs the app must never scan, add or poll (comma-separated IPv4). */
    val honeypotIgnoreIps: String = "",
    /** Automatically scan the local subnet on launch so miners appear before you open Add. */
    val autoScanOnStartup: Boolean = true,
    /** Opt-in check of AxeOS firmware releases on GitHub (one documented external request). */
    val firmwareUpdateCheck: Boolean = false,
    /** Always-on foreground service that runs the smart-plug over-temp cutoff even when closed. */
    val safetyServiceEnabled: Boolean = false,
    /** Auto-recover miners that stay offline: power-cycle a configured plug, else reboot. */
    val autoRecoverEnabled: Boolean = false,
    val autoRecoverAfterMin: Long = 15,
    /** Currently viewed farm/site; -1 means "All farms" (no filter). */
    val activeFarmId: Long = -1,
    /** Miner-card size on the dashboard. */
    val cardDensity: CardDensity = CardDensity.LARGE,
    /** Default inventory-tag method the Fleet table offers (QR, NFC, or both). */
    val inventoryTagType: InventoryTagType = InventoryTagType.BOTH,
    /** Show the "Exit Hi3 Hashkit?" confirmation when tapping the exit button. */
    val confirmBeforeExit: Boolean = true,
    /** One-time seed of the local PPLNS test pool into the address book. */
    val pplnsSeeded: Boolean = false,
    /** One-time seed of the well-known public pools (from the speed test) into the address book. */
    val publicPoolsSeeded: Boolean = false,
    /** URL the Hash rental "Rent" button opens — set to your Braiins referral link if you have one. */
    val hashRentalUrl: String = DEFAULT_HASH_RENTAL_URL,
    /** Dashboard block order as a CSV of DashboardCard names; blank = default order. */
    val dashboardCardOrder: String = "",
    /** Farm the dashboard is pinned to (hides the farm selector); -1 = not pinned. */
    val pinnedFarmId: Long = -1,
    /** Virtual rack size (NxN units) in the 3D fleet view, 2..8. */
    val fleet3dRackSize: Int = 4,
    /** Miner tile columns on the Flow view: 0 = classic single row, else 2..8 (NxN grid). */
    val flowGridCols: Int = 0,
    /** Whether a (Keystore-encrypted) passphrase for the Hashkit field-kit AP is stored. */
    val hashkitApPassphraseConfigured: Boolean = false,
    /** SAF tree URI weekly auto-backups are written to; blank = auto-backup off. */
    val autoBackupFolderUri: String = "",
    /** When the last auto-backup was written (epoch ms); 0 = never. */
    val autoBackupLastMs: Long = 0,
    /** Pool stats integration — OPT-IN; nothing is contacted while false. */
    val hi3PoolEnabled: Boolean = false,
    val hi3PoolBaseUrl: String = "https://pool.hi3.cc",
    /** Payout address / subaccount used as the read-only account key on the pool. */
    val hi3PoolPayoutAddress: String = "",
    /** Which pool the stats come from. */
    val poolType: hi3.hashkit.integrations.hi3.PoolType = hi3.hashkit.integrations.hi3.PoolType.HI3,
    /** Whether a (Keystore-encrypted) read-only pool API key / access token is stored. */
    val poolApiTokenConfigured: Boolean = false,
    /** Hi3 MMP integration — OPT-IN; nothing is contacted while false. */
    val mmpEnabled: Boolean = false,
    val mmpBaseUrl: String = "https://mmp.hi3.cc",
    /** Whether an (encrypted) MMP API key is stored; the key itself is never in this flow. */
    val mmpKeyConfigured: Boolean = false,
    /** TP-Link (Kasa) account e-mail for KLAP-protocol plugs (KP125M etc.); password is encrypted separately. */
    val kasaUsername: String = "",
    /** Whether an (encrypted) TP-Link account password is stored. */
    val kasaPasswordConfigured: Boolean = false,
    /** Show the solo-mining odds card on the dashboard. */
    val showSoloCard: Boolean = false,
    /** Show the profitability & energy card on the dashboard. */
    val showProfitCard: Boolean = false,
    /** Require device biometric/PIN to open the app. */
    val appLockEnabled: Boolean = false,
    /** Theme: SYSTEM, DARK, or LIGHT. */
    val themeMode: hi3.hashkit.ui.theme.ThemeMode = hi3.hashkit.ui.theme.ThemeMode.SYSTEM,
    /** Accent color scheme ("UI Theme"); default blue. */
    val themeColor: hi3.hashkit.ui.theme.ThemeColor = hi3.hashkit.ui.theme.ThemeColor.BLUE,
    /** Wall / TV mode tile+font size. */
    val wallSize: hi3.hashkit.ui.wall.WallSize = hi3.hashkit.ui.wall.WallSize.MEDIUM,
    /** Wall / TV mode fixed grid columns (0 = auto-wrap by tile width; 1–8 = that many across). */
    val wallColumns: Int = 0,
    /** Wall / TV mode: draw a last-1h hashrate sparkline on each tile. */
    val wallShowTrend: Boolean = true,
    /** Whether first-run onboarding has been completed. */
    val onboardingComplete: Boolean = false,
    val alertThresholds: AlertThresholds = AlertThresholds(),
    val alertsEnabled: Boolean = false,
    /** Push alerts to a user webhook (ntfy/Gotify/Telegram/generic) so they arrive when closed. */
    val webhookType: hi3.hashkit.data.alerts.WebhookType = hi3.hashkit.data.alerts.WebhookType.NONE,
    val webhookUrl: String = "",
    /** Whether a (Keystore-encrypted) Gotify/Telegram token is stored; the value never enters this flow. */
    val webhookTokenConfigured: Boolean = false,
    val webhookTarget: String = "",
    /** Quiet hours: suppress alert notifications (events are still recorded) in a daily window. */
    val quietHoursEnabled: Boolean = false,
    val quietStartMinute: Int = 22 * 60,
    val quietEndMinute: Int = 7 * 60,
    /** Daily digest: one summary notification of the last 24h of alerts, at [digestHour]. */
    val digestEnabled: Boolean = false,
    val digestHour: Int = 8,
    val lastDigestSentEpochMs: Long = 0,
    /** MQTT publish to a local broker (Home Assistant etc.) — OPT-IN; off by default. */
    val mqttEnabled: Boolean = false,
    val mqttHost: String = "",
    val mqttPort: Int = 1883,
    val mqttUsername: String = "",
    /** Whether an (encrypted) MQTT password is stored; the value itself never enters this flow. */
    val mqttPasswordConfigured: Boolean = false,
    val mqttBaseTopic: String = "hi3hashkit",
    /** Publish Home Assistant MQTT-discovery config so entities auto-appear. */
    val mqttHomeAssistantDiscovery: Boolean = true,
    /** Prometheus /metrics endpoint (Advanced feature) — OPT-IN; off by default. */
    val prometheusEnabled: Boolean = false,
    val prometheusPort: Int = 9184,
    /**
     * Whether an (encrypted) bearer token is set for the local web server. Scrapers/browsers
     * must then present it (`Authorization: Bearer` or `?token=`); the value itself is
     * Keystore-encrypted and never enters this flow.
     */
    val prometheusTokenConfigured: Boolean = false,
    /**
     * Solar-surplus mining (Advanced). Reads grid-export/surplus watts from a local Home
     * Assistant sensor over its REST API. The long-lived token is stored encrypted; only
     * [homeAssistantTokenConfigured] surfaces here.
     */
    val homeAssistantBaseUrl: String = "",
    val homeAssistantEntityId: String = "",
    val homeAssistantTokenConfigured: Boolean = false,
    /** Resume mining when surplus export ≥ this many watts (hysteresis high band). */
    val solarResumeWatts: Double = 500.0,
    /** Curtail when surplus export ≤ this many watts (hysteresis low band; ≤0 = importing). */
    val solarCurtailWatts: Double = 0.0,
    /**
     * Electricity-price curtailment (Advanced) via the Octopus Agile half-hourly feed (UK).
     * Region is the single tariff letter A–P; empty until configured.
     */
    val octopusRegion: String = "",
    /** Resume mining when price ≤ this many p/kWh (hysteresis low band). */
    val priceResumePence: Double = 15.0,
    /** Curtail when price ≥ this many p/kWh (hysteresis high band). */
    val priceCurtailPence: Double = 30.0,
    /**
     * Advanced-feature license gate. The stored unlock code (empty until entered).
     * [advancedUnlocked] is the derived flag features check. Defaults to unlocked so
     * nothing is locked in this release; a future build flips the default to false and
     * requires a valid code. See [hi3.hashkit.core.LicenseValidator].
     */
    val advancedUnlockCode: String = "",
    val advancedUnlocked: Boolean = true,
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        /**
         * Every key's backup type tag ("b","i","l","f","d","s"), filled as the keys below are
         * declared. [importFromBackup] only writes names that are registered here, and only
         * with their declared type — a restored file can neither add unknown keys nor change a
         * key's type (which would crash every later read of it).
         */
        val registry = LinkedHashMap<String, Char>()
        private fun bool(name: String) = booleanPreferencesKey(name).also { registry[name] = 'b' }
        private fun int(name: String) = intPreferencesKey(name).also { registry[name] = 'i' }
        private fun long(name: String) = longPreferencesKey(name).also { registry[name] = 'l' }
        private fun double(name: String) = doublePreferencesKey(name).also { registry[name] = 'd' }
        private fun string(name: String) = stringPreferencesKey(name).also { registry[name] = 's' }
        val useFahrenheit = bool("use_fahrenheit")
        val demoMode = bool("demo_mode")
        val pollIntervalMs = long("poll_interval_ms")
        val backgroundMonitoring = bool("background_monitoring")
        val electricityRate = double("electricity_rate")
        val currencyCode = string("currency_code")
        val networkDifficulty = double("network_difficulty")
        val difficultyAutoFetch = bool("difficulty_auto_fetch")
        val btcPriceAutoFetch = bool("btc_price_auto_fetch")
        val btcPrice = double("btc_price")
        val retentionDays = int("retention_days")
        val extraSubnets = string("extra_subnets")
        val honeypotIgnoreIps = string("honeypot_ignore_ips")
        val autoScanOnStartup = bool("auto_scan_on_startup")
        val firmwareUpdateCheck = bool("firmware_update_check")
        val safetyServiceEnabled = bool("safety_service_enabled")
        val autoRecoverEnabled = bool("auto_recover_enabled")
        val autoRecoverAfterMin = long("auto_recover_after_min")
        val activeFarmId = long("active_farm_id")
        val cardDensity = string("card_density")
        val inventoryTagType = string("inventory_tag_type")
        val confirmBeforeExit = bool("confirm_before_exit")
        val pplnsSeeded = bool("pplns_seeded")
        val publicPoolsSeeded = bool("public_pools_seeded")
        val hashRentalUrl = string("hash_rental_url")
        val dashboardCardOrder = string("dashboard_card_order")
        val pinnedFarmId = long("pinned_farm_id")
        val fleet3dRackSize = int("fleet3d_rack_size")
        val flowGridCols = int("flow_grid_cols")
        /** Legacy plaintext key; migrated into [hashkitApPassphraseEnc] on first launch. */
        val hashkitApPassphraseLegacy = string("hashkit_ap_passphrase")
        val hashkitApPassphraseEnc = string("hashkit_ap_passphrase_enc")
        val autoBackupFolderUri = string("auto_backup_folder_uri")
        val autoBackupLastMs = long("auto_backup_last_ms")
        val hi3PoolEnabled = bool("hi3_pool_enabled")
        val hi3PoolBaseUrl = string("hi3_pool_base_url")
        val hi3PoolPayoutAddress = string("hi3_pool_payout_address")
        val poolType = string("pool_type")
        /** Legacy plaintext key; migrated into [poolApiTokenEnc] on first launch. */
        val poolApiTokenLegacy = string("pool_api_token")
        val poolApiTokenEnc = string("pool_api_token_enc")
        val mmpEnabled = bool("mmp_enabled")
        val mmpBaseUrl = string("mmp_base_url")
        val mmpApiKeyEncrypted = string("mmp_api_key_encrypted")
        val kasaUsername = string("kasa_username")
        val kasaPasswordEnc = string("kasa_password_encrypted")
        val showSoloCard = bool("show_solo_card")
        val showProfitCard = bool("show_profit_card")
        val appLockEnabled = bool("app_lock_enabled")
        val themeMode = string("theme_mode")
        val themeColor = string("theme_color")
        val wallSize = string("wall_size")
        val wallColumns = int("wall_columns")
        val wallShowTrend = bool("wall_show_trend")
        val onboardingComplete = bool("onboarding_complete")
        val alertsEnabled = bool("alerts_enabled")
        val thHashBelowPct = double("th_hash_below_pct")
        val thChipTempC = double("th_chip_temp_c")
        val thVrTempC = double("th_vr_temp_c")
        val thRejectPct = double("th_reject_pct")
        val thCooldownMin = long("th_cooldown_min")
        val webhookType = string("webhook_type")
        val webhookUrl = string("webhook_url")
        /** Legacy plaintext key; migrated into [webhookTokenEnc] on first launch. */
        val webhookTokenLegacy = string("webhook_token")
        val webhookTokenEnc = string("webhook_token_enc")
        val webhookTarget = string("webhook_target")
        val quietHoursEnabled = bool("quiet_hours_enabled")
        val quietStartMinute = int("quiet_start_minute")
        val quietEndMinute = int("quiet_end_minute")
        val digestEnabled = bool("digest_enabled")
        val digestHour = int("digest_hour")
        val lastDigestSentEpochMs = long("last_digest_sent_ms")
        val mqttEnabled = bool("mqtt_enabled")
        val mqttHost = string("mqtt_host")
        val mqttPort = int("mqtt_port")
        val mqttUsername = string("mqtt_username")
        val mqttPasswordEnc = string("mqtt_password_enc")
        val mqttBaseTopic = string("mqtt_base_topic")
        val mqttHaDiscovery = bool("mqtt_ha_discovery")
        val prometheusEnabled = bool("prometheus_enabled")
        val prometheusPort = int("prometheus_port")
        /** Legacy plaintext key; migrated into [prometheusTokenEnc] on first launch. */
        val prometheusTokenLegacy = string("prometheus_token")
        val prometheusTokenEnc = string("prometheus_token_enc")
        val haBaseUrl = string("ha_base_url")
        val haEntityId = string("ha_entity_id")
        val haTokenEnc = string("ha_token_enc")
        val solarResumeWatts = double("solar_resume_watts")
        val solarCurtailWatts = double("solar_curtail_watts")
        val octopusRegion = string("octopus_region")
        val priceResumePence = double("price_resume_pence")
        val priceCurtailPence = double("price_curtail_pence")
        val advancedUnlockCode = string("advanced_unlock_code")
    }

    companion object {
        /**
         * While true, advanced features stay unlocked for everyone regardless of code —
         * the whole set ships free in this release. Flip to false in a future build to
         * require a valid unlock code (see [hi3.hashkit.core.LicenseValidator]).
         */
        const val ADVANCED_FEATURES_FREE = false
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p -> settingsFrom(p) }

    /** DataStore emits the same Preferences instance until a write, so the ~90-field
     *  AppSettings is rebuilt only when the snapshot actually changed — `current()` is
     *  called from the poll cycle and per-miner paths, where a rebuild per call adds up. */
    @Volatile
    private var lastBuild: Pair<androidx.datastore.preferences.core.Preferences, AppSettings>? = null

    private fun settingsFrom(p: androidx.datastore.preferences.core.Preferences): AppSettings {
        lastBuild?.let { if (it.first === p) return it.second }
        return buildSettings(p).also {
            lastBuild = p to it
            // Enforced from the first settings read on, so nothing that reads settings before
            // touching the network (scans, polls) can reach an ignored address.
            hi3.hashkit.discovery.HoneypotIgnoreList.apply(it.honeypotIgnoreIps)
        }
    }

    // One field per preference: inherently long, splitting it would only scatter the mapping.
    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun buildSettings(p: androidx.datastore.preferences.core.Preferences): AppSettings =
        AppSettings(
            useFahrenheit = p[Keys.useFahrenheit] ?: false,
            demoModeEnabled = p[Keys.demoMode] ?: false,
            pollIntervalMs = (p[Keys.pollIntervalMs] ?: 15_000).coerceIn(5_000, 86_400_000),
            backgroundMonitoringEnabled = p[Keys.backgroundMonitoring] ?: false,
            electricityRatePerKwh = p[Keys.electricityRate] ?: 0.0,
            currencyCode = p[Keys.currencyCode] ?: "USD",
            networkDifficulty = p[Keys.networkDifficulty] ?: 0.0,
            difficultyAutoFetch = p[Keys.difficultyAutoFetch] ?: false,
            btcPriceAutoFetch = p[Keys.btcPriceAutoFetch] ?: false,
            btcPrice = p[Keys.btcPrice] ?: 0.0,
            retentionDays = (p[Keys.retentionDays] ?: 30).coerceIn(1, 3650),
            extraSubnetsCsv = p[Keys.extraSubnets] ?: "",
            honeypotIgnoreIps = p[Keys.honeypotIgnoreIps] ?: "",
            autoScanOnStartup = p[Keys.autoScanOnStartup] ?: true,
            firmwareUpdateCheck = p[Keys.firmwareUpdateCheck] ?: false,
            safetyServiceEnabled = p[Keys.safetyServiceEnabled] ?: false,
            autoRecoverEnabled = p[Keys.autoRecoverEnabled] ?: false,
            autoRecoverAfterMin = (p[Keys.autoRecoverAfterMin] ?: 15L).coerceIn(2, 1440),
            activeFarmId = p[Keys.activeFarmId] ?: -1,
            cardDensity = runCatching { CardDensity.valueOf(p[Keys.cardDensity] ?: "LARGE") }
                .getOrDefault(CardDensity.LARGE),
            inventoryTagType = InventoryTagType.fromName(p[Keys.inventoryTagType]),
            confirmBeforeExit = p[Keys.confirmBeforeExit] ?: true,
            pplnsSeeded = p[Keys.pplnsSeeded] ?: false,
            publicPoolsSeeded = p[Keys.publicPoolsSeeded] ?: false,
            hashRentalUrl = p[Keys.hashRentalUrl]?.takeIf { it.isNotBlank() } ?: DEFAULT_HASH_RENTAL_URL,
            dashboardCardOrder = p[Keys.dashboardCardOrder] ?: "",
            pinnedFarmId = p[Keys.pinnedFarmId] ?: -1,
            fleet3dRackSize = p[Keys.fleet3dRackSize] ?: 4,
            flowGridCols = p[Keys.flowGridCols] ?: 0,
            hashkitApPassphraseConfigured =
                !p[Keys.hashkitApPassphraseEnc].isNullOrBlank() || !p[Keys.hashkitApPassphraseLegacy].isNullOrBlank(),
            autoBackupFolderUri = p[Keys.autoBackupFolderUri] ?: "",
            autoBackupLastMs = p[Keys.autoBackupLastMs] ?: 0,
            hi3PoolEnabled = p[Keys.hi3PoolEnabled] ?: false,
            hi3PoolBaseUrl = p[Keys.hi3PoolBaseUrl] ?: "https://pool.hi3.cc",
            hi3PoolPayoutAddress = p[Keys.hi3PoolPayoutAddress] ?: "",
            poolType = hi3.hashkit.integrations.hi3.PoolType.fromName(p[Keys.poolType]),
            poolApiTokenConfigured =
                !p[Keys.poolApiTokenEnc].isNullOrBlank() || !p[Keys.poolApiTokenLegacy].isNullOrBlank(),
            mmpEnabled = p[Keys.mmpEnabled] ?: false,
            mmpBaseUrl = p[Keys.mmpBaseUrl] ?: "https://mmp.hi3.cc",
            mmpKeyConfigured = !p[Keys.mmpApiKeyEncrypted].isNullOrBlank(),
            kasaUsername = p[Keys.kasaUsername] ?: "",
            kasaPasswordConfigured = !p[Keys.kasaPasswordEnc].isNullOrBlank(),
            showSoloCard = p[Keys.showSoloCard] ?: false,
            showProfitCard = p[Keys.showProfitCard] ?: false,
            appLockEnabled = p[Keys.appLockEnabled] ?: false,
            themeMode = runCatching {
                hi3.hashkit.ui.theme.ThemeMode.valueOf(p[Keys.themeMode] ?: "SYSTEM")
            }.getOrDefault(hi3.hashkit.ui.theme.ThemeMode.SYSTEM),
            themeColor = hi3.hashkit.ui.theme.ThemeColor.fromName(p[Keys.themeColor]),
            wallSize = hi3.hashkit.ui.wall.WallSize.fromName(p[Keys.wallSize]),
            wallColumns = (p[Keys.wallColumns] ?: 0).coerceIn(0, 8),
            wallShowTrend = p[Keys.wallShowTrend] ?: true,
            onboardingComplete = p[Keys.onboardingComplete] ?: false,
            alertsEnabled = p[Keys.alertsEnabled] ?: false,
            alertThresholds = AlertThresholds(
                hashrateBelowPercent = p[Keys.thHashBelowPct] ?: 80.0,
                chipTempC = p[Keys.thChipTempC] ?: 70.0,
                vrTempC = p[Keys.thVrTempC] ?: 90.0,
                rejectRatePercent = p[Keys.thRejectPct] ?: 3.0,
                cooldownMs = ((p[Keys.thCooldownMin] ?: 30L).coerceIn(1, 1440)) * 60_000,
            ),
            webhookType = hi3.hashkit.data.alerts.WebhookType.fromName(p[Keys.webhookType]),
            webhookUrl = p[Keys.webhookUrl] ?: "",
            webhookTokenConfigured =
                !p[Keys.webhookTokenEnc].isNullOrBlank() || !p[Keys.webhookTokenLegacy].isNullOrBlank(),
            webhookTarget = p[Keys.webhookTarget] ?: "",
            quietHoursEnabled = p[Keys.quietHoursEnabled] ?: false,
            quietStartMinute = (p[Keys.quietStartMinute] ?: 22 * 60).coerceIn(0, 1439),
            quietEndMinute = (p[Keys.quietEndMinute] ?: 7 * 60).coerceIn(0, 1439),
            digestEnabled = p[Keys.digestEnabled] ?: false,
            digestHour = (p[Keys.digestHour] ?: 8).coerceIn(0, 23),
            lastDigestSentEpochMs = p[Keys.lastDigestSentEpochMs] ?: 0,
            mqttEnabled = p[Keys.mqttEnabled] ?: false,
            mqttHost = p[Keys.mqttHost] ?: "",
            mqttPort = (p[Keys.mqttPort] ?: 1883).coerceIn(1, 65535),
            mqttUsername = p[Keys.mqttUsername] ?: "",
            mqttPasswordConfigured = !p[Keys.mqttPasswordEnc].isNullOrBlank(),
            mqttBaseTopic = (p[Keys.mqttBaseTopic] ?: "hi3hashkit").ifBlank { "hi3hashkit" },
            mqttHomeAssistantDiscovery = p[Keys.mqttHaDiscovery] ?: true,
            prometheusEnabled = p[Keys.prometheusEnabled] ?: false,
            prometheusPort = (p[Keys.prometheusPort] ?: 9184).coerceIn(1024, 65535),
            prometheusTokenConfigured =
                !p[Keys.prometheusTokenEnc].isNullOrBlank() || !p[Keys.prometheusTokenLegacy].isNullOrBlank(),
            homeAssistantBaseUrl = p[Keys.haBaseUrl] ?: "",
            homeAssistantEntityId = p[Keys.haEntityId] ?: "",
            homeAssistantTokenConfigured = !p[Keys.haTokenEnc].isNullOrBlank(),
            solarResumeWatts = p[Keys.solarResumeWatts] ?: 500.0,
            solarCurtailWatts = p[Keys.solarCurtailWatts] ?: 0.0,
            octopusRegion = p[Keys.octopusRegion] ?: "",
            priceResumePence = p[Keys.priceResumePence] ?: 15.0,
            priceCurtailPence = p[Keys.priceCurtailPence] ?: 30.0,
            advancedUnlockCode = p[Keys.advancedUnlockCode] ?: "",
            advancedUnlocked = ADVANCED_FEATURES_FREE ||
                hi3.hashkit.core.LicenseValidator.isValid(p[Keys.advancedUnlockCode]),
        )

    suspend fun current(): AppSettings = settings.first()

    suspend fun setUseFahrenheit(value: Boolean) = edit { it[Keys.useFahrenheit] = value }
    suspend fun setDemoMode(value: Boolean) = edit { it[Keys.demoMode] = value }
    suspend fun setPollIntervalMs(value: Long) =
        edit { it[Keys.pollIntervalMs] = value.coerceIn(POLL_INTERVAL_MIN_MS, POLL_INTERVAL_MAX_MS) }
    suspend fun setBackgroundMonitoring(value: Boolean) = edit { it[Keys.backgroundMonitoring] = value }
    suspend fun setElectricityRate(value: Double) = edit { it[Keys.electricityRate] = value }
    suspend fun setCurrencyCode(value: String) =
        edit { it[Keys.currencyCode] = value.trim().uppercase().take(CURRENCY_CODE_MAX).ifBlank { "USD" } }
    suspend fun setNetworkDifficulty(value: Double) = edit { it[Keys.networkDifficulty] = value }
    suspend fun setDifficultyAutoFetch(value: Boolean) = edit { it[Keys.difficultyAutoFetch] = value }
    suspend fun setBtcPriceAutoFetch(value: Boolean) = edit { it[Keys.btcPriceAutoFetch] = value }
    suspend fun setBtcPrice(value: Double) = edit { it[Keys.btcPrice] = value }
    suspend fun setRetentionDays(value: Int) = edit { it[Keys.retentionDays] = value }
    suspend fun setExtraSubnets(value: String) = edit { it[Keys.extraSubnets] = value }
    suspend fun setHoneypotIgnoreIps(value: String) = edit { it[Keys.honeypotIgnoreIps] = value }
    suspend fun setAutoScanOnStartup(value: Boolean) = edit { it[Keys.autoScanOnStartup] = value }
    suspend fun setFirmwareUpdateCheck(value: Boolean) = edit { it[Keys.firmwareUpdateCheck] = value }
    suspend fun setSafetyServiceEnabled(value: Boolean) = edit { it[Keys.safetyServiceEnabled] = value }
    suspend fun setAutoRecoverEnabled(value: Boolean) = edit { it[Keys.autoRecoverEnabled] = value }
    suspend fun setAutoRecoverAfterMin(value: Long) = edit { it[Keys.autoRecoverAfterMin] = value }
    suspend fun setActiveFarmId(value: Long) = edit { it[Keys.activeFarmId] = value }
    suspend fun setCardDensity(value: CardDensity) = edit { it[Keys.cardDensity] = value.name }
    suspend fun setInventoryTagType(value: InventoryTagType) = edit { it[Keys.inventoryTagType] = value.name }
    suspend fun setHashRentalUrl(value: String) = edit { it[Keys.hashRentalUrl] = value.trim() }
    suspend fun setDashboardCardOrder(value: String) = edit { it[Keys.dashboardCardOrder] = value.trim() }
    suspend fun setPinnedFarmId(value: Long) = edit { it[Keys.pinnedFarmId] = value }
    suspend fun setFleet3dRackSize(value: Int) = edit { it[Keys.fleet3dRackSize] = value.coerceIn(2, 8) }
    suspend fun setFlowGridCols(value: Int) =
        edit { it[Keys.flowGridCols] = if (value == 0) 0 else value.coerceIn(2, 8) }
    /** Store the Hashkit AP passphrase encrypted with the Android Keystore; blank clears it. */
    suspend fun setHashkitApPassphrase(value: String) = edit {
        it[Keys.hashkitApPassphraseEnc] = encryptOrBlank(value)
        it.remove(Keys.hashkitApPassphraseLegacy)
    }

    /** Decrypt the Hashkit AP passphrase on demand (the Wi-Fi join UI needs the plaintext). */
    suspend fun hashkitApPassphrase(): String? =
        readSecret(Keys.hashkitApPassphraseEnc, Keys.hashkitApPassphraseLegacy)
    suspend fun setAutoBackupFolderUri(value: String) = edit { it[Keys.autoBackupFolderUri] = value.trim() }
    suspend fun setAutoBackupLastMs(value: Long) = edit { it[Keys.autoBackupLastMs] = value }
    suspend fun setConfirmBeforeExit(value: Boolean) = edit { it[Keys.confirmBeforeExit] = value }
    suspend fun setPplnsSeeded(value: Boolean) = edit { it[Keys.pplnsSeeded] = value }
    suspend fun setPublicPoolsSeeded(value: Boolean) = edit { it[Keys.publicPoolsSeeded] = value }
    suspend fun setHi3PoolEnabled(value: Boolean) = edit { it[Keys.hi3PoolEnabled] = value }
    suspend fun setHi3PoolBaseUrl(value: String) = edit { it[Keys.hi3PoolBaseUrl] = value.trim() }
    suspend fun setHi3PoolPayoutAddress(value: String) = edit { it[Keys.hi3PoolPayoutAddress] = value.trim() }
    suspend fun setPoolType(value: hi3.hashkit.integrations.hi3.PoolType) = edit { it[Keys.poolType] = value.name }
    /** Store the pool API key / access token encrypted with the Android Keystore; blank clears it. */
    suspend fun setPoolApiToken(value: String) = edit {
        it[Keys.poolApiTokenEnc] = encryptOrBlank(value)
        it.remove(Keys.poolApiTokenLegacy)
    }

    /** Decrypt the pool token on demand; never surfaced through the settings flow. */
    suspend fun poolApiToken(): String? = readSecret(Keys.poolApiTokenEnc, Keys.poolApiTokenLegacy)
    suspend fun setMmpEnabled(value: Boolean) = edit { it[Keys.mmpEnabled] = value }
    suspend fun setMmpBaseUrl(value: String) = edit { it[Keys.mmpBaseUrl] = value.trim() }
    suspend fun setShowSoloCard(value: Boolean) = edit { it[Keys.showSoloCard] = value }
    suspend fun setShowProfitCard(value: Boolean) = edit { it[Keys.showProfitCard] = value }
    suspend fun setAppLockEnabled(value: Boolean) = edit { it[Keys.appLockEnabled] = value }
    suspend fun setThemeMode(value: hi3.hashkit.ui.theme.ThemeMode) = edit { it[Keys.themeMode] = value.name }
    suspend fun setThemeColor(value: hi3.hashkit.ui.theme.ThemeColor) = edit { it[Keys.themeColor] = value.name }
    suspend fun setWallSize(value: hi3.hashkit.ui.wall.WallSize) = edit { it[Keys.wallSize] = value.name }
    suspend fun setWallColumns(value: Int) = edit { it[Keys.wallColumns] = value.coerceIn(0, 8) }
    suspend fun setWallShowTrend(value: Boolean) = edit { it[Keys.wallShowTrend] = value }
    suspend fun setOnboardingComplete(value: Boolean) = edit { it[Keys.onboardingComplete] = value }

    /** Store the MMP API key encrypted with the Android Keystore; blank clears it. */
    suspend fun setMmpApiKey(plaintext: String) = edit {
        val trimmed = plaintext.trim()
        it[Keys.mmpApiKeyEncrypted] =
            if (trimmed.isEmpty()) "" else hi3.hashkit.core.KeystoreCrypto.encrypt(trimmed)
    }

    /** Decrypt the MMP API key on demand; never surfaced through the settings flow. */
    suspend fun mmpApiKey(): String? =
        context.dataStore.data.first()[Keys.mmpApiKeyEncrypted]
            ?.takeIf { it.isNotBlank() }
            ?.let { hi3.hashkit.core.KeystoreCrypto.decrypt(it) }

    /** TP-Link (Kasa) account e-mail used for the local KLAP login on newer Kasa plugs. */
    suspend fun setKasaUsername(value: String) = edit { it[Keys.kasaUsername] = value.trim() }

    /** Store the TP-Link account password encrypted with the Android Keystore; blank clears it. */
    suspend fun setKasaPassword(plaintext: String) = edit {
        val trimmed = plaintext.trim()
        it[Keys.kasaPasswordEnc] =
            if (trimmed.isEmpty()) "" else hi3.hashkit.core.KeystoreCrypto.encrypt(trimmed)
    }

    /** Decrypted TP-Link credentials for the plug client, or null when not configured. */
    suspend fun kasaCredentials(): hi3.hashkit.integrations.plug.KasaCredentials? {
        val p = context.dataStore.data.first()
        val user = p[Keys.kasaUsername]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val pw = p[Keys.kasaPasswordEnc]?.takeIf { it.isNotBlank() }
            ?.let { runCatching { hi3.hashkit.core.KeystoreCrypto.decrypt(it) }.getOrNull() } ?: return null
        return hi3.hashkit.integrations.plug.KasaCredentials(user, pw)
    }
    suspend fun setAlertsEnabled(value: Boolean) = edit { it[Keys.alertsEnabled] = value }
    suspend fun setHashrateBelowPercent(value: Double) = edit { it[Keys.thHashBelowPct] = value }
    suspend fun setChipTempThreshold(value: Double) = edit { it[Keys.thChipTempC] = value }
    suspend fun setVrTempThreshold(value: Double) = edit { it[Keys.thVrTempC] = value }
    suspend fun setRejectRateThreshold(value: Double) = edit { it[Keys.thRejectPct] = value }
    suspend fun setCooldownMinutes(value: Long) = edit { it[Keys.thCooldownMin] = value }
    suspend fun setWebhookType(value: hi3.hashkit.data.alerts.WebhookType) = edit { it[Keys.webhookType] = value.name }
    suspend fun setWebhookUrl(value: String) = edit { it[Keys.webhookUrl] = value.trim() }
    /** Store the Gotify/Telegram token encrypted with the Android Keystore; blank clears it. */
    suspend fun setWebhookToken(value: String) = edit {
        it[Keys.webhookTokenEnc] = encryptOrBlank(value)
        it.remove(Keys.webhookTokenLegacy)
    }

    /** Decrypt the webhook token on demand; never surfaced through the settings flow. */
    suspend fun webhookToken(): String? = readSecret(Keys.webhookTokenEnc, Keys.webhookTokenLegacy)
    suspend fun setWebhookTarget(value: String) = edit { it[Keys.webhookTarget] = value.trim() }

    /** Store the advanced-feature unlock code (validated on read into [AppSettings.advancedUnlocked]). */
    suspend fun setAdvancedUnlockCode(value: String) = edit { it[Keys.advancedUnlockCode] = value.trim() }
    suspend fun setQuietHoursEnabled(value: Boolean) = edit { it[Keys.quietHoursEnabled] = value }
    suspend fun setQuietStartMinute(value: Int) = edit { it[Keys.quietStartMinute] = value.coerceIn(0, 1439) }
    suspend fun setQuietEndMinute(value: Int) = edit { it[Keys.quietEndMinute] = value.coerceIn(0, 1439) }
    suspend fun setDigestEnabled(value: Boolean) = edit { it[Keys.digestEnabled] = value }
    suspend fun setDigestHour(value: Int) = edit { it[Keys.digestHour] = value.coerceIn(0, 23) }
    suspend fun setLastDigestSent(value: Long) = edit { it[Keys.lastDigestSentEpochMs] = value }
    suspend fun setMqttEnabled(value: Boolean) = edit { it[Keys.mqttEnabled] = value }
    suspend fun setMqttHost(value: String) = edit { it[Keys.mqttHost] = value.trim() }
    suspend fun setMqttPort(value: Int) = edit { it[Keys.mqttPort] = value.coerceIn(1, 65535) }
    suspend fun setMqttUsername(value: String) = edit { it[Keys.mqttUsername] = value.trim() }
    suspend fun setMqttBaseTopic(value: String) = edit { it[Keys.mqttBaseTopic] = value.trim().ifBlank { "hi3hashkit" } }
    suspend fun setMqttHaDiscovery(value: Boolean) = edit { it[Keys.mqttHaDiscovery] = value }
    suspend fun setPrometheusEnabled(value: Boolean) = edit { it[Keys.prometheusEnabled] = value }
    suspend fun setPrometheusPort(value: Int) = edit { it[Keys.prometheusPort] = value.coerceIn(1024, 65535) }
    /** Store the local web server's bearer token encrypted with the Android Keystore; blank clears it. */
    suspend fun setPrometheusToken(value: String) = edit {
        it[Keys.prometheusTokenEnc] = encryptOrBlank(value)
        it.remove(Keys.prometheusTokenLegacy)
    }

    /** Decrypt the web-server token on demand (the server compares it per request). */
    suspend fun prometheusToken(): String? = readSecret(Keys.prometheusTokenEnc, Keys.prometheusTokenLegacy)

    // Solar-surplus / Home Assistant
    suspend fun setHomeAssistantBaseUrl(value: String) = edit { it[Keys.haBaseUrl] = value.trim() }
    suspend fun setHomeAssistantEntityId(value: String) = edit { it[Keys.haEntityId] = value.trim() }
    suspend fun setSolarResumeWatts(value: Double) = edit { it[Keys.solarResumeWatts] = value }
    suspend fun setSolarCurtailWatts(value: Double) = edit { it[Keys.solarCurtailWatts] = value }

    /** Store the Home Assistant long-lived token encrypted with the Android Keystore; blank clears it. */
    suspend fun setHomeAssistantToken(plaintext: String) = edit {
        val trimmed = plaintext.trim()
        it[Keys.haTokenEnc] =
            if (trimmed.isEmpty()) "" else hi3.hashkit.core.KeystoreCrypto.encrypt(trimmed)
    }

    /** Decrypt the Home Assistant token on demand; never surfaced through the settings flow. */
    suspend fun homeAssistantToken(): String? =
        context.dataStore.data.first()[Keys.haTokenEnc]
            ?.takeIf { it.isNotBlank() }
            ?.let { hi3.hashkit.core.KeystoreCrypto.decrypt(it) }

    // Electricity-price curtailment / Octopus Agile
    suspend fun setOctopusRegion(value: String) = edit { it[Keys.octopusRegion] = value.trim().uppercase() }
    suspend fun setPriceResumePence(value: Double) = edit { it[Keys.priceResumePence] = value }
    suspend fun setPriceCurtailPence(value: Double) = edit { it[Keys.priceCurtailPence] = value }

    /** Store the MQTT password encrypted with the Android Keystore; blank clears it. */
    suspend fun setMqttPassword(plaintext: String) = edit {
        val trimmed = plaintext.trim()
        it[Keys.mqttPasswordEnc] =
            if (trimmed.isEmpty()) "" else hi3.hashkit.core.KeystoreCrypto.encrypt(trimmed)
    }

    /** Decrypt the MQTT password on demand; never surfaced through the settings flow. */
    suspend fun mqttPassword(): String? =
        context.dataStore.data.first()[Keys.mqttPasswordEnc]
            ?.takeIf { it.isNotBlank() }
            ?.let { hi3.hashkit.core.KeystoreCrypto.decrypt(it) }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    // ------------------------------------------------------------- secrets ----

    private fun encryptOrBlank(plaintext: String): String {
        val trimmed = plaintext.trim()
        return if (trimmed.isEmpty()) "" else hi3.hashkit.core.KeystoreCrypto.encrypt(trimmed)
    }

    /**
     * The decrypted secret under [enc], falling back to a not-yet-migrated plaintext [legacy]
     * value (see [migrateLegacyPlaintextSecrets]). Null when neither is set or the blob is unreadable.
     */
    private suspend fun readSecret(
        enc: androidx.datastore.preferences.core.Preferences.Key<String>,
        legacy: androidx.datastore.preferences.core.Preferences.Key<String>,
    ): String? {
        val p = context.dataStore.data.first()
        p[enc]?.takeIf { it.isNotBlank() }?.let { blob ->
            return runCatching { hi3.hashkit.core.KeystoreCrypto.decrypt(blob) }.getOrNull()
        }
        return p[legacy]?.trim()?.takeIf { it.isNotEmpty() }
    }

    /**
     * One-time upgrade for installs that stored the webhook token, pool token or Hashkit AP
     * passphrase as plaintext DataStore strings (≤0.82.x): re-encrypt each into its `*_enc`
     * key with the Android Keystore and delete the plaintext. Safe to call on every launch.
     */
    suspend fun migrateLegacyPlaintextSecrets() {
        val pairs = listOf(
            Keys.webhookTokenLegacy to Keys.webhookTokenEnc,
            Keys.poolApiTokenLegacy to Keys.poolApiTokenEnc,
            Keys.hashkitApPassphraseLegacy to Keys.hashkitApPassphraseEnc,
            Keys.prometheusTokenLegacy to Keys.prometheusTokenEnc,
        )
        val current = context.dataStore.data.first()
        if (pairs.none { (legacy, _) -> !current[legacy].isNullOrBlank() }) return
        edit { p ->
            for ((legacy, enc) in pairs) {
                val plain = p[legacy]?.trim().orEmpty()
                if (plain.isEmpty()) continue
                if (p[enc].isNullOrBlank()) {
                    runCatching { hi3.hashkit.core.KeystoreCrypto.encrypt(plain) }
                        .onSuccess { blob -> p[enc] = blob }
                        .onFailure { return@edit } // Keystore unavailable right now; retry next launch
                }
                p.remove(legacy)
            }
        }
    }

    // ------------------------------------------------------------- config backup ----

    /**
     * Every stored setting as a type-tagged string ("b:", "i:", "l:", "f:", "d:", "s:"),
     * for the config backup. Credentials of any kind are excluded by [BackupKeyPolicy]
     * (Keystore blobs are device-bound; nothing else secret is stored); activeFarmId is a
     * database row id that wouldn't survive a restore.
     */
    suspend fun exportForBackup(): Map<String, String> =
        context.dataStore.data.first().asMap().entries
            .filter { (k, _) -> !BackupKeyPolicy.isExcluded(k.name) }
            .mapNotNull { (k, v) ->
                val tagged = when (v) {
                    is Boolean -> "b:$v"
                    is Int -> "i:$v"
                    is Long -> "l:$v"
                    is Float -> "f:$v"
                    is Double -> "d:$v"
                    // URLs may carry user:pass@ or ?token= — strip those before they leave the device.
                    is String -> "s:" + if (k.name in BackupKeyPolicy.urlKeys) BackupKeyPolicy.sanitizeUrl(v) else v
                    else -> null // Set<String> etc. — not used by this app's settings
                }
                tagged?.let { k.name to it }
            }.toMap()

    /**
     * Write settings captured by [exportForBackup] back. The file is untrusted input:
     *  - only keys declared in [Keys] are written, each strictly as its declared type
     *    (an unknown name or a type mismatch is dropped, not stored);
     *  - credentials are never read from a backup ([BackupKeyPolicy.isExcluded]);
     *  - an integration's endpoint (MMP / pool / webhook / HA / MQTT host) is **not** changed
     *    while a credential for that integration is already stored on this device — otherwise
     *    a tampered backup could point the stored token at an attacker's server.
     *
     * Returns human-readable notes about endpoint changes that were applied or held back, so
     * the restore summary can show them.
     */
    suspend fun importFromBackup(entries: Map<String, String>): List<String> {
        val notes = mutableListOf<String>()
        val before = context.dataStore.data.first()
        edit { p ->
            for ((name, tagged) in entries) {
                val (tag, value) = vetBackupEntry(name, tagged, before, notes) ?: continue
                writeTyped(p, name, tag, value)
            }
        }
        return notes
    }

    /** One backup entry → (declared type tag, decoded value), or null when it must not be written. */
    private fun vetBackupEntry(
        name: String,
        tagged: String,
        before: Preferences,
        notes: MutableList<String>,
    ): Pair<Char, Any>? {
        val expected = Keys.registry[name]?.takeUnless { BackupKeyPolicy.isExcluded(name) } ?: return null
        val decoded = BackupKeyPolicy.decodeTagged(tagged, expected) ?: return null
        val guard = BackupKeyPolicy.endpointGuard[name]
        if (guard != null && !endpointChangeAllowed(guard, name, decoded, before, notes)) return null
        return expected to decoded
    }

    /** False when the backup would change an endpoint whose credential is already stored here. */
    private fun endpointChangeAllowed(
        guard: BackupKeyPolicy.EndpointGuard,
        name: String,
        decoded: Any,
        before: Preferences,
        notes: MutableList<String>,
    ): Boolean {
        val current = before.asMap().entries.firstOrNull { it.key.name == name }?.value
        if (decoded == current) return true
        val secretStored = guard.secretKeys.any { !before[stringPreferencesKey(it)].isNullOrBlank() }
        if (secretStored) {
            notes += "${guard.label} endpoint kept as configured on this device (backup wanted $decoded)"
            return false
        }
        notes += "${guard.label} endpoint set from backup: $decoded"
        return true
    }

    @Suppress("UNCHECKED_CAST")
    private fun writeTyped(p: MutablePreferences, name: String, tag: Char, value: Any) {
        when (tag) {
            'b' -> p[booleanPreferencesKey(name)] = value as Boolean
            'i' -> p[intPreferencesKey(name)] = value as Int
            'l' -> p[longPreferencesKey(name)] = value as Long
            'f' -> p[androidx.datastore.preferences.core.floatPreferencesKey(name)] = value as Float
            'd' -> p[doublePreferencesKey(name)] = value as Double
            's' -> p[stringPreferencesKey(name)] = value as String
        }
    }

}

const val POLL_INTERVAL_MIN_MS = 5_000L
const val POLL_INTERVAL_MAX_MS = 86_400_000L
private const val CURRENCY_CODE_MAX = 6

