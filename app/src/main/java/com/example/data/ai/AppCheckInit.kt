package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log

private const val TAG = "AppCheckInit"

/**
 * No-op stub used when Firebase setup is disabled for this project.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    Log.i(TAG, "Firebase App Check skipped: Firebase is not configured for this build.")
}
