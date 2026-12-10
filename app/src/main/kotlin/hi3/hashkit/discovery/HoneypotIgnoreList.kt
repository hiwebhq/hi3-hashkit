package hi3.hashkit.discovery

import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.Response

/**
 * The user's list of decoy addresses ("honeypots"): devices that are not miners and raise an
 * alarm when anything connects to them. The list is typed in Settings as IPv4 addresses
 * separated by commas, spaces or new lines, and enforced by [MinerHostValidator].
 */
object HoneypotIgnoreList {

    data class Parsed(val ips: List<String>, val invalid: List<String>)

    fun parse(text: String): Parsed {
        val (ips, invalid) = text.split(',', ';', ' ', '\n', '\t')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .partition { MinerHostValidator.parseIpv4(it) != null }
        return Parsed(ips, invalid)
    }

    /** Make [text] the enforced list. Entries that are not IPv4 addresses are skipped. */
    fun apply(text: String) = MinerHostValidator.setIgnoredIps(parse(text).ips)
}

/**
 * Keeps OkHttp away from ignored addresses *before* a socket is opened: requests to an ignored
 * IP literal are refused, and hostnames lose any ignored address from their DNS answer.
 */
object HoneypotGuard : Interceptor, Dns {

    override fun intercept(chain: Interceptor.Chain): Response {
        val host = chain.request().url.host
        if (MinerHostValidator.isIgnored(host)) throw IOException("$host is on the honeypot ignore list")
        return chain.proceed(chain.request())
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val all = Dns.SYSTEM.lookup(hostname)
        val kept = all.filterNot { MinerHostValidator.isIgnored(it.hostAddress.orEmpty()) }
        if (kept.isEmpty()) throw UnknownHostException("$hostname is on the honeypot ignore list")
        return kept
    }
}
