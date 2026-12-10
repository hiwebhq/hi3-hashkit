# Changelog

## 0.87.0

- **The dashboard says when a farm is hiding miners.** With a farm selected (or pinned as the
  default), miners in other farms or in none are left off the dashboard, which looked like they
  had vanished. A line now reads "Not shown: N (not in <farm>)" with **Show all**, which lifts
  the filter until you tap **Back to <farm>** or pick a farm; the saved farm choice is untouched.

## 0.86.0

- **Magicminer support (monitoring).** Magicminer machines (verified live on an HQ01, 30× BM1370,
  firmware v1.0.1) are found by scans and manual add and show hashrate, power, efficiency, chip
  temperature, fans, shares, best difficulty, uptime and the active pool. Read-only: the
  device's restart/pause/settings endpoints are not used until they are verified.

## 0.85.0

- **Settings is easier to navigate.** The app update is pinned at the top, every other section
  is collapsed to one row and opens on tap, sections are grouped (General, Fleet & Scanning,
  Alerts & Notifications, Integrations, App & Data), and a search box finds a setting by name.
  Sections with an on/off switch show their state while closed.
- **Scan several networks at once.** Add miners, the Network scan screen and farms accept
  comma-separated ranges (e.g. `10.0.0.0/24, 10.0.1.0/24`); a farm with several subnets now has
  all of them scanned, not just the first. Saved subnets are toggle chips. A bare address ending
  in `.0` means its /24, any other bare address one host. Each range is still capped at /22 and
  one scan at 4,096 hosts.
- **Honeypot ignore list** (Settings → Fleet & Scanning). Decoy addresses listed there are never
  scanned, added (manually or by mDNS) or polled: the list is enforced in the host validator and
  in the HTTP client before a socket is opened, and is loaded at app start.

## 0.84.2

- Version bump only; no functional changes since 0.84.1.

## 0.84.1

Build-toolchain security update. No app code changes; the APK behaves identically to 0.84.0.

- **Patched the Android Gradle Plugin's vulnerable build-time libraries.** Dependabot flagged
  eight CVEs (BouncyCastle, Guava, jose4j, JDOM, Commons Lang, HttpClient) that AGP 9.4/9.5
  pull onto the build classpath and into the lint tool. None of them ships in the app, but the
  build now pins the fixed releases (`gradle/libs.versions.toml`, `build.gradle.kts`) so the
  build machine and CI runner no longer load them. Release signing verified with apksigner.

## 0.84.0

Security hardening release (independent audit, 2026-11-07). No new features.

- **Backup restore is now treated as untrusted input.** Only settings the app declares are
  written, each strictly as its declared type (a crafted file can no longer crash-loop the app
  or inject unknown keys). An integration's endpoint (MMP / pool / webhook / Home Assistant /
  MQTT host) is left unchanged by a restore while a credential for it is already stored on the
  device, so a tampered backup can't point a stored token at someone else's server; the restore
  summary lists any endpoint it did or didn't change. Restored schedules and rules arrive
  **disabled** for review (a restored schedule has no per-miner targets, so it would otherwise
  act on the whole fleet on the next poll), and unknown schedule actions are dropped.
- **Network boundary enforced on the connected socket.** Every cleartext (`http://`, `ws://`)
  request is re-checked against the address OkHttp actually connected to and aborted before
  any bytes are sent if it isn't private/Tailscale — closing the DNS-rebinding / split-answer
  gap for hostname targets. Hostnames must now resolve *only* to allowed addresses. Raw TCP
  clients (CGMiner API, MQTT, legacy Kasa) connect to the vetted address, not the name. The
  shared HTTP client no longer follows redirects (the GitHub downloaders keep following
  https→https). As a consequence a public webhook or plug-webhook URL must be HTTPS.
- **Stratum probes (Flow latency, Pool speed test)** only touch stratum-plausible ports
  (443 or ≥1024), connect to the resolved address, and cap the reply line at 4 KiB — a
  compromised miner's `stratumURL` can no longer aim the phone at SSH/SMTP/printers or feed it
  an endless line.
- **Local web dashboard / `/metrics`:** binds by *transport* (Wi-Fi, Ethernet, Tailscale VPN —
  never a cellular CGNAT address or an unknown 100.64/10 interface), answers only to its own
  bound IP in the `Host` header (DNS-rebinding guard, HTTP 421), enforces a 5 s deadline for
  the whole request head and a bounded work queue. The scrape token is now stored
  Keystore-encrypted with a write-only Settings field (existing tokens migrate on launch).
- **App lock:** applied on the first Activity of every process (previously skipped when
  Android restored the task with saved state after killing the backgrounded app); relock
  timer uses the monotonic clock so winding the wall clock back can't defeat it.
- **Backups:** `user:pass@` and `?token=`-style credentials are stripped from exported webhook
  and plug URLs; the encrypted-backup PBKDF2 iteration count read from a file is clamped
  (100k–2M).
- **Updates:** when GitHub publishes an asset `digest`, the APK and firmware images must match
  it (in addition to size + APK signer checks); firmware download is capped at the manifest
  size or 16 MiB; APK at the manifest size or 64 MiB.
- **Raw firmware responses** are redacted (SSID, passwords, tokens, workers) *before* they are
  written to the 1-hour raw-response table, not only on display; miner log lines now also
  redact Wi-Fi SSIDs and passwords (previously only wallets).
- **Alert notifications:** the Reboot quick-action requires device unlock (API 31+) and alert
  content is hidden on the lock screen.
- **Misc:** IP-report (UDP 14235) listener ignores and never echoes datagrams from non-LAN
  sources; Bitaxe provisioning keeps the home Wi-Fi password out of saved-instance state;
  hostname adds no longer fail with a swallowed `NetworkOnMainThreadException`; Keystore key
  generation is synchronized; unused `updates/` FileProvider path removed; zxing core forced to
  3.5.4 (the QR wrapper pins 3.4.1); `gradle/actions` CI pin points at the tag's commit.
- **Docs:** `docs/SECURITY.md` corrected to match the code; the 0.83.0 note below
  mis-attributed CVE-2026-111943 (a Go `crypto/x509` CVE) to OkHttp — OkHttp 5.5.1 adds a
  denylist for the eight compromised eMudhra intermediates disclosed by Mozilla; it has no CVE.

## 0.83.1

- Version bump only; no functional changes since 0.83.0.

## 0.83.0

Security hardening release (independent audit, 2026-11-06).

- **Secrets:** the Gotify/Telegram token, pool access token and Hashkit AP passphrase are now
  stored encrypted in the Android Keystore like every other credential (existing plaintext
  values migrate automatically on first launch). Settings show write-only fields for them.
- **Backups never contain credentials:** a name-pattern policy (`BackupKeyPolicy`) excludes
  every token/password/passphrase key from export *and* restore — including the weekly
  auto-backup — instead of a hand-maintained list.
- **Self-update / firmware update:** downloads only from `github.com` /
  `githubusercontent.com` or true subdomains (lookalike hosts refused), never follow an
  https→http redirect, must match the release manifest's size, and the APK's signing
  certificate is verified against the installed app's **before** it reaches the installer.
- **Web dashboard + /metrics:** binds only to the device's private LAN/Tailscale addresses
  (never all interfaces), refuses non-private clients, optional bearer token
  (`Authorization: Bearer` / `?token=`), request-size caps and a worker pool.
- **MQTT:** the broker host must be a private/Tailscale address (same rule as miners).
- **Gotify:** token sent in the `X-Gotify-Key` header instead of the URL.
- **Dependencies:** OkHttp 5.5.1 (blocks the eight compromised eMudhra intermediates,
  CVE-2026-111943).
- **Build & CI:** signing config read from `~/.config/hi3/` (outside the repo tree);
  `./gradlew releaseChecksum` emits `app-release.apk.sha256`; Gradle wrapper checksum
  pinned; every GitHub Action pinned to a commit SHA; wrapper validation step; read-only
  workflow token by default.

## 0.82.3

- Dashboard fleet summary keeps its height: the metrics row scrolls sideways instead of
  wrapping, and metric labels/values are single-line everywhere.

## 0.82.2

- Dashboard fleet summary: shows **Wall power** when every live miner is on a metering plug,
  or the fleet total plus "Wall power (n/m)" for the metered subset.

## 0.82.1

