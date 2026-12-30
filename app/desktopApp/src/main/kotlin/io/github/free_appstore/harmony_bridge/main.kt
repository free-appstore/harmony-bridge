package io.github.free_appstore.harmony_bridge

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "harmony-bridge",
    ) {
        App()
    }
}
