package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.ConnectionOwner
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.OverrideOptions
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.SystemProxyStatus
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.net.InetSocketAddress
import java.net.InterfaceAddress
import java.net.NetworkInterface

class NekoVpnService : VpnService(), PlatformInterface, CommandServerHandler {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var commandServer: CommandServer? = null
    private var tunFd: ParcelFileDescriptor? = null
    private var activeProfileName: String = "NekoAyu VPN"

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        val baseDir = File(filesDir, "singbox").apply { mkdirs() }
        val workDir = File(filesDir, "singbox_work").apply { mkdirs() }
        val tempDir = File(cacheDir, "singbox_tmp").apply { mkdirs() }
        runCatching {
            val opts = SetupOptions().apply {
                basePath = baseDir.absolutePath
                workingPath = workDir.absolutePath
                tempPath = tempDir.absolutePath
            }
            Libbox.setup(opts)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val configJson = intent.getStringExtra(EXTRA_CONFIG_JSON).orEmpty()
                val profileName = intent.getStringExtra(EXTRA_PROFILE_NAME) ?: "NekoAyu VPN"
                if (configJson.isBlank()) {
                    VpnProfileRepository.updateStatus(
                        VpnStatusSnapshot(
                            state = VpnConnectionState.ERROR,
                            errorMessage = "Пустая конфигурация VPN"
                        )
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }
                activeProfileName = profileName
                startForeground(NOTIFICATION_ID, buildNotification("Подключение к $profileName..."))
                startTunnel(configJson, profileName)
            }
        }
        return START_STICKY
    }

    private fun startTunnel(configJson: String, profileName: String) {
        VpnProfileRepository.updateStatus(
            VpnStatusSnapshot(
                state = VpnConnectionState.CONNECTING,
                activeProfileName = profileName
            )
        )
        serviceScope.launch {
            try {
                val server = commandServer ?: Libbox.newCommandServer(this@NekoVpnService, this@NekoVpnService).also {
                    it.start()
                    commandServer = it
                }
                server.startOrReloadService(configJson, OverrideOptions())
                VpnProfileRepository.updateStatus(
                    VpnStatusSnapshot(
                        state = VpnConnectionState.CONNECTED,
                        activeProfileName = profileName,
                        connectedAtMillis = System.currentTimeMillis()
                    )
                )
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification("Подключено: $profileName (Весь телефон)"))
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to start sing-box VPN", t)
                stopCoreOnly()
                VpnProfileRepository.updateStatus(
                    VpnStatusSnapshot(
                        state = VpnConnectionState.ERROR,
                        activeProfileName = profileName,
                        errorMessage = t.message ?: "Ошибка запуска VPN"
                    )
                )
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    private fun stopCoreOnly() {
        runCatching { commandServer?.closeService() }
        runCatching { commandServer?.close() }
        commandServer = null
        runCatching { tunFd?.close() }
        tunFd = null
    }

    private fun stopTunnel() {
        serviceScope.launch {
            stopCoreOnly()
            VpnProfileRepository.updateStatus(VpnStatusSnapshot(state = VpnConnectionState.DISCONNECTED))
            stopForegroundCompat()
            stopSelf()
        }
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopCoreOnly()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    // ---- CommandServerHandler ----

    override fun serviceStop() {
        stopTunnel()
    }

    override fun serviceReload() {
        // Reload handled via startOrReloadService
    }

    override fun getSystemProxyStatus(): SystemProxyStatus {
        return SystemProxyStatus().apply {
            available = false
            enabled = false
        }
    }

    override fun setSystemProxyEnabled(enabled: Boolean) {
        // Managed through TUN
    }

    override fun writeDebugMessage(message: String) {
        Log.d(TAG, message)
    }

    // ---- PlatformInterface ----

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    override fun autoDetectInterfaceControl(fd: Int) {
        protect(fd)
    }

    override fun openTun(options: TunOptions): Int {
        if (prepare(this) != null) {
            throw SecurityException("Требуется разрешение на VPN")
        }
        val builder = Builder()
            .setSession("NekoAyu VPN")
            .setMtu(options.mtu)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        val inet4Address = options.inet4Address
        while (inet4Address.hasNext()) {
            val prefix = inet4Address.next()
            builder.addAddress(prefix.address(), prefix.prefix())
        }

        val inet6Address = options.inet6Address
        while (inet6Address.hasNext()) {
            val prefix = inet6Address.next()
            builder.addAddress(prefix.address(), prefix.prefix())
        }

        if (options.autoRoute) {
            val dnsAddr = runCatching { options.dnsServerAddress.value }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "1.1.1.1"
            builder.addDnsServer(dnsAddr)
            val route4 = options.inet4RouteAddress
            if (route4.hasNext()) {
                while (route4.hasNext()) {
                    val p = route4.next()
                    builder.addRoute(p.address(), p.prefix())
                }
            } else {
                builder.addRoute("0.0.0.0", 0)
            }
            val route6 = options.inet6RouteAddress
            if (route6.hasNext()) {
                while (route6.hasNext()) {
                    val p = route6.next()
                    builder.addRoute(p.address(), p.prefix())
                }
            }
        }

        val pfd = builder.establish() ?: throw IllegalStateException("Не удалось создать TUN-интерфейс")
        tunFd = pfd
        return pfd.fd
    }

    override fun useProcFS(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String,
        sourcePort: Int,
        destinationAddress: String,
        destinationPort: Int
    ): ConnectionOwner {
        val owner = ConnectionOwner()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val uid = runCatching {
                cm.getConnectionOwnerUid(
                    ipProtocol,
                    InetSocketAddress(sourceAddress, sourcePort),
                    InetSocketAddress(destinationAddress, destinationPort)
                )
            }.getOrDefault(Process.INVALID_UID)
            if (uid != Process.INVALID_UID) {
                owner.userId = uid
                owner.androidPackageName = packageManager.getPackagesForUid(uid)?.firstOrNull().orEmpty()
            }
        }
        return owner
    }

    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {}

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {}

    override fun getInterfaces(): NetworkInterfaceIterator {
        val list = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        }.getOrDefault(emptyList())
        return SimpleInterfaceIterator(list)
    }

    override fun underNetworkExtension(): Boolean = false

    override fun includeAllNetworks(): Boolean = false

    override fun clearDNSCache() {}

    override fun readWIFIState(): WIFIState? = null

    override fun localDNSTransport(): LocalDNSTransport? = null

    override fun systemCertificates(): StringIterator = EmptyStringIterator

    override fun sendNotification(notification: io.nekohasekai.libbox.Notification) {}

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "NekoAyu VPN",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Статус системного VPN-туннеля"
                    }
                )
            }
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, NekoVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("NekoAyu VPN")
            .setContentText(statusText)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Отключить", stopIntent)
            .build()
    }

    private object EmptyStringIterator : StringIterator {
        override fun hasNext(): Boolean = false
        override fun next(): String = ""
        override fun len(): Int = 0
    }

    private class SimpleInterfaceIterator(
        private val items: List<NetworkInterface>
    ) : NetworkInterfaceIterator {
        private var index = 0
        override fun hasNext(): Boolean = index < items.size
        override fun next(): io.nekohasekai.libbox.NetworkInterface {
            val ni = items[index++]
            return io.nekohasekai.libbox.NetworkInterface().apply {
                name = ni.name
                index = ni.index
                mtu = runCatching { ni.mtu }.getOrDefault(1500)
                addresses = SimpleAddressIterator(ni.interfaceAddresses)
            }
        }
    }

    private class SimpleAddressIterator(
        private val addrs: List<InterfaceAddress>
    ) : StringIterator {
        private val formatted = addrs.mapNotNull { ia ->
            val host = ia.address?.hostAddress?.substringBefore("%") ?: return@mapNotNull null
            "$host/${ia.networkPrefixLength}"
        }
        private var idx = 0
        override fun hasNext(): Boolean = idx < formatted.size
        override fun next(): String = formatted[idx++]
        override fun len(): Int = formatted.size
    }

    companion object {
        private const val TAG = "NekoVpnService"
        private const val CHANNEL_ID = "nekoayu_vpn_channel"
        private const val NOTIFICATION_ID = 7071
        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"
        const val EXTRA_CONFIG_JSON = "extra_config_json"
        const val EXTRA_PROFILE_NAME = "extra_profile_name"

        fun startVpn(context: Context, profile: VpnProfile) {
            val config = VpnConfigParser.buildFullSingBoxConfig(profile)
            val intent = Intent(context, NekoVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CONFIG_JSON, config)
                putExtra(EXTRA_PROFILE_NAME, profile.name)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopVpn(context: Context) {
            val intent = Intent(context, NekoVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
