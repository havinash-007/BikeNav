package com.bikenav.navigation

import android.content.Context
import com.bikenav.core.AppGraph
import com.bikenav.core.RiderSettings
import com.mapbox.api.directions.v5.DirectionsCriteria
import com.mapbox.api.directions.v5.models.Bearing
import com.mapbox.api.directions.v5.models.RouteOptions
import com.mapbox.geojson.Point
import com.mapbox.navigation.base.extensions.applyDefaultNavigationOptions
import com.mapbox.navigation.base.extensions.applyLanguageAndVoiceUnitOptions

object RouteRequestFactory {
    fun exclusions(settings: RiderSettings): List<String> = buildList {
        if (settings.avoidHighways) add(DirectionsCriteria.EXCLUDE_MOTORWAY)
        if (settings.avoidTolls) add(DirectionsCriteria.EXCLUDE_TOLL)
    }

    fun create(
        context: Context,
        origin: Point,
        destination: Point,
        settings: RiderSettings,
        bearingDegrees: Double?,
        originZLevel: Int?,
    ): RouteOptions = RouteOptions.builder()
        .applyDefaultNavigationOptions()
        .applyLanguageAndVoiceUnitOptions(context)
        .profile(AppGraph.ROUTING_PROFILE)
        .coordinatesList(listOf(origin, destination))
        .alternatives(false)
        .apply {
            val excluded = exclusions(settings)
            if (excluded.isNotEmpty()) excludeList(excluded)
            bearingDegrees?.let {
                bearingsList(listOf(Bearing.builder().angle(it).degrees(45.0).build(), null))
            }
            layersList(listOf(originZLevel, null))
        }
        .build()
}
