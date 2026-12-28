package org.inclusiv.acceso

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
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
        buildUi()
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
        root.addView(label("InclusivAcceso", 28f).apply { typeface = Typeface.DEFAULT_BOLD; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE })
        root.addView(label("Lugares accesibles cerca de ti", 16f))
        val tabs = LinearLayout(this)
        root.addView(tabs)
        tabs.addView(button("Explorar") { favoritesOnly = false; buildUi() }, LinearLayout.LayoutParams(0, -2, 1f))
        tabs.addView(button("Favoritos") { favoritesOnly = true; buildUi() }, LinearLayout.LayoutParams(0, -2, 1f))
        if (!favoritesOnly) {
            root.addView(button("Usar mi ubicación") { locate() })
            root.addView(button(if (fullOnly) "Filtro: acceso completo" else "Filtro: todos los accesos") {
                fullOnly = !fullOnly; buildUi()
            })
        }
        search = EditText(this).apply {
            hint = "Buscar por nombre o tipo"; textSize = 16f; isSingleLine = true
            setTextColor(ink); setHintTextColor(Color.DKGRAY)
        }
        root.addView(search)
        status = label(if (favoritesOnly) "Guardados en este dispositivo" else if (location == null)
            "Activa tu ubicación para buscar en un radio de 3 km." else "Resultados cercanos", 15f)
        status.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        root.addView(status)
        val scroll = ScrollView(this)
        list = column()
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(label("Datos © colaboradores de OpenStreetMap", 13f))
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
        status.text = "Obteniendo ubicación…"
        val provider = providers.firstOrNull { it == LocationManager.NETWORK_PROVIDER }
            ?: providers.firstOrNull { it == LocationManager.GPS_PROVIDER }
        if (provider == null) { status.text = "Activa la ubicación del dispositivo."; return }
        runCatching {
            if (android.os.Build.VERSION.SDK_INT < 30) { status.text = "Activa la ubicación y vuelve a intentarlo."; return }
            manager.getCurrentLocation(provider, null, mainExecutor) { result ->
                if (!isDestroyed) {
                    if (result == null) status.text = "No se pudo obtener la ubicación. Inténtalo de nuevo."
                    else { location = result; fetch(result) }
                }
            }
        }.onFailure { status.text = "No se pudo obtener la ubicación." }
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 10) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) locate()
            else status.text = "Sin permiso de ubicación no se pueden buscar lugares cercanos."
        }
    }
    private fun fetch(loc: Location) {
        val ticket = ++generation
        status.text = "Buscando lugares accesibles…"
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
                                .firstNotNullOfOrNull { t.optString(it).takeIf(String::isNotBlank) } ?: "lugar"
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
                    if (!favoritesOnly) status.text = if (places.isEmpty()) "No se encontraron lugares con datos de acceso." else "${places.size} lugares encontrados · 3 km"
                    render()
                }.onFailure { if (!favoritesOnly) status.text = "No se pudo consultar el mapa. Revisa la conexión e inténtalo de nuevo." }
            }
        }
    }
    private fun distance(p: Place): Float {
        val loc = location ?: return Float.MAX_VALUE
        val out = FloatArray(1)
        Location.distanceBetween(loc.latitude, loc.longitude, p.lat, p.lon, out)
        return out[0]
    }
    private fun accessText(p: Place) = PlaceRules.accessText(p.access)
    private fun render() {
        list.removeAllViews()
        val term = search.text.toString().trim()
        val items = (if (favoritesOnly) favorites.values.toList() else places)
            .filter { PlaceRules.matches(it, term, !favoritesOnly && fullOnly) }
        if (items.isEmpty()) {
            list.addView(label(if (favoritesOnly) "No hay favoritos para mostrar." else "No hay resultados para mostrar.", 16f))
        }
        for (p in items) {
            val card = column().apply {
                background = box(Color.WHITE); setPadding(dp(14), dp(10), dp(14), dp(10))
            }
            val title = label(p.name, 20f).apply { typeface = Typeface.DEFAULT_BOLD }
            card.addView(title)
            card.addView(label("${p.kind} · ${accessText(p)}", 15f))
            if (location != null) card.addView(label(if (distance(p) < 1000) "${distance(p).toInt()} m" else "%.1f km".format(distance(p) / 1000), 14f))
            card.addView(button("Ver detalles") { details(p) })
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }
    }
    private fun details(p: Place) {
        val message = listOf(p.kind, accessText(p), p.address, p.note,
            "Información colaborativa. Confirma las condiciones de acceso antes de desplazarte.")
            .filter { it.isNotBlank() }.joinToString("\n\n")
        AlertDialog.Builder(this).setTitle(p.name).setMessage(message)
            .setPositiveButton("Indicaciones") { _, _ ->
                val uri = Uri.parse("geo:${p.lat},${p.lon}?q=${p.lat},${p.lon}(${Uri.encode(p.name)})")
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }.onFailure {
                    Toast.makeText(this, "No hay una aplicación de mapas disponible.", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(if (favorites.containsKey(p.id)) "Quitar favorito" else "Guardar favorito") { _, _ ->
                if (favorites.containsKey(p.id)) favorites.remove(p.id) else favorites[p.id] = p
                val a = JSONArray(); favorites.values.forEach { a.put(it.json()) }
                prefs.edit().putString("favorites", a.toString()).apply()
                render()
            }.setNeutralButton("Cerrar", null).show()
    }
    override fun onDestroy() { generation++; executor.shutdownNow(); super.onDestroy() }
}
