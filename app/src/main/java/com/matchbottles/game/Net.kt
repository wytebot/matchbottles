package com.matchbottles.game

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections

const val MATCH_PORT = 47800
/** Friends who can join one room, besides the host. */
const val MAX_GUESTS = 5
private const val SERVICE_TYPE = "_matchbottles._tcp"
private const val ROOM_PREFIX = "MB-"
private const val CODE_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

/** A six-character room code with no look-alike letters, so it can be read out or typed. */
fun newRoomCode(): String = String(CharArray(6) { CODE_CHARS.random() })

fun JSONArray.toStringList(): List<String> = List(length()) { getString(it) }

/** This phone's Wi-Fi or hotspot address, shown to a friend who joins by address. */
fun localAddress(): String? = runCatching {
    Collections.list(NetworkInterface.getNetworkInterfaces())
        .filter { it.isUp }
        // Hotspot and Wi-Fi interfaces first, so a mobile-data address isn't shown instead.
        .sortedBy { face -> if (listOf("wlan", "swlan", "softap", "ap").any { face.name.startsWith(it) }) 0 else 1 }
        .flatMap { Collections.list(it.inetAddresses) }
        .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
        ?.hostAddress
}.getOrNull()

/** One TCP connection. Messages are JSON, one per line. */
class Link(
    private val socket: Socket,
    private val scope: CoroutineScope,
    private val onMessage: (JSONObject) -> Unit,
    private val onClosed: (String) -> Unit
) {
    private val writer = PrintWriter(socket.getOutputStream().bufferedWriter(), true)
    private val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
    @Volatile private var quiet = false
    // One write at a time, so messages arrive in the order they were sent.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val outbox = Dispatchers.IO.limitedParallelism(1)

    fun start() {
        scope.launch(Dispatchers.IO) {
            var reason = "Your friend left the room."
            try {
                while (true) {
                    val line = reader.readLine() ?: break
                    onMessage(JSONObject(line))
                }
            } catch (e: Exception) {
                reason = "Connection lost."
            } finally {
                runCatching { socket.close() }
                if (!quiet) onClosed(reason)
            }
        }
    }

    fun send(message: JSONObject) {
        scope.launch(outbox) { writer.println(message.toString()) }
    }

    /** Closes without reporting a disconnect, because we chose to leave. */
    fun close() {
        quiet = true
        runCatching { socket.close() }
    }
}

/** Advertises a room on the local network and finds rooms there, using Android's network service discovery. */
class RoomDiscovery(context: Context) {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var registration: NsdManager.RegistrationListener? = null
    private var discovery: NsdManager.DiscoveryListener? = null
    // Everything about resolving is touched on the main thread only.
    private val main = Handler(Looper.getMainLooper())
    private val pending = ArrayDeque<NsdServiceInfo>()
    private var resolving = false

    fun advertise(code: String) {
        stopAdvertising()
        val info = NsdServiceInfo().apply {
            serviceName = ROOM_PREFIX + code
            serviceType = SERVICE_TYPE
            port = MATCH_PORT
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {}
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        registration = listener
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    fun stopAdvertising() {
        registration?.let { runCatching { nsd.unregisterService(it) } }
        registration = null
    }

    /** Calls [onRoom] with the room code and address of each room found on the network. */
    fun find(onRoom: (String, String) -> Unit) {
        stopFinding()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsd.stopServiceDiscovery(this) }
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceName.startsWith(ROOM_PREFIX)) return
                val search = this
                main.post {
                    if (discovery !== search) return@post
                    pending.addLast(serviceInfo)
                    resolveNext(search, onRoom)
                }
            }
        }
        discovery = listener
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    /** Android resolves one service at a time, so the rest wait their turn. */
    private fun resolveNext(search: NsdManager.DiscoveryListener, onRoom: (String, String) -> Unit) {
        if (resolving || discovery !== search) return
        val next = pending.removeFirstOrNull() ?: return
        resolving = true
        val listener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                main.post {
                    resolving = false
                    // An earlier search may still be resolving: try this one again shortly.
                    if (errorCode == NsdManager.FAILURE_ALREADY_ACTIVE && discovery === search) {
                        pending.addLast(next)
                        main.postDelayed({ resolveNext(search, onRoom) }, 500)
                    } else resolveNext(search, onRoom)
                }
            }
            override fun onServiceResolved(resolved: NsdServiceInfo) {
                main.post {
                    resolving = false
                    val address = resolved.host?.hostAddress
                    if (discovery === search && address != null) onRoom(resolved.serviceName.removePrefix(ROOM_PREFIX), address)
                    // Does nothing if onRoom stopped the search.
                    discovery?.let { if (it === search) resolveNext(search, onRoom) }
                }
            }
        }
        try {
            nsd.resolveService(next, listener)
        } catch (e: RuntimeException) {
            resolving = false
            main.post { resolveNext(search, onRoom) }
        }
    }

    fun stopFinding() {
        pending.clear()
        discovery?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        discovery = null
    }
}

/**
 * The host's room. It accepts up to [MAX_GUESTS] friends who give the right code and a unique name,
 * until [lock] is called at the start of the race. Callbacks run on the main thread.
 */
class RoomHost(context: Context, val code: String, val hostName: String) {
    /** Messages from a guest: (message, guest's name). */
    var onMessage: (JSONObject, String) -> Unit = { _, _ -> }
    /** Current player names, host first. */
    var onRoster: (List<String>) -> Unit = {}

