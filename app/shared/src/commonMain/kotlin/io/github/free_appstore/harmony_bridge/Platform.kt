package io.github.free_appstore.harmony_bridge

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
