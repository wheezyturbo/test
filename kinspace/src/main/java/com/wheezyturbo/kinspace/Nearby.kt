package com.wheezyturbo.kinspace

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import javax.crypto.SecretKey
import kotlin.random.Random

/**
 * Finds other phones of the same family on this Wi-Fi and swaps changes with each. Runs until the
 * calling screen goes away. Phones are told apart by a random number, and the higher one calls.
 */
class Nearby(private val context: Context, private val key: SecretKey, private val pages: Pages) {
    private val manager = context.getSystemService(NsdManager::class.java)
    private val prefix = "kin-${Seal.tag(key)}-"
    private val me = Random.nextInt(100_000, 999_999)

    suspend fun run(current: () -> Vault, onSynced: (Vault) -> Unit, onError: () -> Unit) = withContext(Dispatchers.IO) {
        val busy = Mutex()
        val server = ServerSocket(0)

        suspend fun talk(socket: Socket, caller: Boolean) = busy.withLock {
            runCatching {
                socket.use {
                    it.soTimeout = 30_000
                    Swap.run(it.getInputStream(), it.getOutputStream(), caller, withContext(Dispatchers.Main) { current() }, pages, key)
                }
            }.onSuccess { withContext(Dispatchers.Main) { onSynced(it) } }
                .onFailure { withContext(Dispatchers.Main) { onError() } }
        }

        val registered = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(info: NsdServiceInfo, code: Int) = Unit
            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, code: Int) = Unit
        }
        val found = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        val discovery = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) = Unit
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onStartDiscoveryFailed(type: String, code: Int) = Unit
            override fun onStopDiscoveryFailed(type: String, code: Int) = Unit
            override fun onServiceLost(info: NsdServiceInfo) = Unit
            override fun onServiceFound(info: NsdServiceInfo) {
                val other = info.serviceName.removePrefix(prefix).takeWhile { it.isDigit() }.toIntOrNull()
                if (info.serviceName.startsWith(prefix) && other != null && me > other) found.trySend(info)
            }
        }
        try {
            manager.registerService(
                NsdServiceInfo().apply { serviceName = prefix + me; serviceType = TYPE; port = server.localPort },
                NsdManager.PROTOCOL_DNS_SD, registered,
            )
            manager.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, discovery)
            coroutineScope {
                launch { while (true) { val s = runCatching { server.accept() }.getOrNull() ?: break; talk(s, caller = false) } }
                launch {
                    for (info in found) {
                        val (address, port) = resolve(info) ?: continue
                        runCatching { Socket().apply { connect(InetSocketAddress(address, port), 8_000) } }
                            .onSuccess { talk(it, caller = true) }.onFailure { withContext(Dispatchers.Main) { onError() } }
                    }
                }
                launch {
                    // Closing the socket is what releases accept() when the screen goes away.
                    try { awaitCancellation() } finally { server.close() }
                }
            }
        } finally {
            server.close()
            runCatching { manager.stopServiceDiscovery(discovery) }
            runCatching { manager.unregisterService(registered) }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolve(info: NsdServiceInfo): Pair<InetAddress, Int>? {
        val answer = Channel<Pair<InetAddress, Int>?>(1)
        manager.resolveService(info, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, code: Int) { answer.trySend(null) }
            override fun onServiceResolved(info: NsdServiceInfo) { answer.trySend(info.host?.let { it to info.port }) }
        })
        return answer.receive()
    }

    private companion object { const val TYPE = "_kinspace._tcp." }
}
