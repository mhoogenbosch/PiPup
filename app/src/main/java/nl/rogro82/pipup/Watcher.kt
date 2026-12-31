package nl.rogro82.pipup

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.provider.Settings
import android.util.Log

/// TV state push: system properties and settings keys to watch.
///
/// The list is set over adb only ([ControlConfigReceiver], SET_WATCH): `/state` has no login, so
/// nothing on the LAN may choose what it shows. Empty until someone sets it, and nothing
/// vendor-specific is compiled in. A change is pushed as event `watch` with `key`,
/// `old` and `new`; `/state.watch` holds every current value, so a controller that
/// reconnects reads them all at once.
///
/// Settings keys have a change callback (a ContentObserver per key). System properties
/// have none an app can use, so they are read in-process every [PROP_POLL_MS], and only
/// while at least one property is watched; a read that returns the same value pushes
/// nothing.
object Watch {
    enum class Kind(val prefix: String) { PROP("prop"), SYSTEM("system"), SECURE("secure"), GLOBAL("global") }

    data class Key(val kind: Kind, val name: String) {
        /// As in the list, e.g. `prop:sys.tcl.inputid`: key of `/state.watch`.
        val id: String get() = "${kind.prefix}:$name"
    }

    const val MAX_KEYS = 32
    const val PROP_POLL_MS = 500L
    private val NAME = Regex("[A-Za-z0-9._-]{1,128}")

    private const val PREFS_NAME = "pipup_control"
    private const val KEY_WATCH = "watch"
    /// Set by the running service: the stored list changed.
    @Volatile var onListChanged: (() -> Unit)? = null

    /// Device-protected storage, like the other adb-set lists: readable before the first unlock.
    private fun prefs(context: Context) =
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            context.applicationContext.createDeviceProtectedStorageContext()
        else context.applicationContext)
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /// The stored list. One that no longer parses watches nothing.
    fun stored(context: Context): List<Key> =
        runCatching { parse(prefs(context).getString(KEY_WATCH, null)) }.getOrDefault(emptyList())

    /// Stores a list and starts it; false = refused, nothing changed.
    fun set(context: Context, spec: String?): Boolean {
        val keys = try { parse(spec) } catch (ex: IllegalArgumentException) { return false }
        prefs(context).edit().putString(KEY_WATCH, keys.joinToString(",") { it.id }).commit()
        onListChanged?.invoke()
        return true
    }

    /// Comma list of `<kind>:<name>`; empty or null = watch nothing. Throws
    /// IllegalArgumentException on a bad entry.
    fun parse(spec: String?): List<Key> {
        if (spec.isNullOrBlank()) return emptyList()
        val keys = spec.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { entry ->
            val prefix = entry.substringBefore(':', "")
            val name = entry.substringAfter(':', "")
            val kind = Kind.values().firstOrNull { it.prefix == prefix.lowercase() }
                ?: throw IllegalArgumentException("watch entry '$entry' must start with prop:, system:, secure: or global:")
            if (!NAME.matches(name)) throw IllegalArgumentException("watch entry '$entry' has an invalid name")
            Key(kind, name)
        }.distinct()
        if (keys.size > MAX_KEYS) throw IllegalArgumentException("watch takes at most $MAX_KEYS entries")
        return keys
    }

    /// Current values by key id; [update] answers whether a value changed.
    class Values {
        private val values = LinkedHashMap<String, String?>()
        private val known = HashSet<String>()

        /// Stores [value]; returns the old value when it changed, wrapped so a change
        /// from null can be told apart from no change. The first read of a key is
        /// not a change: the controller reads it from `/state.watch`.
        @Synchronized
        fun update(id: String, value: String?): Change? {
            if (id !in known) {
                known.add(id)
                values[id] = value
                return null
            }
            val old = values[id]
            if (old == value) return null
            values[id] = value
            return Change(id, old, value)
        }

        @Synchronized
        fun snapshot(): Map<String, String?> = LinkedHashMap(values)

        @Synchronized
        fun clear() { values.clear(); known.clear() }
    }

    data class Change(val id: String, val old: String?, val new: String?)
}

