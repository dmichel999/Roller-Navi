package de.rollernavi.karte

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
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val STIL_HELL = "https://tiles.openfreemap.org/styles/liberty"
// Inoffizieller Dunkel-Stil von OpenFreeMap; ein eigener folgt in Etappe 2
private const val STIL_DUNKEL = "https://tiles.openfreemap.org/styles/dark"

private val LAHR = LatLng(48.34, 7.87)

@Composable
fun KartenAnsicht(
    modifier: Modifier,
    start: LatLng?,
    ziel: LatLng?,
    route: Route?,
    position: LatLng?,
    peilung: Float,
    folgen: Boolean,
    dunkel: Boolean,
    onLangTipp: (LatLng) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    var karte by remember { mutableStateOf<MapLibreMap?>(null) }
    var stil by remember { mutableStateOf<Style?>(null) }
    val langTipp by rememberUpdatedState(onLangTipp)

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
            m.cameraPosition = CameraPosition.Builder().target(LAHR).zoom(12.0).build()
            m.addOnMapLongClickListener { punkt ->
                langTipp(punkt)
                true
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

    LaunchedEffect(stil, start, ziel, route) {
        val s = stil ?: return@LaunchedEffect
        KartenEbenen.aktualisieren(s, start, ziel, route)
    }

    LaunchedEffect(stil, position) {
        val s = stil ?: return@LaunchedEffect
        KartenEbenen.position(s, position)
    }

    // Beim ersten Standort einmal dorthin springen
    var ersterOrt by remember { mutableStateOf(true) }
    LaunchedEffect(karte, position) {
        val m = karte ?: return@LaunchedEffect
        val p = position ?: return@LaunchedEffect
        if (ersterOrt && route == null) {
            ersterOrt = false
            m.easeCamera(CameraUpdateFactory.newLatLngZoom(p, 15.0))
        }
    }

    // Navigation: Karte folgt der Position in Fahrtrichtung
    LaunchedEffect(karte, folgen, position, peilung) {
        val m = karte ?: return@LaunchedEffect
        val p = position ?: return@LaunchedEffect
        if (!folgen) return@LaunchedEffect
        val kamera = CameraPosition.Builder().target(p).zoom(17.0).tilt(45.0).bearing(peilung.toDouble()).build()
        m.easeCamera(CameraUpdateFactory.newCameraPosition(kamera), 900)
    }

    LaunchedEffect(karte, route, folgen) {
        val m = karte ?: return@LaunchedEffect
        if (folgen) return@LaunchedEffect
        val punkte = route?.punkte ?: return@LaunchedEffect
        if (punkte.size >= 2) {
            val grenzen = LatLngBounds.Builder().includes(punkte).build()
            m.easeCamera(CameraUpdateFactory.newLatLngBounds(grenzen, 120))
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private object KartenEbenen {
    private const val BLAU = 0xFF1565C0.toInt()
    private const val ORANGE = 0xFFE65100.toInt()
    private const val GRUEN = 0xFF2E7D32.toInt()
    private const val ROT = 0xFFC62828.toInt()
    private const val WEISS = 0xFFFFFFFF.toInt()

    fun einrichten(s: Style) {
        s.addSource(GeoJsonSource("route"))
        s.addSource(GeoJsonSource("punkte"))
        s.addSource(GeoJsonSource("position"))
        val istVerstoss = Expression.eq(Expression.get("verstoss"), Expression.literal(true))
        s.addLayer(
            LineLayer("route-linie", "route").withProperties(
                PropertyFactory.lineColor(Expression.switchCase(istVerstoss, Expression.color(ORANGE), Expression.color(BLAU))),
                PropertyFactory.lineWidth(Expression.switchCase(istVerstoss, Expression.literal(9f), Expression.literal(6f))),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            )
        )
        val istStart = Expression.eq(Expression.get("typ"), Expression.literal("start"))
        s.addLayer(
            CircleLayer("punkte-kreis", "punkte").withProperties(
                PropertyFactory.circleRadius(9f),
                PropertyFactory.circleColor(Expression.switchCase(istStart, Expression.color(GRUEN), Expression.color(ROT))),
                PropertyFactory.circleStrokeColor(WEISS),
                PropertyFactory.circleStrokeWidth(3f),
            )
        )
        s.addLayer(
            CircleLayer("position-kreis", "position").withProperties(
                PropertyFactory.circleRadius(10f),
                PropertyFactory.circleColor(BLAU),
                PropertyFactory.circleStrokeColor(WEISS),
                PropertyFactory.circleStrokeWidth(4f),
            )
        )
    }

    fun position(s: Style, p: LatLng?) {
        val f = listOfNotNull(p?.let { Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)) })
        s.getSourceAs<GeoJsonSource>("position")?.setGeoJson(FeatureCollection.fromFeatures(f))
    }

    fun aktualisieren(s: Style, start: LatLng?, ziel: LatLng?, route: Route?) {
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

        val punkte = listOfNotNull(
            start?.let { punkt(it, "start") },
            ziel?.let { punkt(it, "ziel") },
        )
        s.getSourceAs<GeoJsonSource>("punkte")?.setGeoJson(FeatureCollection.fromFeatures(punkte))
    }

    private fun linie(punkte: List<LatLng>, verstoss: Boolean): Feature =
        Feature.fromGeometry(LineString.fromLngLats(punkte.map { Point.fromLngLat(it.longitude, it.latitude) }))
            .also { it.addBooleanProperty("verstoss", verstoss) }

    private fun punkt(p: LatLng, typ: String): Feature =
        Feature.fromGeometry(Point.fromLngLat(p.longitude, p.latitude))
            .also { it.addStringProperty("typ", typ) }
}
