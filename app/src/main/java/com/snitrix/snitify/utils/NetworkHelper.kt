package com.snitrix.snitify.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.TimeoutCancellationException

object NetworkHelper {

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isConnectionSlow(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        val kbps = caps.linkDownstreamBandwidthKbps
        return kbps in 1..350
    }

    fun isNetworkException(t: Throwable): Boolean {
        return t is UnknownHostException ||
                t is ConnectException ||
                t is NoRouteToHostException ||
                (t is IOException && t.message?.contains("Unable to resolve host", ignoreCase = true) == true)
    }

    fun isTimeoutException(t: Throwable): Boolean {
        return t is SocketTimeoutException ||
                t is TimeoutCancellationException ||
                (t is IOException && t.message?.contains("timeout", ignoreCase = true) == true)
    }
}
