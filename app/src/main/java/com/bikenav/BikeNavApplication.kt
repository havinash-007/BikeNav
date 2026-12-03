package com.bikenav

import android.app.Application
import com.bikenav.core.AppGraph

class BikeNavApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this, getString(R.string.mapbox_access_token))
    }
}