- Dashboard: miner cards show **Wall power** (with the miner's board figure beside it on the
  full card, ⚡ on the compact lines) when a metering plug is configured.

## 0.82.0

- **Find Kasa plugs shows nicknames.** With the TP-Link account saved, discovery logs in to
  each newer plug and lists its Kasa name ("Hi3-BitAxe 1201 · 10.0.0.11"), so matching plugs
  to miners no longer needs the IP.
- **Fleet table: W column** — wall watts from the metering plug when present (marked ⚡),
  else the miner's own power; sortable.

## 0.81.2

- Smart plugs: the TP-Link e-mail field no longer auto-capitalizes, and a plug that rejects
  the account is retried with the e-mail lowercased (the plug hashes it byte for byte).

## 0.81.1

- Plug card: **Read meter** button reports the plug's live watts and energy, or the exact
  reason the read failed (legacy port silent, TP-Link account missing or rejected, plug
  without an energy monitor). Saving a plug now polls the miner immediately.

## 0.81.0

- **Smart-plug metering everywhere.** A metering plug's wall watts now drive efficiency,
  cost and fleet totals for every miner (not just those without a power sensor); the
  miner's own figure stays on the detail card as "Board power" next to "Wall power".
- **Plug energy counters** — today's and lifetime kWh from the plug — on the detail card
  and stored with every sample (DB v21).
- **Newer Kasa plugs (KP125M, EP25, Tapo).** These speak TP-Link's KLAP protocol instead of
  the legacy port; save your TP-Link account under Settings → Smart plugs and both metering
  and the safety cutoff work on them. Legacy Kasa (KP115), Tasmota and Shelly unchanged.
- **Find Kasa plugs** button in the plug card: broadcast discovery lists the plugs on your
  LAN, tap one to fill in its address.

## 0.80.0

- **FutureBit Apollo II / Apollo OS support.** Apollo OS does not expose the cgminer API on
  the LAN (port 4028 refuses connections by default), so these miners were invisible to the
  scan. New adapter talks to the Apollo's own GraphQL dashboard API on port 5000: discovery
  works without credentials (verified live against an Apollo II), and monitoring — hashrate,
  board power and efficiency, board temps, fan RPM, chip clock, shares, uptime, pool,
  per-board readings — unlocks once the dashboard password is saved under *Miner login*
  (stored encrypted; polls now carry the saved credential). Read-only: Apollo's restart /
  pause / mode / pool mutations are left unverified.
- Miner login section now appears for Apollo OS miners, with its own hint, in all 7 languages.
- Saving a miner credential triggers an immediate re-poll.
- Raw-response viewer also redacts `*token*` fields.

## 0.79.4

- CI: GitHub Actions refreshed (checkout v7, cache v6, upload-artifact v7, gradle/actions v6,
  setup-android v4 with platform-tools only — the legacy SDK "tools" package Google removed
  had been failing every run). No app changes.

## 0.79.3

- Build toolchain upgrade: Android Gradle Plugin 9.4 (built-in Kotlin), Gradle 9.7.1,
  Kotlin 2.4.20, compileSdk/targetSdk 37. Library refresh: Compose BOM 2026.09, Room 2.8.5,
  Hilt 2.60.1, Navigation 2.10, OkHttp 5.5, WorkManager 2.11, DataStore 1.2, Glance 1.2,
  Wear Compose 1.6. No user-facing feature changes.

## 0.79.2

- Tapping the Hi3 Hashkit logo on the main page opens the About screen.
- Alerts: long-press to multi-select and delete chosen alerts, or clear the whole list
  with the trash button — both with a confirm step.

## 0.79.1

- Wall / TV mode: tiles group by rack (B1-R1) again instead of one group per slot code,
  so the grid-columns setting fills the screen; tiles sort in physical rack order.
- Wall / TV mode: new "1h hashrate" option draws a last-hour sparkline on every tile.
- Wall / TV mode: tile text auto-shrinks when a forced column count makes tiles narrow.

## 0.79.0

The home-miner release: eight features for the person with a Bitaxe or two on the desk.

- **Set up a new Bitaxe from the phone.** Add miners → "Set up a new Bitaxe" joins the
  unit's `Bitaxe_XXXX` hotspot (Android 10+, system picker), reads it, and writes your home
  Wi-Fi, an optional name and pool, then restarts it onto your network — no captive portal.
  The Wi-Fi password only travels over the direct link and is never stored.
- **One-tap firmware update.** When "Check for firmware updates" is on and a newer AxeOS is
  out, the miner detail shows a FIRMWARE UPDATE section: confirm, and Hashkit downloads the
  official `esp-miner.bin`, uploads it to the miner's own OTA endpoint, waits through the
  reboot and confirms the new version. Official ESP-Miner v2.x only; every attempt is
  audited.
- **Personal bests.** A record book of every new best share, kept across firmware resets:
  a PERSONAL BESTS section per miner, a fleet trophy card on the dashboard, and "% of a
  block" on the new-best notification. Records travel in backups.
- **Share stats card.** The Share button on a miner renders a branded PNG (hashrate, best
  share, uptime, efficiency, days mining) for the share sheet.
- **Quiet / Normal / Boost.** Three chips on the Controls card, resolved against the
  miner's own firmware-approved frequency list at stock voltage, applied as an ordinary
  roll-back-able tune. A "Quiet at night" switch creates a 22:00 Quiet / 07:00 Normal
  schedule pair; Schedules gains a matching "Power mode" action for mixed fleets.
- **What this costs.** Per-miner monthly electricity cost (with inline rate entry),
  expected pool earnings and net, payback on what you paid ("never" when power exceeds
  earnings), and the solo-lottery framing. Purchase price is a new field in Edit miner and
  is backed up; large dashboard cards show Cost/mo once a rate is set.
- **Single-miner widget + Quick Settings tile.** A home-screen widget for one chosen
  miner (name, status, hashrate, temp, best share) and a shade tile with the fleet
  hashrate. Widget taps and alert notifications now open the miner directly.
- **Screen settings.** Rotation, invert and display timeout for the Bitaxe OLED, verified
  against the firmware's settings table.
- **Dust nudge.** If a miner's chip temperature has crept up 4°C or more over a month at
  the same power draw, Hashkit raises a fortnightly "clean the fan and heatsink" reminder
  and shows it on the maintenance log.
- ESP-Miner telemetry now includes the network difficulty the miner itself reports, so
  solo odds and "% of a block" work with no external fetch.

## 0.78.5

- 3D fleet view now opens fitted to the whole fleet, and a new reset button (top right)
  restores the default angles and re-fits the view.
- Fleet page: Flow shortcut icon in the top bar.
- Flow/3D: tapping the LIVE badge returns to the main page.

## 0.78.4

- Fix: saving the miner Edit dialog (e.g. after adding a rack location) could silently
  clear the miner's farm assignment, making it disappear from its farm on the dashboard.
- Fleet table: new sortable Location column (after IP), showing each miner's rack code.

## 0.78.3

- Flow view: new "Tiles" option lays the miners out as a 2×2–8×8 grid (or the classic
  single row); the choice is remembered.
- Flow view: the block caption now shows how long ago the tip block was found.
- 3D fleet view: name and IP are full-width rows on each machine face and much larger,
  uptime is shown above the metrics, and hashrate + temp share one line at the bottom.
  Uptime also appears in the selected-miner readout.

## 0.78.2

- 3D fleet view: the hashrate and chip-temp readout under each fan is now much larger and
  easier to read, and each machine's name and IP sit in the upper corners of the fan ends.
- 3D fleet view: rack size is chosen from a single "Rack N×N" button with a 2×2–8×8 menu.

## 0.78.1

- 3D fleet view: fans now spin on **both ends** of every machine, each with live hashrate
  and chip temperature painted below it; the machine's sides show name + IP. Rack size is
  now a direct 2×2–8×8 picker instead of a tap-to-cycle chip.

## 0.78.0

- **Hashkit speaks 7 languages.** Full translations for Spanish, Chinese (Simplified),
  Russian, German, French, and Brazilian Portuguese. Pick your language in
  Settings → Display, or right on the welcome screen before first use — it applies
  instantly and persists. On Android 13+ Hashkit also appears under System
  Settings → App languages.
