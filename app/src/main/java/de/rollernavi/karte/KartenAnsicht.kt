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
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.rollernavi.R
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
// Unofficial dark style of OpenFreeMap
private const val STIL_DUNKEL = "https://tiles.openfreemap.org/styles/dark"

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
        m.setStyle(Style.Builder().fromUri(if (dunkel) STIL_DUNKEL else STIL_HELL)) { s ->
            KartenEbenen.einrichten(s)
            stil = s
        }
    }

    LaunchedEffect(stil, rollerFarbe) {
        val s = stil ?: return@LaunchedEffect
        s.addImage("roller", rollerBild(context, rollerFarbe))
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

/** Position symbol: coloured disc with a white scooter and a heading tip, rotated by the map. */
private fun rollerBild(context: Context, farbe: Int): Bitmap {
    val d = context.resources.displayMetrics.density
    val groesse = (52 * d).toInt()
    val bild = Bitmap.createBitmap(groesse, groesse, Bitmap.Config.ARGB_8888)
    val c = Canvas(bild)
    val mitte = groesse / 2f
    val r = groesse * 0.31f
    val pinsel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = farbe }
    val weiss = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    val spitze = Path().apply {
        moveTo(mitte, 0f)
        lineTo(mitte - r * 0.62f, mitte - r * 0.6f)
        lineTo(mitte + r * 0.62f, mitte - r * 0.6f)
        close()
    }
    c.drawPath(spitze, pinsel)
    c.drawCircle(mitte, mitte, r + 3 * d, weiss)
    c.drawCircle(mitte, mitte, r, pinsel)
    ContextCompat.getDrawable(context, R.drawable.ic_roller_glyph)?.mutate()?.let { g ->
        g.setTint(android.graphics.Color.WHITE)
        val h = (r * 0.75f).toInt()
        g.setBounds((mitte - h).toInt(), (mitte - h).toInt(), (mitte + h).toInt(), (mitte + h).toInt())
        g.draw(c)
    }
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
