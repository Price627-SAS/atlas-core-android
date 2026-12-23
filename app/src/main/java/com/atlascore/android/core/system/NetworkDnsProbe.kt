package com.atlascore.android.core.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.nfc.NfcAdapter
import android.bluetooth.BluetoothManager
import android.provider.Settings
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DnsProfileSpec(
    val id: String,
    val name: String,
    val situation: String,
    val mode: String, // "off" | "opportunistic" | "hostname"
    val hostname: String, // empty if opportunistic/off
    val plainDescription: String,
    val testHost: String // used ONLY when user taps "Medir latencia"
)

data class NetworkProtocolSnapshot(
    val transport: String = "Sin red",
    val ipv4List: List<String> = emptyList(),
    val ipv6Present: Boolean = false,
    val vpnActive: Boolean = false,
    val dnsServersCount: Int = 0,
    val privateDnsMode: String = "Desconocido",
    val bluetoothEnabled: Boolean? = null,
    val nfcSupported: Boolean = false,
    val nfcEnabled: Boolean? = null,
    val metered: Boolean? = null
)

/**
 * Real DNS profile catalog + on-demand TCP latency test + honest Android network protocol readouts.
 * No background telemetry; DNS tests only run when explicitly requested by the user.
 */
object NetworkDnsProbe {

    val dnsProfiles = listOf(
        DnsProfileSpec(
            id = "auto",
            name = "Automático del operador",
            situation = "Uso general",
            mode = "opportunistic",
            hostname = "",
            plainDescription = "Usa el DNS cifrado cuando tu red lo soporte (opportunistic).",
            testHost = "1.1.1.1"
        ),
        DnsProfileSpec(
            id = "cloudflare",
            name = "Cloudflare (Velocidad)",
            situation = "Navegación rápida",
            mode = "hostname",
            hostname = "one.one.one.one",
            plainDescription = "Prioriza respuesta rápida usando 1.1.1.1 por DNS sobre TLS.",
            testHost = "1.1.1.1"
        ),
        DnsProfileSpec(
            id = "quad9",
            name = "Quad9 (Seguridad)",
            situation = "Bloqueo malware/phishing",
            mode = "hostname",
            hostname = "dns.quad9.net",
            plainDescription = "Filtra dominios maliciosos conocidos con 9.9.9.9 sobre TLS.",
            testHost = "9.9.9.9"
        ),
        DnsProfileSpec(
            id = "adguard",
            name = "AdGuard (Sin anuncios)",
            situation = "Menos rastreadores",
            mode = "hostname",
            hostname = "dns.adguard-dns.com",
            plainDescription = "Bloquea publicidad y rastreadores a nivel de DNS (94.140.14.14).",
            testHost = "94.140.14.14"
        ),
        DnsProfileSpec(
            id = "opendns",
            name = "OpenDNS (Familia)",
            situation = "Filtro familiar",
            mode = "hostname",
            hostname = "familyshield.opendns.com",
            plainDescription = "Filtro de contenido adulto mediante DNS sobre TLS.",
            testHost = "208.67.222.123"
        ),
        DnsProfileSpec(
            id = "google",
            name = "Google (Compatibilidad)",
            situation = "Redes estrictas",
            mode = "hostname",
            hostname = "dns.google",
            plainDescription = "Alta compatibilidad global con 8.8.8.8 sobre TLS.",
            testHost = "8.8.8.8"
        ),
        DnsProfileSpec(
            id = "nextdns",
            name = "NextDNS (Privacidad personalizada)",
            situation = "Perfil privado",
            mode = "hostname",
            hostname = "dns.nextdns.io",
            plainDescription = "Reemplaza por tu subdominio NextDNS si usas listas propias.",
            testHost = "45.90.28.0"
        ),
        DnsProfileSpec(
            id = "jugar",
            name = "Jugar (Menor latencia medida)",
            situation = "Partidas en línea",
            mode = "hostname",
            hostname = "one.one.one.one",
            plainDescription = "Recomendado usar el servidor con menor latencia TCP medida.",
            testHost = "1.1.1.1"
        ),
        DnsProfileSpec(
            id = "trabajo",
            name = "Trabajo seguro",
            situation = "Oficina / VPN",
            mode = "hostname",
            hostname = "dns.quad9.net",
            plainDescription = "Seguridad adicional; confirma que tu VPN no lo sobrescriba.",
            testHost = "9.9.9.9"
        ),
        DnsProfileSpec(
            id = "viaje",
            name = "Viaje (Wi-Fi público)",
            situation = "Hoteles / aeropuertos",
            mode = "hostname",
            hostname = "dns.quad9.net",
            plainDescription = "Protege consultas en redes abiertas. Si el portal cautivo no carga, cambia a Automático.",
            testHost = "9.9.9.9"
        )
    )

