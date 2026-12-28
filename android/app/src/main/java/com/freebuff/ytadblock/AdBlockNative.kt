package com.freebuff.ytadblock

/**
 * JNI bridge into the Rust library.
 *
 * The library name must match `[lib] name` in src-tauri/Cargo.toml.
 * The JNI symbol is declared in src-tauri/src/lib.rs.
 */
internal object AdBlockNative {
    init {
        System.loadLibrary("ytadblock_lib")
    }

    external fun shouldBlock(url: String, sourceUrl: String): Boolean

    fun isBlocked(url: String, sourceUrl: String): Boolean {
        return try {
            shouldBlock(url, sourceUrl)
        } catch (t: Throwable) {
            false
        }
    }
}
