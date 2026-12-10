package hi3.hashkit.discovery

/** CIDR expansion with hard safety bounds for discovery scans. */
object SubnetUtils {

    /** Largest scan permitted by default: /22 = 1022 hosts. */
    const val DEFAULT_MAX_PREFIX = 22

    /** Most hosts one scan may cover across all its ranges (four /22s, or sixteen /24s). */
    const val MAX_TOTAL_HOSTS = 4096

    data class Cidr(val baseIp: String, val prefix: Int) {
        override fun toString(): String = "$baseIp/$prefix"
    }

    /** Outcome of parsing a user-typed list of scan ranges. */
    sealed interface Ranges {
        /** [hosts] is the de-duplicated union of every range, in the order typed. */
        data class Ok(val cidrs: List<Cidr>, val hosts: List<String>) : Ranges
        data object Empty : Ranges
        /** [token] is not a private CIDR or address. */
        data class Invalid(val token: String) : Ranges
        /** [token] is wider than the per-range limit. */
        data class TooLarge(val token: String) : Ranges
        /** The ranges together cover [count] hosts, more than [MAX_TOTAL_HOSTS]. */
        data class TooManyHosts(val count: Int) : Ranges
    }

    /** Split a typed list on commas, semicolons or whitespace. */
    fun splitRanges(input: String): List<String> =
        input.split(',', ';', ' ', '\n', '\t').map { it.trim() }.filter { it.isNotEmpty() }

    /**
     * Parse one or more ranges, e.g. "10.0.0.0/24, 192.168.50.0/24". A bare address is
     * accepted too: one ending in .0 means the /24 it names, any other means that single host.
     * Every range keeps the per-range [maxPrefix] bound and the union is capped at
     * [MAX_TOTAL_HOSTS], so a long list cannot turn into a huge scan.
     */
    fun parseRanges(input: String, maxPrefix: Int = DEFAULT_MAX_PREFIX): Ranges {
        val tokens = splitRanges(input)
        val cidrs = tokens.map { parseRangeToken(it) }
        val invalid = tokens.getOrNull(cidrs.indexOf(null))
        val tooLarge = tokens.zip(cidrs).firstOrNull { (_, cidr) -> cidr != null && cidr.prefix < maxPrefix }?.first
        return when {
            tokens.isEmpty() -> Ranges.Empty
            invalid != null -> Ranges.Invalid(invalid)
            tooLarge != null -> Ranges.TooLarge(tooLarge)
            else -> union(cidrs.filterNotNull().distinct(), maxPrefix)
        }
    }

    /** Tidy a stored list into "a, b" form, or null when it names no range. */
    fun normalizeRanges(csv: String): String? = splitRanges(csv).joinToString(", ").ifBlank { null }

    private fun union(cidrs: List<Cidr>, maxPrefix: Int): Ranges {
        val hosts = LinkedHashSet<String>()
        cidrs.forEach { hosts += expand(it, maxPrefix).orEmpty() }
        return if (hosts.size > MAX_TOTAL_HOSTS) Ranges.TooManyHosts(hosts.size) else Ranges.Ok(cidrs, hosts.toList())
    }

    private fun parseRangeToken(token: String): Cidr? {
        if ('/' in token) return parseCidr(token)
        if (!MinerHostValidator.isPrivateIp(token)) return null
        return if (token.endsWith(".0")) slash24Of(token) else Cidr(token, 32)
    }

    fun parseCidr(input: String): Cidr? {
        val parts = input.trim().split("/")
        if (parts.size != 2) return null
        val prefix = parts[1].toIntOrNull() ?: return null
        if (prefix !in 8..32) return null
        if (!MinerHostValidator.isPrivateIp(parts[0])) return null
        return Cidr(parts[0], prefix)
    }

    /**
     * Expand a CIDR into scannable host addresses (network/broadcast excluded for <31).
     * Returns null when the range exceeds [maxPrefix] — caller must ask the user to
     * explicitly override rather than silently scanning a huge range.
     */
    fun expand(cidr: Cidr, maxPrefix: Int = DEFAULT_MAX_PREFIX): List<String>? {
        if (cidr.prefix < maxPrefix) return null
        val base = ipToLong(cidr.baseIp) ?: return null
        val hostBits = 32 - cidr.prefix
        val network = base and (0xFFFFFFFFL shl hostBits)
        val count = 1L shl hostBits
        val range = when {
            count <= 2 -> network until network + count
            else -> (network + 1) until (network + count - 1)
        }
        return range.map { longToIp(it) }.filter { MinerHostValidator.isAllowedIp(it) }
    }

    /** The /24 containing [ip] — the default scan for the connected network. */
    fun slash24Of(ip: String): Cidr? {
        if (!MinerHostValidator.isPrivateIp(ip)) return null
        val octets = ip.split(".")
        return Cidr("${octets[0]}.${octets[1]}.${octets[2]}.0", 24)
    }

    private fun ipToLong(ip: String): Long? {
        val o = ip.split(".").mapNotNull { it.toIntOrNull() }
        if (o.size != 4 || o.any { it !in 0..255 }) return null
        return (o[0].toLong() shl 24) or (o[1].toLong() shl 16) or (o[2].toLong() shl 8) or o[3].toLong()
    }

    private fun longToIp(v: Long): String =
        "${(v shr 24) and 0xFF}.${(v shr 16) and 0xFF}.${(v shr 8) and 0xFF}.${v and 0xFF}"
}
