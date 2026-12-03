package nl.rogro82.pipup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/// 1.1.0-beta.5 (#95): the pure parts of the Watch Next tile.
class WatchNextTest {

    private fun tile(title: String, engagedAt: Long?) =
        WatchNext.Tile("com.plexapp.android", title, null, null, null, null, null, null, 0, engagedAt)

    @Test
    fun theTileEngagedWithLastIsPicked() {
        val picked = pickTile(listOf(tile("old", 1_000), tile("new", 5_000), tile("none", null)))
        assertEquals("new", picked?.title)
    }

    @Test
    fun noTilesNothingPicked() {
        assertNull(pickTile(emptyList()))
    }

    @Test
    fun typesHaveNames() {
        assertEquals("continue", watchNextTypeName(0))
        assertEquals("next", watchNextTypeName(1))
        assertEquals("new", watchNextTypeName(2))
        assertEquals("watchlist", watchNextTypeName(3))
        assertNull(watchNextTypeName(null))
        assertNull(watchNextTypeName(9))
    }

    @Test
    fun posterKeyFollowsThePoster() {
        val a = posterKey("com.plexapp.android", "https://x/a.jpg")
        assertEquals(a, posterKey("com.plexapp.android", "https://x/a.jpg"))
        assertNotEquals(a, posterKey("com.plexapp.android", "https://x/b.jpg"))
    }
}