/// Runs a watch list on the device. All callbacks run on [handler]'s thread.
class Watcher(
    private val context: Context,
    private val handler: Handler,
    private val onChange: (Watch.Change) -> Unit
) {
    private val values = Watch.Values()
    private val observers = mutableListOf<ContentObserver>()
    @Volatile var keys: List<Watch.Key> = emptyList()
        private set
    /// Last read error per key id (a TCL framework field refuses an app: SecurityException).
    private val errors = java.util.concurrent.ConcurrentHashMap<String, String>()

    private val propPoll = object : Runnable {
        override fun run() {
            keys.filter { it.kind == Watch.Kind.PROP }.forEach { read(it) }
            handler.postDelayed(this, Watch.PROP_POLL_MS)
        }
    }

    /// Replace the watch list. Call on [handler]'s thread.
    fun start(newKeys: List<Watch.Key>) {
        stop()
        keys = newKeys
        val resolver = context.contentResolver
        for (key in newKeys) {
            val uri = settingsUri(key)
            if (uri == null) {
                read(key)
                continue
            }
            val observer = object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean, uri: Uri?) { read(key) }
            }
            observeAndRead(
                observe = {
                    resolver.registerContentObserver(uri, false, observer)
                    observers.add(observer)
                },
                read = { read(key) },
                onFailure = { errors[key.id] = it.message ?: it.javaClass.simpleName }
            )
        }
        if (newKeys.any { it.kind == Watch.Kind.PROP }) handler.postDelayed(propPoll, Watch.PROP_POLL_MS)
    }

    fun stop() {
        handler.removeCallbacks(propPoll)
        val resolver = context.contentResolver
        observers.forEach { runCatching { resolver.unregisterContentObserver(it) } }
        observers.clear()
        values.clear()
        errors.clear()
        keys = emptyList()
    }

    /// For `/state.watch`: values by key id, plus `errors` when a key cannot be read.
    fun state(): Map<String, Any?> = mapOf(
        // the stored list, not the running one: that is empty while the service starts or stops,
        // and a controller must not take that for a cleared list
        "keys" to Watch.stored(context).map { it.id },
        "values" to values.snapshot(),
        "errors" to HashMap(errors).takeIf { it.isNotEmpty() }
    )

    private fun read(key: Watch.Key) {
        if (key !in keys) return // an observer call that was still waiting when the list changed
        val value = try {
            readValue(context.contentResolver, key).also { errors.remove(key.id) }
        } catch (ex: Throwable) {
            errors[key.id] = ex.message ?: ex.javaClass.simpleName
            null
        }
        values.update(key.id, value)?.let(onChange)
    }

    private fun settingsUri(key: Watch.Key): Uri? = when (key.kind) {
        Watch.Kind.PROP -> null
        Watch.Kind.SYSTEM -> Settings.System.getUriFor(key.name)
        Watch.Kind.SECURE -> Settings.Secure.getUriFor(key.name)
        Watch.Kind.GLOBAL -> Settings.Global.getUriFor(key.name)
    }

    private fun readValue(resolver: ContentResolver, key: Watch.Key): String? = when (key.kind) {
        Watch.Kind.PROP -> systemProperty(key.name)
        Watch.Kind.SYSTEM -> Settings.System.getString(resolver, key.name)
        Watch.Kind.SECURE -> Settings.Secure.getString(resolver, key.name)
        Watch.Kind.GLOBAL -> Settings.Global.getString(resolver, key.name)
    }

    companion object {
        private const val LOG_TAG = "PiPupWatch"

        private val getProp: java.lang.reflect.Method? = try {
            Class.forName("android.os.SystemProperties").getMethod("get", String::class.java)
        } catch (ex: Throwable) {
            Log.w(LOG_TAG, "SystemProperties not reachable: ${ex.message}")
            null
        }

        /// `android.os.SystemProperties.get` is hidden API, read by reflection; an empty
        /// answer means unset (or not readable by an app: SELinux gives no error then).
        fun systemProperty(name: String): String? {
            val method = getProp ?: throw IllegalStateException("SystemProperties not reachable")
            return (method.invoke(null, name) as? String)?.takeIf { it.isNotEmpty() }
        }
    }
}

/// Observe a value and do its first read. The observer goes first: a change between the two
/// is then in the read, not lost. A key that cannot be observed is still read once;
/// [onFailure] comes last, because a good read clears the key's error.
internal fun observeAndRead(observe: () -> Unit, read: () -> Unit, onFailure: (Throwable) -> Unit) {
    val failure = runCatching(observe).exceptionOrNull()
    read()
    failure?.let(onFailure)
}
