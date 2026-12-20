package com.guaracode.evofit

import android.app.Application
import com.guaracode.evofit.core.common.ActivityTracker
import com.guaracode.evofit.di.sharedAppModules
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class EvoFitApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ActivityTracker.init(this)
        
        startKoin {
            androidLogger()
            androidContext(this@EvoFitApplication)
            modules(sharedAppModules)
        }
    }
}
