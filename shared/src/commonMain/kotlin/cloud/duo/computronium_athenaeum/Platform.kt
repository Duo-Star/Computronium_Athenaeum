package cloud.duo.computronium_athenaeum

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

/** Whether we're running on a mobile platform (Android). */
expect val isMobilePlatform: Boolean
