package org.librehu.helper.report

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import org.librehu.helper.root.Shell

/**
 * Anonymisation of the text files of a report: this unit's serial numbers, IMEI, Wi-Fi / Bluetooth addresses and
 * Android ID (read from its properties), any MAC address, Wi-Fi network names, Internet addresses, and GPS positions
 * (NMEA sentences, Android `Location[...]`, `lat=` / `lon=`). Local addresses (192.168.x.x, 10.x.x.x…) stay: every home
 * has the same ones and wireless Android Auto / CarPlay cannot be studied without them. Binary dumps (partition images,
 * APKs) are not changed.
 */
class Redactor(
    secrets: Collection<String>,
) {
    private val secrets =
        secrets
            .map { it.trim() }
            .filter { it.length >= MIN_SECRET && it.lowercase() !in TRIVIAL }
            .distinct()
            .sortedByDescending { it.length }

    fun apply(line: String): String {
        var t = line
        for (s in secrets) if (t.contains(s)) t = t.replace(s, MASK)
        t =
            MAC.replace(t) { m ->
                val v = m.value.lowercase()
                if (v.all { it == '0' || it == ':' || it == '-' } || v == "ff:ff:ff:ff:ff:ff") m.value else "xx:xx:xx:xx:xx:xx"
            }
        t = SSID.replace(t) { m -> if (m.groupValues[3].trim('"', '\'') in NO_SSID) m.value else "${m.groupValues[1]}${m.groupValues[2]}$MASK" }
        t = WIFI_KEY.replace(t) { MASK }
        t = IPV4.replace(t) { m -> if (isLocal(m.value)) m.value else MASK }
        t = IPV6.replace(t) { MASK }
        t = NMEA.replace(t) { m -> "${m.groupValues[1]},$MASK" }
        t = LOCATION.replace(t) { m -> "Location[${m.groupValues[1]} $MASK" }
        t = LAT_LON.replace(t) { m -> "${m.groupValues[1]}${m.groupValues[2]}$MASK" }
        return t
    }

    companion object {
        const val MASK = "<redacted>"
        private const val MIN_SECRET = 6
        private val TRIVIAL = setOf("unknown", "000000", "0123456789abcdef", "123456789abcdef")
        // No « [: » here: followed further on by « :] » (the lookarounds' sets), Android's regex engine (ICU) reads
        // « [:…:] » as one property and refused the whole pattern on every Android from 4.1 to 15, which stopped the
        // app at the first anonymised report (the JDK accepts it). Checked: LibreHU-open-headunit-app,
        // tools/librehu/RegexCheck.java.
        private val MAC = Regex("(?<![0-9A-Fa-f:])(?:[0-9A-Fa-f]{2}[\\-:]){5}[0-9A-Fa-f]{2}(?![0-9A-Fa-f:])")
        private val NMEA = Regex("(\\\$G[PNLAB](?:GGA|RMC|GLL|GNS)),\\S*")
        private val LOCATION = Regex("Location\\[(\\w+) -?\\d+\\.\\d+,-?\\d+\\.\\d+")

        // `SSID: "Home"`, `SSID='Home'`, `ssid="Home"`; without quotes (WifiInfo, ScanResult): up to the next field.
        private val SSID =
            Regex("(?i)(?<![A-Za-z])(SSID)(\\s*[=:]\\s*|\\s+(?=[\"']))(\"[^\"]*\"|'[^']*'|[^\\s,;\"'][^,;\"']*?(?=\\s*(?:[,;)\\]]|$)))")
        private val NO_SSID = setOf("", "<unknown ssid>", "<none>", "none", "null", "any", "0x", MASK)

        /** Name of a saved network as Android writes it with its security: `"Home"WPA_PSK`. */
        private val WIFI_KEY = Regex("\"[^\"]+\"(?=-?(?:WPA_|WEP|NONE|SAE|OWE|SUITE_B))")

        // Only where an address is written (`/1.2.3.4`, `1.2.3.4:443`, `inet 1.2.3.4`…): a version has the same shape.
        private val IPV4 =
            Regex(
                "(?i)(?<=/|\\binet |\\baddr[=: ]|\\baddress[=: ]|\\bip[=: ]|\\bsrc[=: ]|\\bdst[=: ]|\\bvia |\\bpeer |\\bgateway[=: ]|\\bserver[=: ])" +
                    "(?:\\d{1,3}\\.){3}\\d{1,3}(?![\\w.])|(?<![\\w.\\-])(?:\\d{1,3}\\.){3}\\d{1,3}(?=:\\d{1,5}(?!\\d))",
            )

        // Internet addresses (2xxx: / 3xxx:) and link-local ones (fe80::), made from the MAC address.
        private val IPV6 = Regex("(?i)(?<![0-9a-z:.])(?:[23][0-9a-f]{3}|fe80):(?=[0-9a-f:]*:[0-9a-f:]*:)[0-9a-f:]*[0-9a-f](?![0-9a-z:])")

        private fun isLocal(ip: String): Boolean {
            val b = ip.split('.').map { it.toInt() }
            return b.any { it > 255 } || b[0] == 0 || b[0] == 10 || b[0] == 127 || b[0] >= 224 ||
                (b[0] == 192 && b[1] == 168) || (b[0] == 172 && b[1] in 16..31) || (b[0] == 169 && b[1] == 254)
        }
        private val LAT_LON = Regex("(?i)\\b(lat|latitude|lon|lng|longitude)(\\s*(?:=|:)\\s*)-?\\d+\\.\\d+")

        /** Properties holding values of this unit only. */
        private val SECRET_PROPS = Regex("(?i)(serial|serialno|imei|meid|iccid|imsi|wifimac|wlan.?mac|btmac|bt.?addr|bdaddr|macaddr|\\.sn$|_sn$|uuid)")
        private val PROP = Regex("^\\[(.+?)]: \\[(.*)]$")

        @SuppressLint("HardwareIds")
        fun of(context: Context): Redactor {
            val values = ArrayList<String>()
            Shell.text("getprop").lineSequence().forEach { line ->
                val m = PROP.find(line.trim()) ?: return@forEach
                if (SECRET_PROPS.containsMatchIn(m.groupValues[1])) values += m.groupValues[2]
            }
            runCatching { Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) }.getOrNull()?.let { values += it }
            runCatching { Settings.Secure.getString(context.contentResolver, "bluetooth_address") }.getOrNull()?.let { values += it }
            runCatching { Settings.Secure.getString(context.contentResolver, "bluetooth_name") }.getOrNull()?.let { values += it }
            return Redactor(values)
        }
    }
}
