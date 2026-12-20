package com.snitrix.snitify.data.sync

import android.content.Context
import com.snitrix.snitify.BuildConfig

object CloudSyncProvider {
    private val isBuildConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank() &&
            BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    val client: CloudSyncClient by lazy {
        if (isBuildConfigured) {
            SupabaseCloudSyncClient(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
                googleWebClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
            )
        } else {
            NoOpCloudSyncClient
        }
    }

    fun init(context: Context) {
        client.init(context.applicationContext)
    }

    fun isSignedIn(): Boolean = client.authState.value is CloudAuthState.SignedIn
}
