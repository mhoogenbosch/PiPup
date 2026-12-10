package nl.rogro82.pipup

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log

/// The Android TV "Watch Next" row (1.1.0-beta.5, #95): the title, episode and poster an app
/// put on the launcher's "Continue watching / Up next" row. For an app that publishes no media
/// session (Plex on a TCL and a SHIELD) it is the only thing that says what is being watched.
///
/// Reading other apps' rows takes READ_TV_LISTINGS, a runtime permission a TV has no prompt
/// for: granted over adb (`install.sh --watch-next`, or ha-pipup's Advanced install). TvProvider
/// then returns the rows of every app that marked them searchable; without it only our own.
/// Only names, numbers, a poster link and times are read. The idea comes from Android TV HA
/// Bridge (CyborgFingers, GPL-3.0); this is our own code against the public TvContract columns.
object WatchNext {
    private const val LOG_TAG = "PiPupWatchNext"
    const val PERMISSION = "android.permission.READ_TV_LISTINGS"
    private val URI: Uri = Uri.parse("content://android.media.tv/watch_next_program")
    private val COLUMNS = arrayOf(
        "package_name", "title", "episode_title", "season_display_number",
        "episode_display_number", "poster_art_uri", "last_playback_position_millis",
        "duration_millis", "watch_next_type", "last_engagement_time_utc_millis"
    )
    /// /state is built on every change and every poll; the provider is asked at most this often
    private const val CACHE_MS = 15_000L

    data class Tile(
        val pkg: String,
        val title: String?,
        val episodeTitle: String?,
        val season: String?,
        val episode: String?,
        val posterUri: String?,
        val positionMs: Long?,
        val durationMs: Long?,
        val type: Int?,
        val engagedAt: Long?
    )

    @Volatile private var cache: Pair<Long, List<Tile>>? = null

    /// Whether PiPup may read the rows of other apps (Android 8+, granted over adb).
    fun granted(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /// The tile [pkg] engaged with last, or null (no grant, no provider, no row).
    fun forPackage(context: Context, pkg: String): Tile? =
        if (!granted(context)) null else pickTile(tiles(context).filter { it.pkg == pkg })

    private fun tiles(context: Context): List<Tile> {
        val now = SystemClock.elapsedRealtime()
        cache?.let { (at, list) -> if (now - at < CACHE_MS) return list }
        val list = try {
            // no selection: TvProvider refuses one from an app without ACCESS_ALL_EPG_DATA
            context.contentResolver.query(URI, COLUMNS, null, null, null)?.use { c ->
                fun str(i: Int) = if (i < 0 || c.isNull(i)) null else c.getString(i)?.takeIf { it.isNotBlank() }
                fun long(i: Int) = if (i < 0 || c.isNull(i)) null else c.getLong(i)
                val idx = COLUMNS.map { c.getColumnIndex(it) }
                buildList {
                    while (c.moveToNext()) {
                        val pkg = str(idx[0]) ?: continue
                        add(Tile(pkg, str(idx[1]), str(idx[2]), str(idx[3]), str(idx[4]), str(idx[5]),
                            long(idx[6])?.takeIf { it > 0 }, long(idx[7])?.takeIf { it > 0 },
                            long(idx[8])?.toInt(), long(idx[9])?.takeIf { it > 0 }))
                    }
                }
            } ?: emptyList()
        } catch (ex: Throwable) {
            // no TvProvider (Fire OS), or the grant went away
            Log.w(LOG_TAG, "reading Watch Next failed: ${ex.message}")
            emptyList()
        }
        cache = now to list
        return list
    }

    /// The `watchNext` object in /media and /state.media.
    fun asMap(tile: Tile): Map<String, Any?> = linkedMapOf(
        "package" to tile.pkg,
        "title" to tile.title,
        "episodeTitle" to tile.episodeTitle,
        "season" to tile.season,
        "episode" to tile.episode,
        "positionMs" to tile.positionMs,
        "durationMs" to tile.durationMs,
        "type" to watchNextTypeName(tile.type),
        "engagedAt" to tile.engagedAt?.let { isoUtc(it) },
        "artKey" to tile.posterUri?.let { posterKey(tile.pkg, it) }
    )
}

/// The tile an app engaged with last: what it put on the row most recently. Null for none.
internal fun pickTile(tiles: List<WatchNext.Tile>): WatchNext.Tile? =
    tiles.maxByOrNull { it.engagedAt ?: 0L }

/// TvContract.WatchNextPrograms.WATCH_NEXT_TYPE_*: 0 continue, 1 next, 2 new, 3 watchlist.
internal fun watchNextTypeName(type: Int?): String? = when (type) {
    0 -> "continue"
    1 -> "next"
    2 -> "new"
    3 -> "watchlist"
    else -> null
}

/// Changes with the poster, so Home Assistant fetches a new picture only when it changed.
internal fun posterKey(pkg: String, posterUri: String): String =
    Integer.toHexString("$pkg|$posterUri".hashCode())
