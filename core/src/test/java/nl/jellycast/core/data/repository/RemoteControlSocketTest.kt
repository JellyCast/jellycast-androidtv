package nl.jellycast.core.data.repository

import org.jellyfin.sdk.api.client.util.AuthorizationHeaderBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteControlSocketTest {
    private val header =
        AuthorizationHeaderBuilder.buildHeader(
            clientName = "JellyCast",
            clientVersion = "0.1.68",
            deviceId = "device-1",
            deviceName = "Chromecast",
            accessToken = "token1",
        )

    private fun request(baseUrl: String = "http://192.168.1.4:8096/") =
        remoteControlSocketRequest(baseUrl, "abc+123", "device 1", header)

    @Test
    fun `the token goes in ApiKey, which Jellyfin 12 reads, and not in api_key`() {
        val url = request().url

        assertEquals("abc+123", url.queryParameter("ApiKey"))
        assertNull(url.queryParameter("api_key"))
        assertEquals("device 1", url.queryParameter("deviceId"))
        assertEquals("/socket", url.encodedPath)
    }

    @Test
    fun `the socket sends the same MediaBrowser authorization header as the REST calls`() {
        val authorization = request().header("Authorization").orEmpty()

        assertTrue(authorization.startsWith("MediaBrowser "))
        assertTrue(authorization.contains("Client=\"JellyCast\""))
        assertTrue(authorization.contains("DeviceId=\"device-1\""))
        assertTrue(authorization.contains("Version=\"0.1.68\""))
        assertTrue(authorization.contains("Token=\"token1\""))
    }

    @Test
    fun `an https server gets a secure socket`() {
        // OkHttp reports ws and wss as http and https.
        assertTrue(request("https://media.example.org").url.isHttps)
        assertFalse(request("http://192.168.1.4:8096").url.isHttps)
    }

    @Test
    fun `only 401 and 403 count as a refused token`() {
        assertTrue(isAuthRejection(401))
        assertTrue(isAuthRejection(403))
        assertFalse(isAuthRejection(500))
        assertFalse(isAuthRejection(502))
    }
}
