package hi3.hashkit.ui.dashboard

import hi3.hashkit.data.db.MinerEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class FarmViewTest {

    private fun miner(id: Long, farmId: Long?, isDemo: Boolean = false) = MinerEntity(
        id = id, stableKey = "mac:$id", adapterType = "espminer", name = "m$id", host = "10.0.0.$id", port = 80,
        macAddress = null, serialNumber = null, hostname = null, manufacturer = null, model = null,
        boardVersion = null, asicModel = null, firmwareFamily = null, firmwareVersion = null,
        groupName = null, location = null, notes = null, tagsCsv = "", farmId = farmId,
        expectedHashrateGhs = null, isDemo = isDemo, createdAtEpochMs = 0, lastSeenAtEpochMs = null,
    )

    private val fleet = listOf(
        miner(1, farmId = 7), miner(2, farmId = 7), miner(3, farmId = 9), miner(4, farmId = null),
        miner(5, farmId = null, isDemo = true),
    )

    @Test
    fun `all farms shows everything and hides nothing`() {
        val r = FarmView.filter(fleet, activeFarm = -1, showAll = false, demoMode = false)
        assertEquals(listOf(1L, 2L, 3L, 4L), r.visible.map { it.id })
        assertEquals(0, r.hidden)
    }

    @Test
    fun `an active farm hides other farms and unassigned miners and counts them`() {
        val r = FarmView.filter(fleet, activeFarm = 7, showAll = false, demoMode = false)
        assertEquals(listOf(1L, 2L), r.visible.map { it.id })
        assertEquals(2, r.hidden)
    }

    @Test
    fun `show all lifts the filter without counting anything hidden`() {
        val r = FarmView.filter(fleet, activeFarm = 7, showAll = true, demoMode = false)
        assertEquals(listOf(1L, 2L, 3L, 4L), r.visible.map { it.id })
        assertEquals(0, r.hidden)
    }

    @Test
    fun `demo miners follow demo mode and are never counted as hidden`() {
        val r = FarmView.filter(fleet, activeFarm = 7, showAll = false, demoMode = true)
        assertEquals(listOf(1L, 2L, 5L), r.visible.map { it.id })
        assertEquals(2, r.hidden)
    }
}