- Notifications, home-screen widgets, watchdog rules, and the watch tile are localized
  too (widgets and notifications follow the system language on Android 8–12).
- Miner detail: tapping the IP address on the Identity card now opens the miner's web UI.
- **Hashkit WiFi kit (Settings → Hashkit WiFi).** Support for the pocket field AP: save
  the kit passphrase, add the network to your phone, print a Wi-Fi join QR, and verify
  you're on the miner subnet — with a clear warning + static-IP fix if the site LAN gives
  no DHCP lease.
- 3D fleet view now shows name/IP/hashrate/temp on each machine's sides, animated fans,
  and a "Tour" mode that flies around the fleet like a drone. Flow summary stats moved to
  the top bar so the view fills the screen.
- 3D fleet view: fans now spin on BOTH ends of every machine, with live hashrate and
  chip temp painted below each fan; machine sides show name + IP. Rack size is a direct
  2×2–8×8 picker instead of a tap-to-cycle chip.
- Wall / TV and Rack & site now group farm-assigned miners under their farm name instead
  of "Unassigned".

## 0.77.7

- **3D fleet view (Flow → 3D).** Orbit your whole fleet in 3D — drag to rotate, pinch to
  zoom. Miners with rack locations sit in their real racks; the rest fill virtual racks
  (choose 2×2 up to 8×8) ordered by IP, or cluster by farm. Tap any unit for its stats.
- **FLIR thermal mode.** One tap turns the 3D view into a thermal camera: ironbow or
  white-hot palette over live chip temps, heat bloom, and a crosshair on your hottest miner.

## 0.77.6

- **Two new home-screen widgets.** "Hashrate sources" compares your fleet's rate as local
  polls, the pool, and MMP each see it (with delta %); the mini fleet table shows per-miner
  status, rate and temp at a glance, worst news first.
- **Rules watchdog.** Automation rules can now require a condition to hold for N minutes
  before firing, so blips don't trigger actions; watchdog alerts get their own channel.
- **Energy screen: profit per miner.** Revenue and net/day columns alongside cost.
- **Site Map heatmap.** See your racks as a temperature heat grid.
- Farms moved to Settings with a default-farm pin (hides the dashboard selector);
  Bitmain locate light ("Blink LED") from the miner page and fleet-table selection.

## 0.77.5

- **Reorder the dashboard.** Settings → Display → "Dashboard card order" arranges the
  main page's blocks — including the miner list itself, so Pool and MMP stats can sit
  below your miners. Your order persists and is included in backups.

## 0.77.1

- **Site Map: Scan miners (API).** After a capture walk, one tap probes every collected
  IP with the real adapters and pulls MAC, serial, model, pool, worker and live hashrate
  into the results table and CSV; scan results also upgrade the records Save-to-Farm
  creates (correct adapter type and identity, MAC backfilled onto manual fills).
- **Fleet table: multi-select.** Long-press a row to select, then assign the selection
  to a farm or delete it (with confirm); select-all honors the current filter.
- **Miner editor: farm picker.** Assign or change a miner's farm (or clear it) from the
  Edit dialog on its detail page.
- **Farms: optional full delete.** Deleting a farm can now also delete its miners and
  their history (checkbox in the confirm dialog); default behavior is unchanged.

## 0.77.0

- **Site Map (Advanced).** Commission a whole site by walking the racks: define
  buildings / racks / tiers / positions, hit Start, and press each miner's IP Report
  button — the app hears the UDP broadcast, acks it (the miner blinks green), beeps,
  fills the map slot with the miner's last octet, and advances to the next position
  (Tier 1 left→right, up the rack, next rack). Pause/Stop, Undo, Skip-slot and Manual
  IP entry included. Results export as CSV or save straight to a Farm, writing each
  miner's B/R/T/P location code so Rack & site groups them. Supports Bitmain Antminer
  (S9–S21 era) on stock firmware, Braiins OS and LuxOS.

## 0.76.14

- **Hammer-class miners: live logs & reboot.** Lucky-Miner-style BC01 forks (like the
  Hi3Hammer) now stream real firmware logs into the Log Analyzer and support the Reboot
  control — both verified on-device. Tuning and pool/fan writes stay off until their
  endpoints can be verified.

## 0.76.13

- **NerdQAxe autotune.** The autotune sweep now works on NerdQAxe machines (incl.
  NerdQAxe++), using the device's own approved frequency/voltage lists — with support for
  OTP-protected firmwares (enter your TOTP code; a session token is minted and reused).
- **Fleet table: MHz & mV columns.** Live frequency and core voltage per miner, sortable;
  firmwares that don't report tune values show a dash.

## 0.76.12

- **Event logs for every miner.** Avalon, Braiins OS and Antminer-class miners now get an
  event log derived from each poll — reboots, temp-limit crossings, disconnects, fan stops,
  reject spikes — analyzed by the same Log Analyzer as Bitaxe firmware logs. Avalon also
  reports its firmware health counters (overheat, thermal cutoff, comms errors).
- **Miners that change IP reconnect themselves.** A miner that moves to a new address
  (DHCP) is re-found by hardware identity and re-bound automatically, with an event line.
- **Weekly auto-backup.** Pick a folder once in Settings and a full backup lands there
  weekly (newest 8 kept).
- **Hi3 PPLNS pool stats.** New pool option reading the PPLNS miners API.
- **Maintenance photos.** Take photos with the camera directly, share any photo from the
  full-screen viewer, and double-tap to zoom.
- **In-app NFC scans handle every tag.** Unknown or blank tags open the scanner with a
  clear message instead of bouncing to another app.
- Faster poll cycles and log streaming; the dashboard energy estimate now respects your
  currency setting; backup filenames include the miner count.

## 0.76.11

- **Full backup.** Backups now include farms, the pool address book, automation rules, app
  settings, and each miner's alert overrides and smart-plug config — alongside the miners,
  schedules and maintenance log already there. Older backup files still restore.
- **Maintenance cleanup.** Deleting a miner now removes its maintenance notes and photos;
  leftovers from past deletions are swept on launch.
- **Hash rental stays useful offline.** If the Braiins market fetch fails you keep the last
  good prices with an "as of" time, a Retry button, and a readable error message.
- **Zoom photos.** Pinch to zoom and pan in the maintenance photo viewer.

## 0.76.10

- **Hash rental error fixed.** The Braiins Hashpower spot API started returning decimal sat
  prices, which broke the market view with a JSON error. Prices now parse either way and are
  rounded to whole sats.

## 0.76.9

- **In-app NFC scans fixed.** Scanning a Hashkit tag while the app is open now jumps to the
  Fleet table with that miner highlighted — same as scanning from the home screen. Previously
  it bounced you back to the dashboard.
- **Maintenance log in backups.** Notes and their photos are now included in the backup file
  and restored with the miner they belong to (repeat restores don't duplicate them).
- **Tap photos to view.** Maintenance-note photo thumbnails open full-screen on tap.

## 0.76.8

- **Internal cleanup.** Rent-link code polish: one shared default-URL constant, and the
  Hash rental screen now picks up the saved URL reactively. No behavior changes.

## 0.76.7

- **Configurable Rent link.** The Hash rental screen's "Rent on Braiins Hashpower" button now
  opens a URL you can set yourself — tap the link icon in the top bar to paste your Braiins
  Hashpower referral link (leave blank to reset to the default hashpower.braiins.com).

## 0.76.6

- **Header fits one row.** The logo/name no longer wraps to two lines on narrower phones — the
  wordmark is single-line and slightly smaller in the dashboard header.

## 0.76.5

- **Energy cost module (Advanced).** New screen listing each miner with its power, energy/day
  (kWh) and **Energy Est. cost** (per day and per month) from your electricity rate, plus a fleet
  total and a filter by name / IP / model.

## 0.76.4

- **Pool speed test simplified.** Removed the "Also compare public pools" toggle — the speed test
  now runs each miner's own pool plus the pools you've enabled in the Pool address book (public
  pools live there now too).

## 0.76.3

- **Hash rental: sat / USD toggle.** A unit toggle switches prices between **sat/PH·day** and your
  **currency/PH·day** (USD by default), using the BTC price from Settings. USD is enabled once a BTC
  price is known (fetched or entered).

## 0.76.2

- **Public pools added to the address book.** The well-known pools the speed test can test —
  Public Pool, CKPool, OCEAN, F2Pool, Braiins — are seeded into the Pool address book (worker set
  to a placeholder; edit as needed), so you can manage/toggle them like any saved pool.

## 0.76.1

- **Hash rental price unit fixed.** Prices now show in **sat/PH·day** (the API returns sats per
  EH/day, ~1000× the familiar figure) instead of the wrong BTC label — matching what Braiins displays.

## 0.76.0

- **Hash rental (Advanced).** A new feature that shows the live **Braiins Hashpower** spot market —
  best ask/bid, last price, available/matched hashrate, and the cheapest offers — from Braiins'
  public, keyless market API. A "Rent on Braiins Hashpower" button opens the marketplace to
  complete a rental. Read-only and no account: renting (which moves funds) is done on Braiins, not
  in the app.

## 0.75.8

- **Pool management + speed-test selection.** The Pool address book now lets you **edit** saved
  pools, toggle **which pools the speed test runs against** (per-pool "Speed test" switch), and shows
  an **● ACTIVE (n)** badge for pools your miners are currently mining to. The speed test only runs
  the pools you've enabled (plus each miner's own pool; public pools stay opt-in). Your local
  **PPLNS** target (10.0.0.42:3344) is pre-added as a saved pool. (DB migrated to v17.)

