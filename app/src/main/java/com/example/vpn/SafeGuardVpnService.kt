package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.SafeGuardApp
import com.example.data.LogAction
import com.example.data.VpnRuntimeState
import com.example.data.VpnStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

object VpnStatusBus {
    private val _state = MutableStateFlow(VpnRuntimeState())
    val state: StateFlow<VpnRuntimeState> = _state.asStateFlow()

    fun update(transform: (VpnRuntimeState) -> VpnRuntimeState) {
        _state.update(transform)
    }

    fun resetStopped(error: String? = null) {
        _state.value = VpnRuntimeState(
            status = if (error != null) VpnStatus.ERROR else VpnStatus.STOPPED,
            errorMessage = error,
        )
    }
}

class SafeGuardVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private val running = AtomicBoolean(false)
    private var readerThread: Thread? = null
    private val forwardExecutor = Executors.newFixedThreadPool(6)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val outputLock = Any()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                return START_NOT_STICKY
            }
            ACTION_RESTART -> {
                startOrRestartVpn()
                return START_STICKY
            }
            else -> {
                startOrRestartVpn()
                return START_STICKY
            }
        }
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpn()
        forwardExecutor.shutdownNow()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startOrRestartVpn() {
        createNotificationChannel()
        val notification = buildNotification(blockedCount = VpnStatusBus.state.value.sessionBlockedCount)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        stopTunnelOnly()
        VpnStatusBus.update {
            it.copy(status = VpnStatus.CONNECTING, errorMessage = null)
        }

        serviceScope.launch {
            val app = application as SafeGuardApp
            app.repository.syncBlockEngine()
            val settings = app.repository.settings.value
            val bypassedPackages = app.repository.getBypassedPackagesSnapshot()

            val pfd = runCatching {
                val builder = Builder()
                    .setSession(getString(R.string.vpn_service_label))
                    .setMtu(1500)
                    .addAddress(VIRTUAL_TUN_IP, 32)
                    .addDnsServer(VIRTUAL_DNS_IP)
                    .addRoute(VIRTUAL_DNS_IP, 32)

                // Intercept apps that try to bypass system DNS with hardcoded public DNS servers
                if (settings.interceptHardcodedDns) {
                    HARDCODED_DNS_SERVERS.forEach { dnsIp ->
                        builder.addRoute(dnsIp, 32)
                    }
                }

                // Always exclude SafeGuard itself to prevent routing loops
                runCatching { builder.addDisallowedApplication(packageName) }

                // Apply user per-app bypass policies
                bypassedPackages.forEach { pkg ->
                    runCatching { builder.addDisallowedApplication(pkg) }
                }

                builder.establish()
            }.getOrNull()

            if (pfd == null) {
                VpnStatusBus.resetStopped("Could not establish local VPN interface")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }

            vpnInterface = pfd
            running.set(true)
            VpnStatusBus.update {
                VpnRuntimeState(
                    status = VpnStatus.RUNNING,
                    startedAtMillis = System.currentTimeMillis(),
                    sessionBlockedCount = it.sessionBlockedCount,
                    sessionQueriesCount = it.sessionQueriesCount,
                    lastLatencyMs = it.lastLatencyMs,
                )
            }
            updateNotification(VpnStatusBus.state.value.sessionBlockedCount)

            readerThread = Thread({ runPacketLoop(pfd) }, "SafeGuardDnsLoop").apply { start() }
        }
    }

    private fun runPacketLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(4096)
        val app = application as SafeGuardApp

        while (running.get()) {
            val readLen = try {
                input.read(buffer)
            } catch (_: Exception) {
                if (running.get()) -1 else 0
                break
            }
            if (readLen <= 0) continue

            val dnsQuery = DnsPacketParser.parseIpv4UdpDns(buffer, readLen) ?: continue
            val startNanos = System.nanoTime()
            val decision = app.blockEngine.evaluate(dnsQuery.domain)

            when (decision.action) {
                LogAction.BLOCKED -> {
                    val response = DnsPacketParser.buildNxDomainResponse(dnsQuery)
                    writePacket(output, response)
                    val latency = ((System.nanoTime() - startNanos) / 1_000_000L).toInt().coerceAtLeast(1)
                    VpnStatusBus.update {
                        it.copy(
                            sessionBlockedCount = it.sessionBlockedCount + 1,
                            sessionQueriesCount = it.sessionQueriesCount + 1,
                            lastLatencyMs = latency,
                        )
                    }
                    updateNotification(VpnStatusBus.state.value.sessionBlockedCount)
                    serviceScope.launch {
                        app.repository.recordDnsEvent(dnsQuery.domain, decision, latency)
                    }
                }

                LogAction.SAFESEARCH -> {
                    val safeIp = decision.safeSearchIp
                    if (safeIp != null) {
                        val response = DnsPacketParser.buildSafeSearchResponse(dnsQuery, safeIp)
                        writePacket(output, response)
                        val latency = ((System.nanoTime() - startNanos) / 1_000_000L).toInt().coerceAtLeast(1)
                        VpnStatusBus.update {
                            it.copy(
                                sessionQueriesCount = it.sessionQueriesCount + 1,
                                lastLatencyMs = latency,
                            )
                        }
                        serviceScope.launch {
                            app.repository.recordDnsEvent(dnsQuery.domain, decision, latency)
                        }
                    } else {
                        forwardUpstream(output, dnsQuery, decision, startNanos)
                    }
                }

                LogAction.ALLOWED -> {
                    forwardUpstream(output, dnsQuery, decision, startNanos)
                }
            }
        }
    }

    private fun forwardUpstream(
        output: FileOutputStream,
        query: ParsedDnsPacket,
        decision: com.example.data.BlockDecision,
        startNanos: Long,
    ) {
        val app = application as SafeGuardApp
        val upstreamIp = app.repository.settings.value.upstreamDns.primaryIp

        forwardExecutor.execute {
            if (!running.get()) return@execute
            try {
                DatagramSocket().use { socket ->
                    protect(socket)
                    socket.soTimeout = 2500
                    val addr = InetAddress.getByName(upstreamIp)
                    val outPacket = DatagramPacket(query.dnsPayload, query.dnsPayload.size, addr, 53)
                    socket.send(outPacket)

                    val recvBuf = ByteArray(2048)
                    val inPacket = DatagramPacket(recvBuf, recvBuf.size)
                    socket.receive(inPacket)

                    val respDns = inPacket.data.copyOfRange(0, inPacket.length)
                    val wrapped = DnsPacketParser.wrapUpstreamDnsResponse(query, respDns)
                    writePacket(output, wrapped)

                    val latency = ((System.nanoTime() - startNanos) / 1_000_000L).toInt().coerceAtLeast(1)
                    // Detect sinkhole answer (0.0.0.0) returned by Family upstream DNS (CleanBrowsing/Cloudflare/AdGuard)
                    val upstreamBlocked = isZeroIpAnswer(respDns)
                    val finalDecision = if (upstreamBlocked) {
                        decision.copy(
                            action = LogAction.BLOCKED,
                            category = com.example.data.BlockCategory.ADULT,
                            reason = "Upstream Family DNS",
                        )
                    } else {
                        decision
                    }

                    VpnStatusBus.update {
                        it.copy(
                            sessionBlockedCount = it.sessionBlockedCount + if (upstreamBlocked) 1 else 0,
                            sessionQueriesCount = it.sessionQueriesCount + 1,
                            lastLatencyMs = latency,
                        )
                    }
                    if (upstreamBlocked) {
                        updateNotification(VpnStatusBus.state.value.sessionBlockedCount)
                    }
                    serviceScope.launch {
                        app.repository.recordDnsEvent(query.domain, finalDecision, latency)
                    }
                }
            } catch (_: Exception) {
                // Gracefully drop timed-out upstream packets without tearing down TUN
            }
        }
    }

    // Detects A record 0.0.0.0 or NXDOMAIN (RCODE=3) returned by upstream Family DNS
    private fun isZeroIpAnswer(dns: ByteArray): Boolean {
        if (dns.size < 12) return false
        val rcode = dns[3].toInt() and 0x0F
        if (rcode == 3) return true
        val anCount = ((dns[6].toInt() and 0xFF) shl 8) or (dns[7].toInt() and 0xFF)
        if (anCount >= 1 && dns.size >= 16) {
            val tail = dns.size - 4
            if (dns[tail] == 0.toByte() && dns[tail + 1] == 0.toByte() &&
                dns[tail + 2] == 0.toByte() && dns[tail + 3] == 0.toByte()
            ) {
                return true
            }
        }
        return false
    }

    private fun writePacket(output: FileOutputStream, packet: ByteArray) {
        synchronized(outputLock) {
            if (!running.get()) return
            try {
                output.write(packet)
            } catch (_: Exception) {
                // Interface closed
            }
        }
    }

    private fun stopTunnelOnly() {
        running.set(false)
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
        readerThread?.interrupt()
        readerThread = null
    }

    private fun stopVpn() {
        stopTunnelOnly()
        VpnStatusBus.resetStopped()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.vpn_channel_description)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(blockedCount: Int) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(blockedCount))
    }

    private fun buildNotification(blockedCount: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SafeGuardVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(getString(R.string.vpn_notification_text, blockedCount))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.vpn_notification_stop), stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.safeguard.START"
        const val ACTION_STOP = "com.example.safeguard.STOP"
        const val ACTION_RESTART = "com.example.safeguard.RESTART"

        private const val CHANNEL_ID = "safeguard_vpn_status"
        private const val NOTIFICATION_ID = 4201

        private const val VIRTUAL_TUN_IP = "10.88.0.1"
        private const val VIRTUAL_DNS_IP = "10.88.0.2"

        private val HARDCODED_DNS_SERVERS = listOf(
            "8.8.8.8",
            "8.8.4.4",
            "1.1.1.1",
            "1.0.0.1",
            "9.9.9.9",
            "208.67.222.222",
        )
    }
}
