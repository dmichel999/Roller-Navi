// thought up by human, coded by ai
package de.rollernavi.karte

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.rollernavi.daten.Tankstelle
import de.rollernavi.routing.Route
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val STIL_HELL = "https://tiles.openfreemap.org/styles/liberty"
// Own dark style, generated from liberty by scripts/dunkler-kartenstil.py
private const val STIL_DUNKEL_ASSET = "karte_dunkel.json"

// Neutral start view (centre of Germany) until the first location fix arrives
private val START_ANSICHT = LatLng(51.16, 10.45)

@Composable
fun KartenAnsicht(
    modifier: Modifier,
    start: LatLng?,
    ziel: LatLng?,
    zwischen: List<LatLng>,
    route: Route?,
    position: LatLng?,
    peilung: Float,
    folgen: Boolean,
    dunkel: Boolean,
    rollerFarbe: Int,
    positionsSymbol: String,
    /** Incremented by the "my location" button to centre the map once. */
    zentrieren: Int,
    tankstellen: List<Tankstelle>,
    spur: List<LatLng>?,
    radarUrl: String?,
    onLangTipp: (LatLng) -> Unit,
    onTankstelleTipp: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    var karte by remember { mutableStateOf<MapLibreMap?>(null) }
    var stil by remember { mutableStateOf<Style?>(null) }
    val langTipp by rememberUpdatedState(onLangTipp)
    val tankTipp by rememberUpdatedState(onTankstelleTipp)
    val dunklerStil = remember { context.assets.open(STIL_DUNKEL_ASSET).bufferedReader().use { it.readText() } }

    DisposableEffect(lifecycle) {
        val beobachter = LifecycleEventObserver { _, ereignis ->
            when (ereignis) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(beobachter)
        onDispose {
            lifecycle.removeObserver(beobachter)
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            m.cameraPosition = CameraPosition.Builder().target(START_ANSICHT).zoom(5.5).build()
            m.addOnMapLongClickListener { punkt ->
                langTipp(punkt)
                true
            }
            m.addOnMapClickListener { punkt ->
                val p = m.projection.toScreenLocation(punkt)
                val treffer = m.queryRenderedFeatures(RectF(p.x - 30, p.y - 30, p.x + 30, p.y + 30), "tank-kreis")
                val name = treffer.firstOrNull()?.getStringProperty("name")
                if (name != null) tankTipp(name)
                name != null
            }
            karte = m
        }
    }

    LaunchedEffect(karte, dunkel) {
        val m = karte ?: return@LaunchedEffect
        stil = null
        val builder = if (dunkel) Style.Builder().fromJson(dunklerStil) else Style.Builder().fromUri(STIL_HELL)
        m.setStyle(builder) { s ->
            KartenEbenen.einrichten(s)
            stil = s
        }
    }

    LaunchedEffect(stil, rollerFarbe, positionsSymbol) {
        val s = stil ?: return@LaunchedEffect
        val bild = if (positionsSymbol == "roller") rollerVonOben(context, rollerFarbe) else pfeilImKreis(context, rollerFarbe)
        s.addImage("roller", bild)
    }

    LaunchedEffect(zentrieren) {
        val m = karte ?: return@LaunchedEffect
        val p = position ?: return@LaunchedEffect
        if (zentrieren > 0) m.easeCamera(CameraUpdateFactory.newLatLngZoom(p, maxOf(m.cameraPosition.zoom, 15.0)), 600)
    }

    LaunchedEffect(stil, start, ziel, zwischen, route) {
        val s = stil ?: return@LaunchedEffect
        KartenEbenen.aktualisieren(s, start, ziel, zwischen, route)
    }

    LaunchedEffect(stil, tankstellen) {
        val s = stil ?: return@LaunchedEffect
        KartenEbenen.tankstellen(s, tankstellen)
    }

    LaunchedEffect(stil, spur) {
        val s = stil ?: return@LaunchedEffect
        KartenEbenen.spur(s, spur)
    }

    LaunchedEffect(stil, radarUrl) {
        val s = stil ?: return@LaunchedEffect
        KartenEbenen.radar(s, radarUrl)
    }

    LaunchedEffect(stil, position, peilung) {
        val s = stil ?: return@LaunchedEffect
        KartenEbenen.position(s, position, peilung)
    }

    // Jump to the first location fix once
    var ersterOrt by remember { mutableStateOf(true) }
    LaunchedEffect(karte, position) {
        val m = karte ?: return@LaunchedEffect
        val p = position ?: return@LaunchedEffect
        if (ersterOrt && route == null) {
            ersterOrt = false
            m.easeCamera(CameraUpdateFactory.newLatLngZoom(p, 15.0))
        }
    }

    // Navigation: the map follows the position in riding direction
    LaunchedEffect(karte, folgen, position, peilung) {
        val m = karte ?: return@LaunchedEffect
        val p = position ?: return@LaunchedEffect
        if (!folgen) return@LaunchedEffect
        val kamera = CameraPosition.Builder().target(p).zoom(17.0).tilt(45.0).bearing(peilung.toDouble()).build()
        m.easeCamera(CameraUpdateFactory.newCameraPosition(kamera), 900)
    }

    LaunchedEffect(karte, route, spur, folgen) {
        val m = karte ?: return@LaunchedEffect
        if (folgen) return@LaunchedEffect
        val punkte = spur ?: route?.punkte ?: return@LaunchedEffect
        if (punkte.size >= 2) {
            val grenzen = LatLngBounds.Builder().includes(punkte).build()
            m.easeCamera(CameraUpdateFactory.newLatLngBounds(grenzen, 120))
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

/** Position symbol A: coloured disc with white ring and heading arrow (rotated by the map). */
private fun pfeilImKreis(context: Context, farbe: Int): Bitmap = zeichne(context, 44) { c ->
    val weiss = pinsel(android.graphics.Color.WHITE)
    c.drawCircle(24f, 24f, 22f, pinsel(farbe, 0x33))
    c.drawCircle(24f, 24f, 14f, weiss)
    c.drawCircle(24f, 24f, 11.5f, pinsel(farbe))
    c.drawPath(Path().apply { moveTo(24f, 15f); lineTo(30.5f, 31f); lineTo(24f, 27.2f); lineTo(17.5f, 31f); close() }, weiss)
}

/** Position symbol D: the scooter seen from above, pointing in riding direction. */
private fun rollerVonOben(context: Context, farbe: Int): Bitmap = zeichne(context, 52) { c ->
    val f = pinsel(farbe)
    val weiss = pinsel(android.graphics.Color.WHITE)
    val sitz = pinsel(0xFF0B3B4A.toInt())
    c.drawCircle(24f, 24f, 22f, pinsel(farbe, 0x30))
    val lenker = Paint(f).apply { style = Paint.Style.STROKE; strokeWidth = 3.4f; strokeCap = Paint.Cap.ROUND }
    val lenkerRand = Paint(lenker).apply { color = android.graphics.Color.WHITE; strokeWidth = 6f }
    c.drawLine(14f, 12f, 34f, 12f, lenkerRand)
    c.drawLine(14f, 12f, 34f, 12f, lenker)
    fun rund(l: Float, o: Float, r: Float, u: Float, rad: Float, p: Paint) = c.drawRoundRect(RectF(l, o, r, u), rad, rad, p)
    rund(19.5f, 3.5f, 28.5f, 17.5f, 4.5f, weiss)
    rund(21f, 5f, 27f, 16f, 3f, f)
    rund(15.5f, 12.5f, 32.5f, 37.5f, 8.5f, weiss)
    rund(17f, 14f, 31f, 36f, 7f, f)
    rund(20f, 21f, 28f, 32f, 4f, sitz)
    rund(19.5f, 32.5f, 28.5f, 45.5f, 4.5f, weiss)
    rund(21f, 34f, 27f, 44f, 3f, f)
}

private fun pinsel(farbe: Int, alpha: Int = 0xFF) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (farbe and 0x00FFFFFF) or (alpha shl 24) }

/** Draws in a 48x48 unit box scaled to [dp] density-independent pixels. */
private fun zeichne(context: Context, dp: Int, inhalt: (Canvas) -> Unit): Bitmap {
    val px = (dp * context.resources.displayMetrics.density).toInt()
    val bild = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val c = Canvas(bild)
    c.scale(px / 48f, px / 48f)
    inhalt(c)
    return bild
}

private object KartenEbenen {
    private const val BLAU = 0xFF14919B.toInt()
    private const val ORANGE = 0xFFE65100.toInt()
    private const val GRUEN = 0xFF2E8B57.toInt()
    private const val ROT = 0xFFD9486C.toInt()
    private const val GELB = 0xFFC77D00.toInt()
    private const val LILA = 0xFF6366F1.toInt()
    private const val WEISS = 0xFFFFFFFF.toInt()

    fun einrichten(s: Style) {
        listOf("route", "punkte", "position", "tankstellen", "spur").forEach { s.addSource(GeoJsonSource(it)) }
        s.addLayer(
            LineLayer("spur-linie", "spur").withProperties(
                PropertyFactory.lineColor(LILA),
                PropertyFactory.lineWidth(5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            )
        )
        val istVerstoss = Expression.eq(Expression.get("verstoss"), Expression.literal(true))
        s.addLayer(
            LineLayer("route-linie", "route").withProperties(
                PropertyFactory.lineColor(Expression.switchCase(istVerstoss, Expression.color(ORANGE), Expression.color(BLAU))),
                PropertyFactory.lineWidth(Expression.switchCase(istVerstoss, Expression.literal(9f), Expression.literal(6f))),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            )
        )
        s.addLayer(
            CircleLayer("tank-kreis", "tankstellen").withProperties(
                PropertyFactory.circleRadius(7f),
                PropertyFactory.circleColor(GELB),
                PropertyFactory.circleStrokeColor(WEISS),
                PropertyFactory.circleStrokeWidth(2f),
            )
        )
        val typ = Expression.get("typ")
        s.addLayer(
            CircleLayer("punkte-kreis", "punkte").withProperties(
                PropertyFactory.circleRadius(9f),
                PropertyFactory.circleColor(
                    Expression.match(typ, Expression.color(ROT),
                        Expression.stop("start", Expression.color(GRUEN)),
                        Expression.stop("via", Expression.color(LILA)))
                ),
                PropertyFactory.circleStrokeColor(WEISS),
                PropertyFactory.circleStrokeWidth(3f),
            )
        )
        s.addLayer(
            SymbolLayer("position-symbol", "position").withProperties(
                PropertyFactory.iconImage("roller"),
                PropertyFactory.iconRotate(Expression.get("peilung")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            )
        )
    }

    fun position(s: Style, p: LatLng?, peilung: Float) {
        val f = listOfNotNull(p?.let {
            Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)).also { f -> f.addNumberProperty("peilung", peilung) }
        })
        s.getSourceAs<GeoJsonSource>("position")?.setGeoJson(FeatureCollection.fromFeatures(f))
    }

    fun aktualisieren(s: Style, start: LatLng?, ziel: LatLng?, zwischen: List<LatLng>, route: Route?) {
        val linien = mutableListOf<Feature>()
        if (route != null) {
            val teile = route.abschnitte.filter { it.punkte.size >= 2 }
            if (teile.isEmpty() && route.punkte.size >= 2) {
                linien += linie(route.punkte, false)
            } else {
                teile.forEach { linien += linie(it.punkte, it.verstoss != null) }
            }
        }
        s.getSourceAs<GeoJsonSource>("route")?.setGeoJson(FeatureCollection.fromFeatures(linien))

        val punkte = listOfNotNull(start?.let { punkt(it, "start") }, ziel?.let { punkt(it, "ziel") }) +
            zwischen.map { punkt(it, "via") }
        s.getSourceAs<GeoJsonSource>("punkte")?.setGeoJson(FeatureCollection.fromFeatures(punkte))
    }

    fun tankstellen(s: Style, liste: List<Tankstelle>) {
        val f = liste.map { t -> punkt(t.punkt, "tank").also { it.addStringProperty("name", t.name) } }
        s.getSourceAs<GeoJsonSource>("tankstellen")?.setGeoJson(FeatureCollection.fromFeatures(f))
    }

    fun spur(s: Style, punkte: List<LatLng>?) {
        val f = if (punkte != null && punkte.size >= 2) listOf(linie(punkte, false)) else emptyList()
        s.getSourceAs<GeoJsonSource>("spur")?.setGeoJson(FeatureCollection.fromFeatures(f))
    }

    fun radar(s: Style, url: String?) {
        s.getLayer("radar-ebene")?.let { s.removeLayer(it) }
        s.getSource("radar")?.let { s.removeSource(it) }
        if (url == null) return
        val kacheln = TileSet("2.2.0", url)
        // The free radar tiles exist only up to a low zoom level; MapLibre scales them up
        kacheln.setMaxZoom(7f)
        s.addSource(RasterSource("radar", kacheln, 256))
        s.addLayerBelow(RasterLayer("radar-ebene", "radar").withProperties(PropertyFactory.rasterOpacity(0.55f)), "spur-linie")
    }

    private fun linie(punkte: List<LatLng>, verstoss: Boolean): Feature =
        Feature.fromGeometry(LineString.fromLngLats(punkte.map { Point.fromLngLat(it.longitude, it.latitude) }))
            .also { it.addBooleanProperty("verstoss", verstoss) }

    private fun punkt(p: LatLng, typ: String): Feature =
        Feature.fromGeometry(Point.fromLngLat(p.longitude, p.latitude))
            .also { it.addStringProperty("typ", typ) }
}
