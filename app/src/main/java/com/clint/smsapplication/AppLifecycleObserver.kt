package com.clint.smsapplication

import android.app.Activity
import android.app.Application
import android.os.Bundle

class AppLifecycleObserver : Application.ActivityLifecycleCallbacks {

    private var foregroundActivities = 0

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

    override fun onActivityStarted(activity: Activity) {
        foregroundActivities++
    }

    override fun onActivityResumed(activity: Activity) {}

    override fun onActivityPaused(activity: Activity) {}

    override fun onActivityStopped(activity: Activity) {
        foregroundActivities--
      //  Log.d("AppLifecycleObserver", "onActivityStopped: foregroundActivities = $foregroundActivities")

    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {}

    fun isAppInForeground(): Boolean {
        return foregroundActivities > 0
    }


}
