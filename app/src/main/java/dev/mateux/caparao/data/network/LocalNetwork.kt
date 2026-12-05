package dev.mateux.caparao.data.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress

object LocalNetwork {
    const val PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK

    const val FIRST_SDK = 37

    fun isLocal(url: String, resolve: (String) -> Array<InetAddress> = InetAddress::getAllByName): Boolean {
        val host = ServerUrl.host(url) ?: return false
        if (host.endsWith(".local")) return true
        val addresses = try {
            resolve(host)
        } catch (e: Exception) {
            return false
        }
        return addresses.any { ServerUrl.isLocalAddress(it) }
    }

    fun isGranted(sdk: Int, permissionGranted: () -> Boolean): Boolean = sdk < FIRST_SDK || permissionGranted()

    fun isGranted(context: Context): Boolean = isGranted(Build.VERSION.SDK_INT) {
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun isBlocked(context: Context, url: String): Boolean =
        !isGranted(context) && withContext(Dispatchers.IO) { isLocal(url) }
}
