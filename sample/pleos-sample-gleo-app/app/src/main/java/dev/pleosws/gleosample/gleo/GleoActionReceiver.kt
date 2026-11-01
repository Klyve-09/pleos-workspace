package dev.pleosws.gleosample.gleo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Gleo's component="service" transport is a package-targeted broadcast. */
class GleoActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        GleoActions.handle(context, intent)
    }
}