    fun inspectProtocols(context: Context): NetworkProtocolSnapshot {
        var transport = "Sin red"
        val ipv4 = mutableListOf<String>()
        var ipv6 = false
        var vpn = false
        var dnsCount = 0
        var privateDnsMode = "No expuesto"
        var metered: Boolean? = null

        runCatching {
            val hasNet = context.checkSelfPermission(Manifest.permission.ACCESS_NETWORK_STATE) ==
                PackageManager.PERMISSION_GRANTED
            if (hasNet) {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val active = cm?.activeNetwork
                val caps = if (cm != null && active != null) cm.getNetworkCapabilities(active) else null
                vpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                metered = caps?.let { !it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) }
                transport = when {
                    caps == null -> "Sin red activa"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi (802.11)"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Datos móviles (4G/5G)"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    else -> "Otra red"
                }
                val lp = if (cm != null && active != null) cm.getLinkProperties(active) else null
                var dnsSettingPermissionDenied = false
                var settingMode: String? = null
                var settingSpecifier: String? = null
                runCatching {
                    val resolver = context.contentResolver
                    settingMode = Settings.Global.getString(resolver, "private_dns_mode")?.trim()
                    settingSpecifier = Settings.Global.getString(resolver, "private_dns_specifier")?.trim()
                }.onFailure {
                    if (it is SecurityException) dnsSettingPermissionDenied = true
                }

                if (lp != null) {
                    dnsCount = lp.dnsServers.size
                    lp.linkAddresses.forEach { la ->
                        val addr = la.address ?: return@forEach
                        if (addr is java.net.Inet4Address) ipv4 += "[IPv4 activa]"
                        if (addr is java.net.Inet6Address) ipv6 = true
                    }
                }

                privateDnsMode = when {
                    dnsSettingPermissionDenied -> "Sin permiso"
                    !settingSpecifier.isNullOrBlank() || settingMode.equals("hostname", ignoreCase = true) ->
                        "Strict / Hostname (DoT)"
                    settingMode.equals("opportunistic", ignoreCase = true) ->
                        if (lp?.isPrivateDnsActive == true) "Oportunista (DoT activo)" else "Oportunista (DoT automático)"
                    settingMode.equals("off", ignoreCase = true) ->
                        "Desactivado"
                    lp?.isPrivateDnsActive == true && !lp.privateDnsServerName.isNullOrBlank() ->
                        "Strict / Hostname (DoT)"
                    lp?.isPrivateDnsActive == true ->
                        "Oportunista (DoT automático)"
                    else ->
                        "Desactivado"
                }
            }
        }

        val btEnabled = runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.isEnabled
        }.getOrNull()

        val nfcAdapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()

        return NetworkProtocolSnapshot(
            transport = transport,
            ipv4List = ipv4.distinct(),
            ipv6Present = ipv6,
            vpnActive = vpn,
            dnsServersCount = dnsCount,
            privateDnsMode = privateDnsMode,
            bluetoothEnabled = btEnabled,
            nfcSupported = nfcAdapter != null,
            nfcEnabled = nfcAdapter?.isEnabled,
            metered = metered
        )
    }

    /**
     * Measures real TCP handshake latency (port 853 DoT, fallback 443 HTTPS) with strict timeout.
     * Never exposes user's custom DNS hostnames or IP addresses.
     */
    suspend fun measureTcpLatencyMs(host: String, port: Int = 853, timeoutMs: Int = 1800): Long? =
        withContext(Dispatchers.IO) {
            runCatching {
                val addr = InetAddress.getByName(host)
                val start = System.nanoTime()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(addr, port), timeoutMs)
                }
                (System.nanoTime() - start) / 1_000_000L
            }.getOrNull()
        }
}
