package com.plutus.money

import android.app.Application
import com.plutus.money.data.Ingestor
import com.plutus.money.data.PlutusDb

class PlutusApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.db = PlutusDb.create(this)
        AppGraph.ingestor = Ingestor(AppGraph.db)
    }
}

object AppGraph {
    lateinit var db: PlutusDb
    lateinit var ingestor: Ingestor
    val dao get() = db.dao()
}
