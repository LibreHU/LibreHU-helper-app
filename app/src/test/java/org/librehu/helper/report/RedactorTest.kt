package org.librehu.helper.report

import org.junit.Assert.assertEquals
import org.junit.Test

class RedactorTest {
    private val r = Redactor(emptyList())

    private fun masked(
        from: String,
        to: String,
    ) = assertEquals(to, r.apply(from))

    private fun kept(line: String) = assertEquals(line, r.apply(line))

    @Test
    fun `Wi-Fi names`() {
        masked("Trying to associate with SSID 'My Home'", "Trying to associate with SSID <redacted>")
        masked("(SSID='My Home' freq=2412 MHz)", "(SSID=<redacted> freq=2412 MHz)")
        masked("SSID: \"My Home\", BSSID: any", "SSID: <redacted>, BSSID: any")
        masked("SSID: My Home, BSSID: 02:00:00:11:22:33, RSSI: -50", "SSID: <redacted>, BSSID: xx:xx:xx:xx:xx:xx, RSSI: -50")
        masked("mWifiInfo SSID: Cafe", "mWifiInfo SSID: <redacted>")
        masked("connect to \"My Home\"WPA_PSK uid 1000", "connect to <redacted>WPA_PSK uid 1000")
        kept("SSID: <unknown ssid>, BSSID: <none>")
        kept("ssid=\"\" hidden=0")
        kept("BSSID: any")
        kept("no ssid here")
    }

    @Test
    fun `Internet addresses`() {
        masked("connected to /203.0.113.7:443", "connected to /<redacted>:443")
        masked("tcp 203.0.113.7:5228 ESTABLISHED", "tcp <redacted>:5228 ESTABLISHED")
        masked("inet 198.51.100.4/24 brd 1", "inet <redacted>/24 brd 1")
        masked("inet6 2001:db8:1:2:a:b:c:d/64 scope global", "inet6 <redacted>/64 scope global")
        masked("inet6 fe80::1234:56ff:fe78:9abc/64", "inet6 <redacted>/64")
    }

    @Test
    fun `local addresses, versions and times stay`() {
        kept("inet 192.168.43.1/24 brd 192.168.43.255")
        kept("connect /10.0.0.2:5277 from /127.0.0.1:40000, bind 0.0.0.0:5353")
        kept("firmware rgx.fw.22.68.54.30, driver 1.11.4.5, version 22.68.54.30 loaded")
        kept("12-22 10:11:12.345  1234  5678 I tag: 2026-12-22 10:11:12")
        kept("exif 2026:12:22 10:11:12")
        kept("std::vector fe80 dead:beef")
    }
}