## 0.75.7

- **NFC scan → Fleet table, scanned machine highlighted.** A scanned tag opens the Fleet table
  (the list of machines), scrolls to the scanned miner, and highlights its row (accent
  border/background for a few seconds). Tapping the row opens the miner's full detail.

## 0.75.6

- **Scan lands on Live Telemetry (not the bottom).** Reverted the Fleet-table detour — a scanned
  tag again opens that miner's detail — and fixed the scroll: it was double-counting the scroll
  position and running to the bottom of the page. It now settles on the Live Telemetry card.

## 0.75.5

- **Scanned miner is highlighted in the list.** Scanning an NFC tag now opens the Fleet table (the
  list of machines) and scrolls to + highlights the scanned miner (accent border/background for a
  few seconds), so it's obvious which one was scanned. Replaces the flaky scroll-to-telemetry for
  NFC. (Tapping the highlighted row still opens the miner's full detail.)

## 0.75.4

- **Scan-to-telemetry scroll fixed properly.** The section offset was measured relative to the
  current scroll (so it drifted as the view animated), which is why a scan didn't reliably land on
  Live Telemetry. It now uses a scroll-invariant offset (scroll value + bounds), so scans settle on
  the Live Telemetry card.

## 0.75.3

- **Scan reliably lands on Live Telemetry.** The scroll-to-telemetry offset was captured before the
  chart sections finished laying out, so a scan could land above Live Telemetry. The offset is now
  kept current and the scroll runs once the layout settles.

## 0.75.2

- **Wall / TV mode: grid columns + compact controls.** New **Grid columns** option (Auto, or a
  fixed 1–8 across — tiles auto-size to fill the width) alongside the Small/Medium/Large card size.
  The header controls are now a single compact gear popup, freeing up the top of the wall.

## 0.75.1

- **Scanner button in the header.** A scan icon next to Settings opens the scanner directly —
  the NFC indicator or the QR camera, per your Inventory tag setting — for a one-tap jump to a
  miner's Live Telemetry. (Shown when advanced features are unlocked.)

## 0.75.0

- **NFC-only scan shows no camera.** When the inventory tag method is set to NFC (Settings →
  Display), the scan screen is now a simple pulsing NFC indicator ("Hold a miner's NFC tag to the
  back of your phone") instead of the camera/AR overlay — and tapping a tag jumps straight to that
  miner's Live Telemetry. The camera (and its permission prompt) is only used when QR is enabled.

## 0.74.9

- **Scanning jumps to Live Telemetry.** Scanning a miner's NFC tag or QR code now opens its full
  detail card and scrolls straight to the **Live Telemetry** section. QR codes no longer stop at
  the floating overlay card — they go directly to the miner like NFC does.

## 0.74.8

- **Print QR codes: pick a sticker size.** Tapping "Print QR codes" now asks for a size —
  **Standard (38 mm)** or **Small (25 mm)** — before printing. Small fits more stickers per page.

## 0.74.7

- **NFC goes straight to the miner.** Tapping a Hi3 Hashkit tag now resolves the miner and opens
  its full detail card directly — no camera. The camera/AR overlay is used only for QR codes (and
  as a fallback when a tag's miner isn't in the app yet, to offer adding it).

## 0.74.6

- **User guide in About.** About now has an "Open PDF" link that opens the bundled user guide
  (ships in the app, opens offline in your PDF viewer).

## 0.74.5

- **Exit confirmation is now optional.** The "Exit Hi3 Hashkit?" dialog gained a "Don't ask again —
  exit straight away next time" checkbox, and Settings → Display has a **Pause on exit** toggle to
  turn the confirmation on/off. With it off, the exit button closes the app immediately.

## 0.74.4

- **Fixed the auto-tuner failing every step on GammaHex (and any miner).** It held voltage at the
  live *measured* core voltage (e.g. 1245 mV), which drifts off the firmware's approved setpoints
  (…1200, 1250), so applyTune rejected every step with "not in the firmware-approved list." The
  held voltage (and the restore frequency) now snap to the nearest approved option, so sweeps run.

## 0.74.3

- **Inventory tag setting (Settings → Display).** Choose the default make-tag method — QR, NFC, or
  Both — and the Fleet table shows only the matching button(s), to declutter the toolbar. Default
  is Both (unchanged behavior). The Scan tag / QR button is unaffected.

## 0.74.2

- AR overlay: a brief confirmation toast on each NFC tap — "Scanned ✓ <miner>" (or a note when the
  tag isn't matched / not added yet).

## 0.74.1

- **Fixed NFC tags only working once.** The OS was correctly dispatching every tap (confirmed via
  logcat), but the AR overlay swallowed repeats: the camera-QR de-dupe guard also blocked a second
  identical tag tap, and re-navigating to the overlay pushed a fresh empty copy over the matched
  card. NFC taps now always re-process, and the overlay is reused (singleTop) so the same tag can
  be tapped again and again.

## 0.74.0

- **NFC tags now auto-open Hi3 Hashkit.** Programmed tags carry a Hashkit-specific record
  (custom MIME `application/vnd.hi3.hashkit` + an Android Application Record), so tapping one —
  even with the app closed — opens Hashkit straight to that miner (and offers the Play page if the
  app isn't installed). Handling tags through the OS this way also **fixes the unreliable NFC read
  in the AR overlay** (the in-app reader mode is gone; the system delivers the tag every time).
  Note: re-tap your existing tags in the NFC tag programmer once to upgrade them to the new format.

## 0.73.9

- **Flow view redesign:** text enlarged again and the ASIC machine glyphs are ~2× bigger; the
  Bitcoin network is now a chain of blocks scrolling left→right with the **current block height**
  shown big (fetched from mempool.space's public tip-height API while the Flow view is open).

## 0.73.8

- **Flow view:** larger text throughout (miner/network/stratum labels and the summary cards ~45%
  bigger, with spacing widened so labels still don't overlap), and a live-data indicator in the
  upper-right header — a pulsing green **LIVE** that turns amber **STALE** when no miner is
  currently reachable and red **OFFLINE** when the uplink is down.

## 0.73.7

- **Fixed NFC reading in the AR rack overlay.** Reader mode is now enabled immediately (not only
  on a lifecycle event that a Navigation destination can miss) and tag callbacks are posted to the
  main thread — tapping a written tag now reliably brings up the miner. NFC read/write is unified
  in one shared helper used by the AR overlay and the Fleet-table scanner.
- **Scan from the Fleet table.** New "Scan tag / QR" button (Advanced) opens the scanner to read a
  miner's NFC tag or QR sticker and jump to it.
- **Fleet-only view now has the 4 display formats.** The Fleet card → Fleet view gets the same
  Large / Medium / Compact / Grid selector as the main dashboard (shared card-density setting).
- Fleet table: the tag count moved onto its own line below the buttons.

## 0.73.6

- **NFC tag programmer (Advanced).** Write miner NFC tags in a guided sequence: it steps through
  the miners, shows each one's payload (`name`/`mac`/`ip`/`location`), and you tap a blank tag to
  write it, then it auto-advances to the next. Launch it from the **Fleet table** ("Program NFC
  tags") to program exactly the rows currently filtered/sorted, or from the **Advanced hub** for
  the whole fleet. Each miner also has a **Show QR** of the same payload to screenshot/print as a
  sticker. Tags are written as a standard NDEF Text record (handles blank and already-written
  tags) and are left rewritable — never locked. Uses the existing NFC permission; writing is local
  and nothing leaves the device.

## 0.73.5

- **AR overlay now reads NFC tags too.** While the AR overlay is open, tap a miner's NFC tag to
  pull up its live stats — same as scanning its QR sticker. Both markers share one `key=value`
  payload (`name` / `mac` / `ip` / `location`), matched by MAC → IP → name (legacy single-value
  QR still works). If a tag points to a miner not yet in the app, you're offered to add it by its
  (private/Tailscale) IP. A tag's Location is shown on the card but never written to the miner.
  NFC is optional hardware; devices without it just keep using the camera. New `NFC` permission
  (read-only, on-demand, nothing written to tags, nothing leaves the device).

## 0.73.4

- Self-update: unattended install via PackageInstaller with an unknown-sources prompt.

## 0.73.3

- Hi3 MMP card: shorten the local-vs-fleet hashrate comparison to one line
  ("Local = … vs MMP Fleet-Wide = …").

## 0.73.2

- Version bump.

## 0.73.1

- **Automation rules** is now an Advanced feature — moved out of the dashboard overflow into
  the Advanced hub, so it's gated with the rest.

## 0.73.0

- **Advanced hub.** The advanced-gated features now live behind a single **Advanced** entry in
  the overflow menu (shown once unlocked) that opens a dedicated hub screen listing them all —
  Heat reuse, Solar-surplus, Price curtailment, Acoustic fan check, AR overlay, Schedules,
  Farms, Pool address book, Rack & site, Pool speed test, and Live Bitcoin.
- **Heat-reuse dashboard (Advanced).** Values your fleet's waste heat as space heating: live
  BTU/hr and kW thermal, thermal kWh/day, and the cash value of that heat vs. resistive electric
  heat (1:1) and vs. a heat pump (÷COP), from live fleet power and your electricity rate.
- **Solar-surplus mining (Advanced).** Reads a grid-export/surplus sensor (watts) from your
  **local** Home Assistant over its REST API (token stored encrypted, sent only to your HA host)
  and recommends run/curtail with a hysteresis band; apply pause/resume to the fleet in a tap.
- **Electricity-price curtailment (Advanced).** Pulls the free, public **Octopus Agile** (UK)
  half-hourly price for your region, shows the current price and next slots, and recommends
  run/curtail against your thresholds; shares the curtailment engine with solar.
- **Acoustic fan health check (Advanced).** Records a few seconds of a miner's fans and runs an
  on-device FFT to flag likely imbalance or bearing wear. Audio never leaves the device.
- **AR rack overlay (Advanced).** Point the camera at a QR/ID sticker on a miner (its name, IP,
  MAC or id) to float its live stats over the camera; tap to open the miner.
- **Per-miner tuning optimizer (Advanced).** Auto-tune sweeps are now persisted per miner, so the
  Auto-tune screen shows an efficiency-vs-frequency curve and a most-efficient / most-hashrate
  recommendation built from every sweep over time.
- New encrypted setting for the Home Assistant token; new settings for HA URL/sensor, solar and
  price thresholds, and Octopus region. Database migrated to v16 (additive `tune_sweeps` table).

## 0.72.2

- Hi3 MMP card: move Realization onto the top metrics line (right of Power); that row now
  scrolls horizontally so all four metrics fit on one line.

## 0.72.1

- Fleet card: shorten the daily-cost metric label to "Energy Est." (USD).

## 0.72.0

- **Pool speed test reworked for private stratum.** It now focuses on the pools your fleet
  actually uses — read from each miner's own pool config — so **private/LAN stratum servers
  are tested correctly** (the phone shares the fleet network), plus any saved address-book
  pools. Comparing against the well-known **public** pools (CKPool, OCEAN, F2Pool, Braiins,
  Public Pool) is now an opt-in toggle ("Also compare public pools"). The hardcoded Hi3
  stratum entry was removed — Hi3's stratum is private and is discovered from the miners.

## 0.71.1

- **Pool speed test:** point the built-in Hi3 stratum entry at `stratum.hi3.cc:3333` instead
  of `pool.hi3.cc:3333`. The latter is Cloudflare-proxied (HTTP/HTTPS only), so stratum can't
  reach it; the real stratum needs an unproxied (DNS-only) host. Shows unreachable until that
  DNS record exists.

## 0.71.0

- **Pool speed test now includes the supported public pools.** Alongside your fleet's pools
  and saved address-book pools, the test also benchmarks the Pool-Stats-supported pools using
  their documented public stratum endpoints — Hi3 (pool.hi3.cc:3333), Public Pool
  (public-pool.io:21496), CKPool (solo.ckpool.org:3333), OCEAN (mine.ocean.xyz:3334), F2Pool
  (btc.f2pool.com:3333), Braiins (stratum.braiins.com:3333). Regional servers may be faster;
  add specific ones via the address book.

## 0.70.0

- **Pool speed test (Advanced).** A new screen (dashboard menu, advanced-gated) benchmarks
  stratum latency to every pool your fleet uses plus any saved address-book pools — no packet
  sniffing/root. For each pool it measures the **TCP handshake RTT** (min/avg/jitter over a
  few samples) and a real **`mining.subscribe` round-trip** (which also confirms it's a live
  stratum endpoint), then ranks them fastest→slowest. On-demand, opt-in outbound to pools you
  already use; measured from the phone's network (best proxy when it shares the rigs' uplink).

## 0.69.0

- **Advanced features now require an unlock code.** `ADVANCED_FEATURES_FREE` is off, so the
  advanced tier is hidden until you enter a valid code in Settings → Advanced features. Gated
  behind it: Live Bitcoin, Schedules, Farms, Pool address book, Rack & site, the Log Analyzer
  toggle, and the local web dashboard / Prometheus endpoint. Everything else stays free.

## 0.68.0

- **Log Analyzer — persistent tier.** Viewing a miner's logs now **captures** them to a local
  per-miner ring buffer (up to ~10k lines / ~7 days, wallets redacted), so the analyzer can
  review **past** logs, not just the live stream. The Analyze panel gains a window selector
  (**Live / 1h / 24h / 7d**) that runs the analysis over stored history, plus **Export
  captured logs**. Retention is trimmed automatically (per-miner cap + 7-day prune).
- **More items moved into Advanced features:** **Schedules**, **Farms**, **Pool address
  book** and **Rack & site** now sit behind the advanced-features gate (like Live Bitcoin).
  They still show while advanced features ship free (`ADVANCED_FEATURES_FREE`).

## 0.67.0

- **Log Analyzer (advanced).** On a Bitaxe/AxeOS miner's live log stream, tap the new
  Analyze toggle (shown when advanced features are unlocked) to get an on-device,
  heuristic breakdown: line/error/warning counts, a per-category summary (pool, shares,
  ASIC, thermal, network, system), and **plain-language findings with suggested actions**
  — e.g. repeated restarts/resets, pool-disconnect storms, thermal warnings, ASIC errors,
  high rejects. No cloud, no LLM; wallets stay redacted. (AxeOS-family only — the sole
  firmware that exposes a log stream.)
- Settings sections are now sorted alphabetically (Data & Exports and Demo kept last).

## 0.66.0

- **Update Hashkit (in-app self-update).** Settings → Update Hashkit checks the official
  GitHub release, downloads the signed APK, and installs it over the top — so **all your
  miners, telemetry history, logs and settings are kept** (a same-key APK update, not a
  reinstall). Sideload builds only: it's compiled out of the Play build (`-PplayStore`),
  since Google Play forbids self-updating and handles updates itself.
- **Advanced-gated menu items.** "Pool address book" and "Rack & site" now sit behind the
  advanced-features gate (like Live Bitcoin); they still show while advanced features ship
  free.
- **Fleet card:** the daily-cost metric is now labeled **"Daily Energy Est."** and shows the
  value in **USD**.

## 0.65.0

- **Time-of-use power scheduling (tune presets).** Schedules gained an **Apply tune preset**
  action (frequency + core voltage): schedule a low-power preset at your peak-rate start and
  your normal preset at the end for genuine TOU power management. Only firmware that accepts
  those values (e.g. Bitaxe/AxeOS) runs it; others are skipped. Also available as a fleet
  bulk action.
- **Docs.** Documented two BTC-Tools-style batch operations — **mass firmware upgrade** and
  **batch static-IP / network config** — in the DEVICE_MATRIX "pending hardware verification"
  list (gated until each family's endpoints are verified on real hardware; no invented
  endpoints). Refreshed ARCHITECTURE for the current package layout (two modules, all
  subsystems, Room v14).

## 0.64.0

- **Local web dashboard (Advanced).** The local server (formerly just Prometheus /metrics)
  now also serves a **read-only HTML fleet dashboard** at `http://<device-ip>:<port>/` — a
  self-contained, auto-refreshing page (fleet total + per-miner table) any browser or TV on
  your LAN can open without the app. `/metrics` still serves the Prometheus format. Read-only,
  no auth, LAN/tailnet only; runs while the app is open and the toggle is on.

## 0.63.0

- **Pool & wallet address book.** Save the pools/wallets you use (name · stratum URL · port ·
  worker/payout address) and apply one across the whole fleet — or a group — in a tap, with
  a confirmation (Dashboard menu → Pool address book). No pool password is stored; the
  firmware keeps its own. Unsupported miners are skipped and the result is summarized.

## 0.62.0

- **Auto-tuner upgraded (ClockTune-style).** The Bitaxe auto-tuner now enforces a **chip-temp
  ceiling** (65/70/75 °C) — points that settle above it are excluded and the sweep stops
  climbing (higher frequencies only run hotter) — and you can **optimize for efficiency or
  hashrate**. Results show per-point temperature; it still only uses firmware-approved
  frequencies, restores your original setpoint, and applies the best point only when you tap.

## 0.61.0

- **Automation rules engine.** A new "if condition then action" builder (Dashboard menu →
  Automation rules): **when** chip/VR temp above X, hashrate below X% of expected, reject
  rate above X%, or miner offline — **then** pause / resume / reboot / plug off / plug on /
  notify, on all miners or a target group, at most once per the rule's interval. Control
  actions use the verified control path (skipped where unsupported); every fire is recorded.
  Unifies what used to take separate schedules + remediation + alert settings.

## 0.60.0

- **Sortable fleet table view.** A new dense, spreadsheet-style list (Dashboard menu →
  Fleet table): name · IP · model · hashrate · temp · fan · pool · uptime · J/TH, with
  tap-to-sort columns (IP sorts numerically) and a filter box. Tap a row to open the miner.

## 0.59.0

- **Real wall-power from metering smart plugs.** If a miner doesn't report its own power
  (e.g. stock Bitmain) but has a metering plug configured (Tasmota / Shelly / Kasa energy
  monitor), the app now reads the plug's measured watts over the LAN and uses it — turning
  estimated efficiency/cost into **measured** J/TH. Miners that report their own power are
  unaffected; non-metering plugs are ignored.

## 0.58.0

- **Wall / TV mode: size selector.** Pick **Small / Medium / Large** right on the wall page
  (top-right chips) — it scales the tiles and all fonts and is remembered. Default is now
  Medium (0.57.0's fixed size was Large).

## 0.57.0

- **Wall / TV mode: bigger, room-readable layout.** Larger tiles (320dp) with much larger
  fonts — fleet total 72sp, per-miner hashrate 44sp, name 28sp — plus a bigger exit target
  and roomier spacing, so it reads across a room on an Android TV or wall-mounted tablet.

## 0.56.0

- **Flow view: miners look like ASIC miners.** Each miner node is now a little chassis with
  two spinning intake fans (fans spin while hashing, static when offline), tinted by status.
- **Flow view: labels never overlap.** Miner name/hashrate labels are staggered across two
  rows and ellipsized to their slot, and the glyphs are sized to their slot, so nothing
  collides regardless of how many miners you have.

## 0.55.0

- **Maintenance-log photos.** Notes can now include a photo (via the system photo picker,
  no storage permission); it's copied into app-private storage and shown as a thumbnail,
  and removed when the note is deleted.
- **Wear tile follows the UI theme.** The phone now sends its selected accent color over
  the Wearable Data Layer, so the watch tile and companion app match the theme you picked
  (defaults to brand blue).

## 0.54.0

Wave D — fleet & fun:

- **Maintenance log.** Per-miner timestamped notes (repastes, fan swaps, cleanings) on the
  detail screen, stored locally and included in backups. (Photo attachment is a planned
  follow-up.)
- **mDNS discovery.** The network screen can now browse mDNS/DNS-SD for miner web UIs and
  probe whatever private addresses turn up — no subnet typing required.
- **Panic — whole fleet.** A guarded dashboard action to Pause-all or Reboot-all across
  every miner at once, routed through the normal plan → confirm → execute flow (shows
  supported/skipped first).
- **Bitcoin network card.** A dashboard card with the current block height, block subsidy,
  next difficulty-adjustment countdown (blocks/ETA/estimated change), and next-halving
  countdown — from the opt-in mempool.space feed.
- **Solo block-found celebration.** If a miner's best share meets the network target (a
  solved block!), the app raises a celebratory alert.

Pool payout tracking was dropped from the wishlist — it doesn't apply to a solo pool (Hi3 /
Public Pool), where a found block pays the full reward straight to your address.

## 0.53.0

Wave C (part 1) — integrations:

- **Home Assistant / MQTT publish.** Opt-in MQTT publishing of fleet + per-miner telemetry
  to a local broker (Settings → MQTT / Home Assistant), with optional Home Assistant
  MQTT-discovery so miners appear as HA devices automatically. One-way, LAN-only, best
  effort; broker password stored encrypted in the Keystore. Uses a tiny hand-rolled MQTT
  3.1.1 publisher (no heavy client dependency).
- **Prometheus /metrics endpoint (Advanced feature).** Opt-in local HTTP endpoint serving
  fleet + per-miner gauges in Prometheus format for Grafana/Prometheus. Read-only,
  GET /metrics only, no auth — private LAN/tailnet only. Gated behind the advanced-features
  flag.

Pool payout tracking is deferred pending a verified pool API sample (see notes below) — the
app won't guess payout fields.

## 0.52.0

Wave B — alerting:

- **Quiet hours.** Suppress alert notifications during a nightly window (Settings → Quiet
  hours & digest). Alerts are still recorded and show in the app and the digest — only the
  system/webhook notification is held. Window can wrap past midnight.
- **Daily digest.** One summary notification per day (at your chosen hour) of the last 24h
  of alerts, grouped by type, with an unresolved count.
- **New alert types:**
  - **Pool disconnected** — the miner fell back to a backup pool (primary stratum
    unreachable); clears on reconnect.
  - **Plug cutoff triggered** — the over-temp safety cutoff switched a miner's smart plug
    off (with the temp and limit).
  - **Firmware update available** — a newer AxeOS release exists for a Bitaxe-family miner
    (checked at most daily; uses the opt-in GitHub release feed).
  - **Performance anomaly** — the statistical detector from Wave A now raises an alert on
    sustained hashrate drift or a rising reject rate, scanned ~every 15 min in the
    background.

## 0.51.0

Wave A — telemetry insights:

- **Per-chip / per-chain health.** For Antminer-class miners (stock Bitmain, VNish) that
  report it, the miner detail screen now shows a per-board table: hashrate, working/total
  chips, failed-chip count (highlighted red), hardware errors, and hottest chip temp —
  flagging a dead or underperforming board before it drags the fleet total down. Parsed
  only from fields present in real captures (`chain_rate/acn/acs/hw`, `temp_chip`); miners
  that don't report per-chain data simply don't show the section.
- **Efficiency (J/TH) trend chart.** A new detail chart plots efficiency over the selected
  history window (min / now / max), computed from the power and hashrate already stored —
  fleet efficiency was already on the dashboard totals.
- **Statistical anomaly detection.** A pure detector flags *gradual* trends a fixed
  threshold misses — sustained hashrate drift (recent vs. baseline average) and a creeping
  reject rate — shown as an advisory on the detail screen. (Alerting on these lands in the
  next wave.)

## 0.50.0

- **First feature wired to the advanced-features gate.** The dashboard menu's **"Live
  Bitcoin"** link is now revealed only when advanced features are unlocked
  (Settings → Advanced features). It stays visible for everyone while
  `ADVANCED_FEATURES_FREE` is `true` (the shipping default), so there's no change in normal
  builds — this just proves the gate end-to-end and is the pattern future advanced features
  (secure pages, power tools) will follow.

## 0.49.0

- **UI Theme (accent color).** Settings → Display → **UI Theme** now offers six accent
  colors — **Blue (default), Green, Orange, Yellow, Red, Purple** — applied live across the
  whole app. Only the accent changes; the command-center greys and the online/offline
  status colors stay constant so status always reads the same. Works in both light and dark
  mode (each color is contrast-tuned per mode), persists across restarts, and defaults to
  the original blue so existing installs look unchanged.

## 0.48.0

- **Wear OS tile.** A new `:wear` module adds a glanceable watch **tile** (and a small
  companion app) showing the fleet's total hashrate, online/total count, and worst chip
  temp. The phone publishes a tiny summary — totals and counts only, no addresses,
  credentials, or per-worker data — over the local **Wearable Data Layer** (Bluetooth/Wi-Fi
  to the paired watch, nothing over the internet) on each poll; the tile refreshes when it
  arrives. *Built and compiled, but not yet verified on a physical watch.*
- **Wave 3 write paths are documented as hardware-gated.** VNish and Bitmain **pool
  changes** and **Bitaxe OTA** stay unsupported (shown as such) until each is verified on a
  real device — see docs/DEVICE_MATRIX.md → "Pending hardware verification". No invented
  endpoints.

## 0.47.0

- **Scheduled smart-plug on/off.** Schedules gained **Plug off** and **Plug on** actions
  that switch each target miner's configured plug over the LAN — pair a night-off with a
  morning-on for time-of-use power control. Miners without a plug are skipped; every run is
  recorded. (A scheduled Plug on is the one path by which the app turns a plug back on on
  its own — a deliberate opt-in; see docs/SECURITY.md.)
- **Rack & site layout view.** A new screen arranges miners by their **Location**
  (room / rack / shelf) with live per-tile status, hashrate and temperature, and a
  per-location up/total + hashrate rollup.
- **Wall / TV mode.** A full-screen, glanceable, read-only kiosk board for a spare
  phone, tablet, or **Android TV** left on the shelf — big fleet total and per-location
  tiles; keeps the screen awake while shown. The app now installs on Android TV
  (leanback launcher, no touchscreen required).
- **Advanced-features gate (scaffold).** Groundwork for a future licensing model: an
  offline unlock-code check (Settings → Advanced features). **All advanced features remain
  unlocked and free in this release** — nothing is locked; a later build can flip the
  default to require a code.

## 0.46.0

- **Push alerts to your own webhook.** Mirror active alerts to **ntfy, Gotify, Telegram,
  or a generic JSON POST** so they reach you when the app is closed — no cloud account of
  ours. Configure in Settings → Push (webhook). Off by default.
- **Notification quick-actions.** Active alert notifications now carry **Reboot** and
  **Acknowledge** buttons, so you can act without opening the app (reboot uses the miner's
  verified control path).

## 0.45.0

- **Profitability & energy dashboard.** A new card estimates revenue/day, power cost/day,
  net/day, BTC/day, energy (kWh/day) and heat (BTU/hr) for the fleet. Opt-in BTC price
  fetch from mempool.space (or enter a price manually); uses the block subsidy and
  excludes tx/pool fees, and is clearly labelled an estimate.
- **Automated remediation: auto-recover offline miners.** Opt-in — when a miner stays
  offline past a threshold, the app power-cycles its smart plug (if configured) or reboots
  it, once, with a cooldown, and audit-logs every attempt.
- **Security hardening.** Android auto-backup disabled (`allowBackup=false`) so local data
  is never silently cloud-backed-up; pool identifiers are now validated before they're
  placed in a request path.

## 0.44.0

- **Broader model coverage via a generic cgminer fallback.** The cgminer adapter now
  accepts any miner exposing the standard cgminer API on 4028 — including unrecognized
  firmware (shown as "Generic ASIC (cgminer)") — for basic monitoring, instead of
  declining it. It still declines Avalon/BOSer (owned by their own adapters) and
  non-cgminer hosts.
- **FutureBit Apollo** is now recognized and monitored (via that cgminer path).
- **Model spec registry.** Nominal hashrate/power per model (public spec sheets) now seed
  the expected hashrate when neither the device nor the user provides one, so attainment %
  works for more models. Static reference data only — no endpoints. Covers the Antminer
  S17/S19/S21/S23 + T-series, WhatsMiner M30/M31/M50/M60, Canaan Avalon A12xx–A16 + Nano/Q,
  Bitaxe, FutureBit Apollo, Braiins BMM, and Fluminer (anchors cross-checked against public
  spec sheets).

## 0.43.0

- **NerdQAxe: Reboot.** Enabled the inherited `POST /api/system/restart` (identical to
  ESP-Miner); pool/fan/tune stay off on the fork until verified.
- **LuxOS: Pause/Resume.** Via `logon`→SessionID then `curtail <session>,sleep`/`wakeup`
  on 4028 — no password. Reboot (board-indexed) and pool changes deferred until verified.
- **Canaan Nano 3S / Avalon Q / Avalon Mini 3** now expose Pause/Resume + Reboot through the
  same verified `ascset` path as the Nano 3 (the Canaan adapter offers controls to any
  Avalon device) — unverified on those specific models until one is reachable.
- Controls are still absent only for **WhatsMiner**, whose write API needs MicroBT's
  encrypted token handshake — not shipped blind (see notes/DEVICE_MATRIX).

## 0.42.0

- **Stock Bitmain (Antminer) Reboot.** Reboot via the authenticated web CGI
  (`GET /cgi-bin/reboot.cgi`) with HTTP Digest auth (`root` + the miner's web password,
  stored encrypted) — the 4028 API is read-only on stock firmware, so control goes through
  the web interface. Digest auth is implemented in-app (no new dependency). Pool change
  (set_miner_conf.cgi config round-trip) and pause/resume (not present on stock) remain
  unsupported. Controls route by firmware family, so VNish keeps its own reboot + pause/resume.

## 0.41.0

- **Per-miner credentials (encrypted).** Miners can now store an admin password / API token,
  encrypted with the Android Keystore (like the MMP key), entered on the miner's detail
  screen. Decrypted only in-memory to authenticate a control; never logged or exported.
- **VNish controls: Reboot + Pause/Resume.** Via the VNish web API (`/api/v1/unlock` →
  Bearer token, then `/api/v1/system/reboot` and `/api/v1/mining/pause`/`resume`), using the
  stored web password. Pool/preset/fan changes (which need the settings-object round-trip)
  remain unsupported until verified. (DB v10, additive.)

## 0.40.0

- **Braiins OS controls: Pause/Resume.** The Braiins adapter now supports reversible
  Pause/Resume via BOSminer's documented `{"command":"pause"}`/`{"command":"resume"}` on
  port 4028 — no credentials needed. Pool/reboot/fan/tuning remain unsupported (they live
  in the gRPC/web API, or Braiins documents them as not fully implemented). Confirm on your
  BMM 100 the first time.

## 0.39.0

- **WhatsMiner (MicroBT) monitoring.** New adapter for the BTMiner API on port 4028
  (JSON `{"cmd":"summary"}`/`pools`/`get_miner_info`, all open read commands): hashrate,
  shares, uptime, pool, chip temperature, fans (in/out), and power where the firmware
  reports it. Detected via the `btminer` status description. Controls need MicroBT's
  encrypted admin-token API and are intentionally unsupported. Implemented against
  MicroBT's documented API — **compat-gated pending confirmation on a physical unit.**

## 0.38.0

- **Always-on safety monitor (opt-in).** A foreground service (with a persistent, low-
  priority notification) now runs the smart-plug over-temp cutoff even when the app is
  closed, checking armed miners every 20s, and re-arms itself after a reboot. Enable it in
  Settings → Monitoring. It only acts on miners with a plug cutoff set and never turns
  power back on.

## 0.37.1

- **Dedicated fast safety poll for the smart-plug cutoff.** A separate 20-second loop now
  checks miners with an armed plug cutoff, independent of the (possibly slow) per-farm
  dashboard interval — so over-temp protection fires promptly. It only polls plug-armed
  miners (cheap when none are configured). Background monitoring, if enabled, also
  evaluates the cutoff on its ~15-minute cycle.

## 0.37.0 — advanced operator features

- **Efficiency autotuner** (Bitaxe): sweeps firmware-approved frequencies at your current
  voltage, settles each, measures J/TH, restores your original setpoint, and recommends
  the most efficient one — apply on tap. Reachable from a miner's Controls.
- **Time-of-use scheduling**: schedules now support Pause/Resume, so you can auto-pause at
  peak-rate hours and resume off-peak.
- **Efficiency leaderboard** (⋮ menu): ranks miners by J/TH, expected-vs-actual attainment,
  or hashrate.
- **Smart-plug safety cutoff**: per-miner, cut power via a local Tasmota / Shelly / Kasa
  plug or a generic on/off webhook when chip temp exceeds your limit. Turning power back on
  is always manual; local addresses only; each cut is audit-logged. (DB v9, additive.)
- **Firmware-update awareness** (opt-in): checks AxeOS releases on GitHub and flags Bitaxes
  that are behind, with a dashboard banner linking to the release notes. No flashing.

## 0.36.0

- **F2Pool** and **Braiins Pool** added to the pool selector with per-rig correlation.
  F2Pool uses your mining-account name (`api.f2pool.com/bitcoin/{account}`, no token);
  Braiins uses a read-only access token (`Pool-Auth-Token` header). Both endpoints
  verified against their real APIs.
- **NiceHash** appears as "coming soon" (its signed API needs a key+secret; contacts
  nothing yet), alongside Luxor.

## 0.35.0

- **Luxor** appears in the pool selector as "coming soon" — its API isn't verified yet,
  so selecting it contacts nothing and sends no address or key; the card and settings
  say support is on the way. Pick another pool for live stats meanwhile.

## 0.34.0

- **Choose your pool.** The Hi3 Pool card/settings are now a generic "Pool" integration
  with a selector for **Hi3 Pool, Public Pool (web.public-pool.io), CKPool
  (raw.stats.ckpool.org) and OCEAN (api.ocean.xyz)**. Pick your pool, enter your
  address/subaccount (QR-scannable), and the dashboard correlates pool-side workers with
  your local miners per rig. An optional API-key/watcher-token field is provided for
  pools that need one. Each endpoint was verified against the pool's real API — no
  invented routes. (Luxor's GraphQL/API-key integration is planned next.)

## 0.33.0

- **Dedicated Fleet page.** Tap the Fleet card on the dashboard to open a focused view:
  the aggregate summary and trend chart, then every miner's card — without the
  pool/MMP/solo/search sections.
- **About → Supported miners.** New section listing each supported firmware/device and
  exactly what the app does with it.
- **Store** — new ⋮ menu item (above About) linking to the Hi3 merch store.
- Tapping the logo seven times opens a Bitcoin payment page (test link for now).

## 0.32.1

- Payout-address QR scan now accepts only a bare address; a `bitcoin:` URI or one with
  query params is rejected with a prompt to scan the plain address.

## 0.32.0

- **Per-farm refresh interval (5s–1d).** Settings → Monitoring now has a preset picker
  for a global default plus one per farm; the foreground poll cadence follows whichever
  farm you're viewing. (DB migrated to v8, additive.)
- **QR scan for the pool payout address.** A scan icon on the payout field opens an
  offline scanner (ZXing — no Google dependency, nothing leaves the device) and strips
  any `bitcoin:` prefix/params. Adds an optional camera permission (feature not required).
- **About page:** added **Share app** (opens the Android share sheet with
  https://mmp.hi3.cc/hashkit) and **Feature request** (opens https://hi3.cc/contact).
- **Privacy Policy** — new in-app page, the last item in the ⋮ menu, covering local-first
  storage, the opt-in connections, camera-for-QR, and notifications.

## 0.31.0

- **About moved to the ⋮ menu**, and now includes a step-by-step "How to use" guide
  (get on-network → discover → add → farms → read values → control safely → alerts →
  privacy). Removed from Settings.
- **Live Bitcoin** — new ⋮ menu item that opens https://hi3.cc/bitcoin in a fresh
  external browser session.
- **Alerts & notifications are now off by default** — enable them in Setup → Alerts
  when you're ready. Existing installs keep their current setting.

## 0.30.0

- **Auto-scan at launch.** The app now scans your local subnet in the background as
  soon as it opens, so miners on the same network are already on the list by the time
  you reach the dashboard or Add screen. Runs off-screen and survives navigation.
- **Network scan controls** (overflow menu → Network scan): shows this device's current
  LAN IP, lets you change the scan range (CIDR), and start / stop / restart the scan
  with live progress. A toggle turns auto-scan-at-launch on or off.
- **Multiple farms / sites.** Group miners into farms, each with its own scan subnet,
  and mark one as the default (opens on launch). A farm switcher on the dashboard filters
  the view to one site or "All farms". Adding a farm offers an immediate scan of its
  subnet, and discovered miners are tagged to that farm. Deleting a farm keeps its
  miners (they become unassigned) and never loses history. (DB migrated to v7, additive.)
- **Header cleanup.** The top bar now carries only Notifications, Setup and Exit;
  Refresh, Flow view, Farms, Network scan and Schedules moved into an overflow (⋮) menu.

## 0.29.0

- VNish (Antminer) monitoring now includes chip temperature, fans, frequency,
  expected hashrate, ASIC count and — unlike stock Bitmain — **wall power**
  (summed from per-chain `chain_consumption`), so efficiency in J/TH is computed.
  Verified against a real Antminer S21 Pro running Vnish 1.3.4. VNish's `version`
  command errors, so the firmware family is detected from the `stats` Type string.

## 0.28.0

- Stock Bitmain (Antminer) monitoring now includes chip temperature, fans,
  frequency, expected hashrate and ASIC count (verified against an Antminer S21
  Pro). Power is shown as unavailable — Bitmain does not expose it over the
  cgminer API.

## 0.26.0

- Polish batch: first-run onboarding, System/Dark/Light theme, pull-to-refresh
  and dashboard rescan, per-miner sparklines, a home-screen widget, per-category
  notification channels, accessibility descriptions, an in-app logo, and a UI
  smoke test.

## 0.22.0

- Added monitoring for Antminer-class cgminer firmware: stock Bitmain, VNish, and
  LuxOS. Shows hashrate, shares, uptime, and pool. Temperatures, fans, power, and
  controls for these firmwares are pending verification against real units and are not
  shown until confirmed.

## 0.21.0 — first public release

First release of Hi3 Hashkit for download, a local-first Android dashboard for
Bitcoin miners.

**Highlights**
- Live monitoring for Bitaxe/ESP-Miner, Canaan Avalon Nano 3, Braiins OS and
  NerdQAxe — hashrate, temps, power, efficiency, uptime, shares, best difficulty.
- Safe controls: reboot, pool change, fan, and firmware-bounded tuning with rollback
  (Bitaxe); pause/resume and reboot (Canaan Avalon). Every control is confirmed and
  audited; unsupported controls are hidden with a reason.
- Explainable 0–100 health score, alerts with per-miner thresholds and mute, and
  recovery notifications.
- Animated Blockchain → Stratum → Miners flow view with an uplink/latency check, and a
  per-miner live render (fan spins at reported RPM, chips glow by temperature).
- Fleet tools: groups, search, bulk actions, schedules, list/grid/compact layouts.
- Live firmware log streaming with wallet redaction.
- Solo-mining odds, electricity-cost estimates, CSV export, and passphrase-encrypted
  backups.
- App lock (biometric/PIN) and telemetry downsampling for long-term history.
- Optional, read-only Hi3 Pool and Hi3 MMP views (off by default).

**Fixed in 0.21.0**
- Pool comparison now understands stratum-proxy setups: miners that reach the pool
  through a proxy are matched per-rig by their LAN IP where available, and otherwise
  compared as fleet-total vs pool-total — instead of being wrongly reported as
  "not seen by this pool."

**Notes**
- Requires Android 8.0 (API 26) or newer.
- Local-first: talks only to the miners you configure; Hi3 Pool/MMP integrations are
  opt-in and read-only; no account, no ads, no analytics.