    private class Peer(val link: Link) {
        var name: String? = null
    }

    private val discovery = RoomDiscovery(context.applicationContext)
    private val peers = mutableListOf<Peer>()
    private var scope = newScope()
    private var server: ServerSocket? = null
    @Volatile private var locked = false

    private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private fun ui(block: () -> Unit) {
        scope.launch(Dispatchers.Main) { block() }
    }

    /** Opens the room on this phone's network. Returns false if the port is already in use. */
    fun open(): Boolean {
        val listening = try {
            ServerSocket(MATCH_PORT)
        } catch (e: Exception) {
            return false
        }
        server = listening
        discovery.advertise(code)
        scope.launch {
            while (!locked) {
                val socket = try {
                    withContext(Dispatchers.IO) { listening.accept() }
                } catch (e: Exception) {
                    break
                }
                adopt(socket)
            }
        }
        return true
    }

    fun roster(): List<String> = listOf(hostName) + peers.mapNotNull { it.name }

    /** Sends a message to every named guest. */
    fun broadcast(message: JSONObject) {
        peers.forEach { peer -> if (peer.name != null) peer.link.send(message) }
    }

    /** Stops new players joining. Called when the race starts. */
    fun lock() {
        locked = true
        runCatching { server?.close() }
        server = null
        discovery.stopAdvertising()
    }

    /** Tells everyone the room is closed, then disconnects. */
    fun close() {
        broadcast(JSONObject().put("t", "closed"))
        val links = peers.map { it.link }
        peers.clear()
        lock()
        val leaving = scope
        // Give the closing message time to leave before the sockets are shut.
        Thread {
            Thread.sleep(400)
            links.forEach { it.close() }
            leaving.cancel()
        }.start()
    }

    private suspend fun adopt(socket: Socket) {
        lateinit var link: Link
        link = Link(
            socket, scope,
            onMessage = { message -> ui { receive(link, message) } },
            onClosed = { _ -> ui { drop(link) } }
        )
        // The guest is on the list before its first message can be read.
        withContext(Dispatchers.Main) {
            if (locked) {
                link.close()
            } else {
                peers.add(Peer(link))
                link.start()
            }
        }
    }

    private fun receive(link: Link, message: JSONObject) {
        val peer = peers.firstOrNull { it.link === link } ?: return
        val name = peer.name
        if (name == null) {
            if (message.optString("t") == "hello") hello(peer, message)
            return
        }
        onMessage(message, name)
    }

    private fun hello(peer: Peer, message: JSONObject) {
        val wanted = message.optString("name").trim().take(16)
        val reason = when {
            message.optString("code") != code -> "Wrong room code."
            locked -> "This race has already started."
            peers.count { it.name != null } >= MAX_GUESTS -> "This room is full."
            wanted.isEmpty() -> "Enter a name."
            wanted.equals(hostName, ignoreCase = true) || peers.any { it.name.equals(wanted, ignoreCase = true) } -> "That name is already in this room."
            else -> null
        }
        if (reason != null) {
            peer.link.send(JSONObject().put("t", "reject").put("reason", reason))
            peers.remove(peer)
            scope.launch {
                delay(400)
                peer.link.close()
            }
            return
        }
        peer.name = wanted
        peer.link.send(JSONObject().put("t", "welcome").put("code", code))
        broadcastRoster()
    }

    private fun drop(link: Link) {
        val peer = peers.firstOrNull { it.link === link } ?: return
        peers.remove(peer)
        val name = peer.name
        if (name != null) {
            onMessage(JSONObject().put("t", "left"), name)
            broadcastRoster()
        }
    }

    private fun broadcastRoster() {
        val players = roster()
        broadcast(JSONObject().put("t", "roster").put("players", JSONArray(players)))
        onRoster(players)
    }
}

/** A guest's connection to a room. Callbacks run on the main thread. */
class RoomGuest(context: Context) {
    /** Messages from the host. */
    var onMessage: (JSONObject) -> Unit = {}
    /** Called when the connection drops or cannot be made. */
    var onDisconnected: (String) -> Unit = {}
    val discovery = RoomDiscovery(context.applicationContext)

    private var scope = newScope()
    private var link: Link? = null

    private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private fun ui(block: () -> Unit) {
        scope.launch(Dispatchers.Main) { block() }
    }

    fun join(address: String, code: String, name: String) {
        leave()
        scope.launch {
            try {
                val socket = Socket()
                withContext(Dispatchers.IO) { socket.connect(InetSocketAddress(address, MATCH_PORT), 8000) }
                val connection = Link(
                    socket, scope,
                    onMessage = { message -> ui { onMessage(message) } },
                    onClosed = { reason -> ui { link = null; onDisconnected(reason) } }
                )
                link = connection
                connection.start()
                connection.send(JSONObject().put("t", "hello").put("code", code).put("name", name))
            } catch (e: Exception) {
                ui { onDisconnected("Couldn't reach that room. Check the code, the address and your Wi-Fi.") }
            }
        }
    }

    fun send(message: JSONObject) {
        link?.send(message)
    }

    /** Leaves quietly: no disconnect message, because we chose to go. */
    fun leave() {
        discovery.stopFinding()
        link?.close()
        link = null
        scope.cancel()
        scope = newScope()
    }
}
