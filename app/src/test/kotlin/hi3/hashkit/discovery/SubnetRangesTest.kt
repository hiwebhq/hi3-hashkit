package hi3.hashkit.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubnetRangesTest {

    private fun ok(input: String) = SubnetUtils.parseRanges(input) as SubnetUtils.Ranges.Ok

    @Test
    fun `several ranges separated by commas, spaces or semicolons are all scanned`() {
        val r = ok("10.0.0.0/24, 10.0.1.0/24;192.168.50.0/24  172.16.4.0/30")
        assertEquals(
            listOf("10.0.0.0/24", "10.0.1.0/24", "192.168.50.0/24", "172.16.4.0/30"),
            r.cidrs.map { it.toString() },
        )
        assertEquals(254 * 3 + 2, r.hosts.size)
        assertEquals("10.0.0.1", r.hosts.first())
        assertTrue("10.0.1.254" in r.hosts && "192.168.50.7" in r.hosts && "172.16.4.2" in r.hosts)
    }

    @Test
    fun `overlapping and repeated ranges are probed once`() {
        val r = ok("10.0.0.0/24, 10.0.0.0/24, 10.0.0.0/25")
        assertEquals(254, r.hosts.size)
        assertEquals(r.hosts.size, r.hosts.toSet().size)
    }

    @Test
    fun `a bare address ending in zero is its 24, any other is one host`() {
        assertEquals(254, ok("192.168.1.0").hosts.size)
        assertEquals(listOf("10.0.0.203"), ok("10.0.0.203").hosts)
    }

    @Test
    fun `one bad entry rejects the whole list and names it`() {
        assertEquals(SubnetUtils.Ranges.Empty, SubnetUtils.parseRanges(" , "))
        assertEquals(SubnetUtils.Ranges.Invalid("8.8.8.0/24"), SubnetUtils.parseRanges("10.0.0.0/24, 8.8.8.0/24"))
        assertEquals(SubnetUtils.Ranges.Invalid("lan"), SubnetUtils.parseRanges("lan"))
        assertEquals(SubnetUtils.Ranges.TooLarge("10.0.0.0/16"), SubnetUtils.parseRanges("10.0.1.0/24,10.0.0.0/16"))
    }

    @Test
    fun `the union of ranges is capped`() {
        val five22s = (0 until 5).joinToString(",") { "10.${it}.0.0/22" }
        val result = SubnetUtils.parseRanges(five22s)
        assertEquals(SubnetUtils.Ranges.TooManyHosts(5 * 1022), result)
        assertTrue(SubnetUtils.parseRanges((0 until 4).joinToString(",") { "10.${it}.0.0/22" }) is SubnetUtils.Ranges.Ok)
    }
}

class HoneypotIgnoreListTest {

    @org.junit.After
    fun reset() = MinerHostValidator.setIgnoredIps(emptyList())

    @Test
    fun `parses addresses and reports what is not an address`() {
        val parsed = HoneypotIgnoreList.parse("10.0.0.250, 10.0.0.251\n10.0.0.250; decoy 10.0.0.0/24")
        assertEquals(listOf("10.0.0.250", "10.0.0.251"), parsed.ips)
        assertEquals(listOf("decoy", "10.0.0.0/24"), parsed.invalid)
    }

    @Test
    fun `an ignored address is refused everywhere and dropped from scans`() {
        HoneypotIgnoreList.apply("10.0.0.250")
        assertTrue(MinerHostValidator.isIgnored("10.0.0.250"))
        assertTrue(!MinerHostValidator.isAllowedIp("10.0.0.250"))
        assertEquals(null, MinerHostValidator.resolveAllowed("10.0.0.250"))
        assertTrue(!MinerHostValidator.isAllowedAddress(java.net.InetAddress.getByName("10.0.0.250")))
        val hosts = (SubnetUtils.parseRanges("10.0.0.0/24") as SubnetUtils.Ranges.Ok).hosts
        assertEquals(253, hosts.size)
        assertTrue("10.0.0.250" !in hosts && "10.0.0.249" in hosts)
        // The range itself still parses; only the listed host is left out.
        assertTrue(MinerHostValidator.isAllowedIp("10.0.0.251"))
    }

    @Test
    fun `the HTTP client refuses an ignored literal before connecting`() {
        HoneypotIgnoreList.apply("10.0.0.250")
        val client = okhttp3.OkHttpClient.Builder().addInterceptor(HoneypotGuard).dns(HoneypotGuard).build()
        val error = runCatching {
            client.newCall(okhttp3.Request.Builder().url("http://10.0.0.250/api/system/info").build()).execute()
        }.exceptionOrNull()
        assertTrue(error is java.io.IOException && error.message!!.contains("honeypot ignore list"))
    }
}
