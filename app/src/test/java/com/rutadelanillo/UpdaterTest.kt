package com.rutadelanillo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdaterTest {
    @Test
    fun leeLaReleaseDeGitHub() {
        val json = """
            {"tag_name":"v1.2","name":"Versión 1.2","body":"Botón de +10",
             "assets":[
               {"name":"notas.txt","browser_download_url":"https://x/notas.txt","size":10},
               {"name":"ruta-del-anillo-3.apk","browser_download_url":"https://x/ruta-del-anillo-3.apk","size":700000}
             ]}
        """.trimIndent()
        val r = Updater.parse(json)!!
        assertEquals("Versión 1.2", r.name)
        assertEquals(3L, r.versionCode)
        assertEquals("https://x/ruta-del-anillo-3.apk", r.url)
        assertEquals(700000L, r.size)
        assertEquals("Botón de +10", r.notes)
    }

    @Test
    fun ignoraReleasesSinApkValido() {
        assertNull(Updater.parse("""{"tag_name":"v9","assets":[{"name":"app-release.apk","browser_download_url":"u"}]}"""))
        assertNull(Updater.parse("""{"tag_name":"v9"}"""))
    }
}
