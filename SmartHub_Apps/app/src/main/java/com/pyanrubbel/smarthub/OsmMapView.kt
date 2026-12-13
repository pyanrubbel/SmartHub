package com.pyanrubbel.smarthub

import android.graphics.Color
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

@Composable
internal fun OsmMapView(
    isVisible: Boolean,
    route: OsmRouteSummary?,
    destination: OsmPlaceSuggestion?,
    phoneLocation: PhoneLocationFix?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = context as? LifecycleOwner
    val mapView = remember(context) {
        MapLibre.getInstance(context.applicationContext)
        MapView(context).apply { onCreate(Bundle()) }
    }
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleLoaded by remember { mutableStateOf(false) }

    DisposableEffect(mapView, lifecycleOwner) {
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    if (!started) {
                        mapView.onStart()
                        started = true
                    }
                }

                Lifecycle.Event.ON_RESUME -> {
                    if (!started) {
                        mapView.onStart()
                        started = true
                    }
                    if (!resumed) {
                        mapView.onResume()
                        resumed = true
                    }
                }

                Lifecycle.Event.ON_PAUSE -> {
                    if (resumed) {
                        mapView.onPause()
                        resumed = false
                    }
                }

                Lifecycle.Event.ON_STOP -> {
                    if (resumed) {
                        mapView.onPause()
                        resumed = false
                    }
                    if (started) {
                        mapView.onStop()
                        started = false
                    }
                }

                else -> Unit
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            mapView.onDestroy()
        }
    }

    AndroidView(
        factory = {
            mapView.getMapAsync { map ->
                mapLibreMap = map
                map.setStyle(OPENFREEMAP_STYLE_URL) {
                    styleLoaded = true
                }
            }
            mapView
        },
        modifier = modifier,
        update = {}
    )

    LaunchedEffect(isVisible, mapLibreMap, styleLoaded, route, destination, phoneLocation) {
        if (!isVisible || !styleLoaded) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect

        map.clear()
        val bounds = LatLngBounds.Builder()
        val boundsPoints = mutableListOf<LatLng>()
        fun includeInBounds(point: LatLng) {
            bounds.include(point)
            if (boundsPoints.none {
                    it.latitude == point.latitude && it.longitude == point.longitude
                }
            ) {
                boundsPoints.add(point)
            }
        }
        val routePoints = route?.let {
            EncodedPolyline.decode(
                EncodedPolyline.limitPoints(it.encodedPolyline, MAX_MAP_ROUTE_POINTS)
            ).map { point ->
                LatLng(point.latitudeE5 / 1e5, point.longitudeE5 / 1e5)
            }
        }.orEmpty()

        if (routePoints.size >= 2) {
            map.addPolyline(
                PolylineOptions()
                    .addAll(routePoints)
                    .color(Color.rgb(38, 116, 255))
                    .width(6f)
            )
            routePoints.forEach {
                includeInBounds(it)
            }
        }

        phoneLocation?.let { location ->
            val point = LatLng(location.latitude, location.longitude)
            map.addMarker(
                MarkerOptions()
                    .position(point)
                    .title("Last known phone location")
            )
            includeInBounds(point)
        }

        destination?.let { place ->
            val point = LatLng(place.latitude, place.longitude)
            map.addMarker(MarkerOptions().position(point).title(place.title))
            includeInBounds(point)
        }

        route?.let {
            it.pois.forEach { poi ->
                val marker = LatLng(poi.latitude, poi.longitude)
                map.addMarker(
                    MarkerOptions()
                        .position(marker)
                        .title(if (poi.category == OsmPoiCategory.FUEL) "SPBU" else "Minimarket")
                )
                includeInBounds(marker)
            }
        }

        when (boundsPoints.size) {
            0 -> map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(-2.5, 118.0), INDONESIA_ZOOM)
            )
            1 -> map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(boundsPoints.single(), MAP_SINGLE_POINT_ZOOM)
            )
            else -> map.animateCamera(
                CameraUpdateFactory.newLatLngBounds(bounds.build(), MAP_CAMERA_PADDING_PX)
            )
        }
    }
}

private const val OPENFREEMAP_STYLE_URL =
    "https://tiles.openfreemap.org/styles/liberty"
private const val MAX_MAP_ROUTE_POINTS = 2_000
private const val MAP_CAMERA_PADDING_PX = 64
private const val INDONESIA_ZOOM = 4.5
private const val MAP_SINGLE_POINT_ZOOM = 14.0
