package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// App Check contract keys defined by Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val APP_CHECK_STORE_PREFIX = "com.google.firebase.appcheck.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var appCheckConfigured = false

@Volatile
private var intentDebugTokenProvided = false

fun isAppCheckConfigured(): Boolean = appCheckConfigured

/**
 * True when App Check is ready for unprompted background AI requests:
 * - In release builds: reCAPTCHA App Check provider was configured.
 * - In debug builds: a harness-provided FIREBASE_APPCHECK_DEBUG_TOKEN extra was injected via Intent.
 */
fun isAppCheckReadyForAutoAi(): Boolean =
    appCheckConfigured && (!BuildConfig.DEBUG || intentDebugTokenProvided)

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(context)
            if (initialized == null) {
                Log.e(TAG, "FirebaseApp.initializeApp returned null; google-services.json missing in APK.")
                return
            }
        }

        val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
        if (appCheckConfigured && intentDebugToken.isNullOrEmpty()) {
            return
        }

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugPrefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            if (!intentDebugToken.isNullOrEmpty()) {
                val previousSecret = debugPrefs.getString(DEBUG_SECRET_KEY, null)
                if (previousSecret != intentDebugToken) {
                    // CRITICAL: Synchronous commit() is required before DebugAppCheckProviderFactory reads it.
                    debugPrefs.edit()
                        .putString(DEBUG_SECRET_KEY, intentDebugToken)
                        .commit()
                    // Clear any stale cached App Check JWT issued for an older/unregistered secret.
                    context.getSharedPreferences(
                        "$APP_CHECK_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    ).edit()
                        .clear()
                        .commit()
                    Log.d(TAG, "App Check debug secret updated from intent extra and stale token cache cleared.")
                } else {
                    Log.d(TAG, "App Check debug secret already matches intent extra.")
                }
                intentDebugTokenProvided = true
            } else {
                intentDebugTokenProvided = false
                Log.w(TAG, "No debug token found in Intent extra; background auto-AI calls will wait for explicit action or custom API key.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheckConfigured = true
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName
            )
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheckConfigured = true
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun getAppCheckDebugToken(context: Context): String? {
    if (!BuildConfig.DEBUG) return null
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        prefs.getString(DEBUG_SECRET_KEY, null)?.takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to read App Check debug token", e)
        null
    }
}
