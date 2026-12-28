package org.inclusiv.acceso

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.res.Configuration
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.Locale

data class Place(val id: String, val name: String, val kind: String, val access: String,
                 val lat: Double, val lon: Double, val address: String, val note: String) {
    fun json() = JSONObject().put("id", id).put("name", name).put("kind", kind)
        .put("access", access).put("lat", lat).put("lon", lon).put("address", address).put("note", note)
    companion object {
        fun parse(o: JSONObject) = Place(o.getString("id"), o.getString("name"), o.getString("kind"),
            o.optString("access", "unknown"), o.getDouble("lat"), o.getDouble("lon"),
            o.optString("address"), o.optString("note"))
    }
}

class MainActivity : Activity() {
    override fun attachBaseContext(newBase: Context) {
        val settings = newBase.getSharedPreferences("language_settings", Context.MODE_PRIVATE)
        val defaultLanguage = if (Locale.getDefault().language == "en") "en" else "es"
        val language = settings.getString("language", defaultLanguage) ?: defaultLanguage
        val configuration = Configuration(newBase.resources.configuration)
        configuration.setLocale(Locale(language))
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }
    private fun chooseLanguage() {
        AlertDialog.Builder(this).setTitle(R.string.language_title)
            .setItems(arrayOf("Español", "English")) { _, index ->
                getSharedPreferences("language_settings", MODE_PRIVATE).edit()
                    .putString("language", if (index == 0) "es" else "en").apply()
                recreate()
            }.setNegativeButton(R.string.close, null).show()
    }
    private val teal = Color.rgb(0, 107, 96)
    private val ink = Color.rgb(18, 60, 57)
    private val bg = Color.rgb(244, 248, 246)
    private val executor = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("places", MODE_PRIVATE) }
    private lateinit var root: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var search: EditText
    private var location: Location? = null
    private var places = emptyList<Place>()
    private var favorites = mutableMapOf<String, Place>()
    private var favoritesOnly = false
    private var fullOnly = false
    private var generation = 0
    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
    private fun box(color: Int, radius: Int = 14) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun label(s: String, size: Float, color: Int = ink) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color)
        setPadding(0, dp(4), 0, dp(4))
    }
    private fun button(s: String, action: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; minHeight = dp(48)
        setOnClickListener { action() }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            val a = JSONArray(prefs.getString("favorites", "[]"))
            for (i in 0 until a.length()) { val p = Place.parse(a.getJSONObject(i)); favorites[p.id] = p }
        }
        if (savedInstanceState != null) {
            favoritesOnly = savedInstanceState.getBoolean("favoritesOnly")
            fullOnly = savedInstanceState.getBoolean("fullOnly")
            location = savedInstanceState.getParcelable("location")
            runCatching {
                val a = JSONArray(savedInstanceState.getString("places", "[]"))
                places = (0 until a.length()).map { Place.parse(a.getJSONObject(it)) }
            }
        }
        buildUi()
        if (savedInstanceState != null) search.setText(savedInstanceState.getString("query", ""))
    }
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("favoritesOnly", favoritesOnly)
        outState.putBoolean("fullOnly", fullOnly)
        outState.putParcelable("location", location)
        outState.putString("query", search.text.toString())
        val a = JSONArray()
        places.forEach { a.put(it.json()) }
        outState.putString("places", a.toString())
    }
    private fun buildUi() {
        root = column().apply { setBackgroundColor(bg); setPadding(dp(18), dp(12), dp(18), 0) }
        setContentView(root)
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                v.setPadding(dp(18) + bars.left, dp(12) + bars.top, dp(18) + bars.right, bars.bottom)
                insets
            }
        }
        val header = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        header.addView(label("InclusivAcceso", 26f).apply { typeface = Typeface.DEFAULT_BOLD },
            LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(button(getString(R.string.language)) { chooseLanguage() })
        root.addView(header)
        root.addView(label(getString(R.string.subtitle), 16f))
        val tabs = LinearLayout(this)
        root.addView(tabs)
        tabs.addView(button(getString(R.string.explore)) { favoritesOnly = false; buildUi() }, LinearLayout.LayoutParams(0, -2, 1f))
        tabs.addView(button(getString(R.string.favorites)) { favoritesOnly = true; buildUi() }, LinearLayout.LayoutParams(0, -2, 1f))
        if (!favoritesOnly) {
            root.addView(button(getString(R.string.location)) { locate() })
            root.addView(button(if (fullOnly) getString(R.string.filter_full) else getString(R.string.filter_all)) {
                fullOnly = !fullOnly; buildUi()
            })
        }
        search = EditText(this).apply {
            hint = getString(R.string.search); textSize = 16f; isSingleLine = true
            setTextColor(ink); setHintTextColor(Color.DKGRAY)
        }
        root.addView(search)
        status = label(if (favoritesOnly) getString(R.string.saved) else if (location == null)
            getString(R.string.location_prompt) else getString(R.string.nearby), 15f)
        status.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        root.addView(status)
        val scroll = ScrollView(this)
        list = column()
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(label(getString(R.string.attribution), 13f))
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render() }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        render()
    }
    private fun locate() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 10)
            return
        }
        val manager = getSystemService(LocationManager::class.java)
        val providers = manager.getProviders(true)
        val last = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .filter { System.currentTimeMillis() - it.time < 300000 }.maxByOrNull { it.time }
        if (last != null) { location = last; fetch(last); return }
        status.text = getString(R.string.locating)
        val provider = providers.firstOrNull { it == LocationManager.NETWORK_PROVIDER }
            ?: providers.firstOrNull { it == LocationManager.GPS_PROVIDER }
        if (provider == null) { status.text = getString(R.string.enable_location); return }
        runCatching {
            if (android.os.Build.VERSION.SDK_INT < 30) { status.text = "Activa la ubicación y vuelve a intentarlo."; return }
            manager.getCurrentLocation(provider, null, mainExecutor) { result ->
                if (!isDestroyed) {
                    if (result == null) status.text = getString(R.string.location_retry)
                    else { location = result; fetch(result) }
                }
            }
        }.onFailure { status.text = getString(R.string.location_failed) }
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 10) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) locate()
            else status.text = getString(R.string.permission_denied)
        }
    }
    private fun fetch(loc: Location) {
        val ticket = ++generation
        status.text = getString(R.string.searching)
        executor.execute {
            val result = runCatching {
                val query = """[out:json][timeout:20];nwr(around:3000,${loc.latitude},${loc.longitude})["wheelchair"~"^(yes|limited)$"];out center 300;"""
                val connection = URL("https://overpass-api.de/api/interpreter").openConnection() as HttpURLConnection
                try {
                    connection.requestMethod = "POST"; connection.doOutput = true
                    connection.connectTimeout = 15000; connection.readTimeout = 30000
                    connection.setRequestProperty("User-Agent", "InclusivAcceso/1.0 Android")
                    connection.outputStream.use { it.write(("data=" + URLEncoder.encode(query, "UTF-8")).toByteArray()) }
                    val json = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
                    val elements = json.getJSONArray("elements")
                    (0 until elements.length()).mapNotNull { i ->
                        runCatching {
                            val e = elements.getJSONObject(i)
                            val t = e.getJSONObject("tags")
                            val c = e.optJSONObject("center") ?: e
                            val kind = listOf("amenity", "shop", "tourism", "leisure", "healthcare", "railway")
                                .firstNotNullOfOrNull { t.optString(it).takeIf(String::isNotBlank) } ?: "place"
                            Place(e.getString("type") + "/" + e.getLong("id"), t.optString("name").ifBlank { kind.replace('_', ' ') },
                                kind.replace('_', ' '), t.optString("wheelchair", "unknown"), c.getDouble("lat"), c.getDouble("lon"),
                                listOf(t.optString("addr:street"), t.optString("addr:housenumber"), t.optString("addr:city"))
                                    .filter { it.isNotBlank() }.joinToString(" "), t.optString("wheelchair:description"))
                        }.getOrNull()
                    }
                } finally { connection.disconnect() }
            }
            runOnUiThread {
                if (isDestroyed || ticket != generation) return@runOnUiThread
                result.onSuccess {
                    places = it.sortedBy { p -> distance(p) }
                    if (!favoritesOnly) status.text = if (places.isEmpty()) getString(R.string.no_access_data) else getString(R.string.results_count, places.size)
                    render()
                }.onFailure { if (!favoritesOnly) status.text = getString(R.string.network_error) }
            }
        }
    }
    private fun distance(p: Place): Float {
        val loc = location ?: return Float.MAX_VALUE
        val out = FloatArray(1)
        Location.distanceBetween(loc.latitude, loc.longitude, p.lat, p.lon, out)
        return out[0]
    }
    private fun accessText(p: Place) = getString(when (p.access) {
        "yes" -> R.string.access_yes
        "limited" -> R.string.access_limited
        "no" -> R.string.access_no
        else -> R.string.access_unknown
    })
    private fun kindLabel(kind: String): String {
        val id = when (kind.lowercase(Locale.ROOT)) {
            "hospital" -> R.string.kind_hospital
            "pharmacy" -> R.string.kind_pharmacy
            "cafe" -> R.string.kind_cafe
            "restaurant" -> R.string.kind_restaurant
            "supermarket" -> R.string.kind_supermarket
            "library" -> R.string.kind_library
            "toilets" -> R.string.kind_toilets
            "park" -> R.string.kind_park
            "clinic" -> R.string.kind_clinic
            "doctors" -> R.string.kind_doctors
            "bank" -> R.string.kind_bank
            "bus stop" -> R.string.kind_bus_stop
            "museum" -> R.string.kind_museum
            "theatre" -> R.string.kind_theatre
            "place", "lugar" -> R.string.kind_place
            else -> return kind
        }
        return getString(id)
    }
    private fun displayName(p: Place) = if (p.name == p.kind) kindLabel(p.kind) else p.name
    private fun render() {
        list.removeAllViews()
        val term = search.text.toString().trim()
        val items = (if (favoritesOnly) favorites.values.toList() else places)
            .filter { p ->
                PlaceRules.matches(p, term, !favoritesOnly && fullOnly) ||
                    PlaceRules.matches(p.copy(kind = kindLabel(p.kind)), term, !favoritesOnly && fullOnly)
            }
        if (items.isEmpty()) {
            list.addView(label(if (favoritesOnly) getString(R.string.empty_favorites) else getString(R.string.empty_results), 16f))
        }
        for (p in items) {
            val card = column().apply {
                background = box(Color.WHITE); setPadding(dp(14), dp(10), dp(14), dp(10))
            }
            val title = label(displayName(p), 20f).apply { typeface = Typeface.DEFAULT_BOLD }
            card.addView(title)
            card.addView(label("${kindLabel(p.kind)} · ${accessText(p)}", 15f))
            if (location != null) card.addView(label(if (distance(p) < 1000) "${distance(p).toInt()} m" else "%.1f km".format(distance(p) / 1000), 14f))
            card.addView(button(getString(R.string.details)) { details(p) })
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }
    }
    private fun details(p: Place) {
        val message = listOf(kindLabel(p.kind), accessText(p), p.address, p.note,
            getString(R.string.confirm_access))
            .filter { it.isNotBlank() }.joinToString("\n\n")
        AlertDialog.Builder(this).setTitle(displayName(p)).setMessage(message)
            .setPositiveButton(getString(R.string.directions)) { _, _ ->
                val uri = Uri.parse("geo:${p.lat},${p.lon}?q=${p.lat},${p.lon}(${Uri.encode(p.name)})")
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }.onFailure {
                    Toast.makeText(this, getString(R.string.no_maps), Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(if (favorites.containsKey(p.id)) getString(R.string.remove_favorite) else getString(R.string.save_favorite)) { _, _ ->
                if (favorites.containsKey(p.id)) favorites.remove(p.id) else favorites[p.id] = p
                val a = JSONArray(); favorites.values.forEach { a.put(it.json()) }
                prefs.edit().putString("favorites", a.toString()).apply()
                render()
            }.setNeutralButton(getString(R.string.close), null).show()
    }
    override fun onDestroy() { generation++; executor.shutdownNow(); super.onDestroy() }
}
