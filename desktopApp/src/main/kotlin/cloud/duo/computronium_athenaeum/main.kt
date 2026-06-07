package cloud.duo.computronium_athenaeum

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Computronium Athenaeum",
        state = WindowState(
            width = 1200.dp,
            height = 750.dp,
        ),
        resizable = true,
    ) {
        App()
    }
}
