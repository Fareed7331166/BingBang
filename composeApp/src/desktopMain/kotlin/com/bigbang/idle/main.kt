package com.bigbang.idle

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.bigbang.idle.ads.FakeAdProvider
import java.io.File

/** Desktop = the fast dev loop: `./gradlew :composeApp:run`. Ads are simulated by [FakeAdProvider]. */
fun main() = application {
    val ads = remember { FakeAdProvider() }
    val platform = remember { desktopPlatform(ads) }
    Window(
        onCloseRequest = ::exitApplication,
        title = "Big Bang Idle",
        state = rememberWindowState(width = 420.dp, height = 860.dp),
    ) {
        App(platform, ads)
    }
}

fun desktopPlatform(
    ads: FakeAdProvider,
    saveFile: File = File(System.getProperty("user.home"), ".bigbangidle/save.json"),
): PlatformServices =
    PlatformServices(
        storage = FileSaveStorage(saveFile),
        ads = ads,
        clock = GameClock { System.currentTimeMillis() },
    )

class FileSaveStorage(private val file: File) : SaveStorage {
    override fun read(): String? = runCatching { if (file.exists()) file.readText() else null }.getOrNull()

    override fun write(data: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(data)
        }
    }
}
