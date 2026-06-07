package cloud.duo.computronium_athenaeum

class JVMPlatform: Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
}

actual fun getPlatform(): Platform = JVMPlatform()

actual val isMobilePlatform: Boolean = false
