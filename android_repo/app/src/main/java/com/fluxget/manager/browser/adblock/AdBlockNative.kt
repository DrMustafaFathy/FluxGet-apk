package com.fluxget.manager.browser.adblock

import android.util.Log

/**
 * JNI binding to Brave's `adblock-rust` engine (`libfluxget_adblock.so`).
 *
 * Gracefully sets [isAvailable] to `false` when the native library has not been built
 * (for example during JVM unit tests or before the native GitHub Actions workflow runs),
 * allowing [AdBlockManager] to fall back cleanly without crashing.
 */
internal object AdBlockNative {

    private const val TAG = "AdBlockNative"
    private const val LIB_NAME = "fluxget_adblock"

    @Volatile
    var isAvailable: Boolean = false
        private set

    init {
        isAvailable = try {
            System.loadLibrary(LIB_NAME)
            true
        } catch (t: Throwable) {
            try {
                Log.w(TAG, "lib$LIB_NAME.so not loaded; falling back to Kotlin engine (${t.message})")
            } catch (_: Throwable) {
            }
            false
        }
    }

    external fun nativeCreateEmpty(): Long

    external fun nativeLoadSerialized(
        serializedPath: String,
        resourcesPath: String
    ): Long

    external fun nativeBuildAndSave(
        listPaths: Array<String>,
        resourcesPath: String,
        cacheOutPath: String
    ): Long

    external fun nativeReplaceFromFiles(
        handle: Long,
        listPaths: Array<String>,
        resourcesPath: String,
        cacheOutPath: String
    ): Boolean

    /**
     * Returns:
     * - `""` when allowed
     * - `"B"` when blocked outright
     * - `"R|<data-uri>"` when redirected to a surrogate resource
     * - `"W|<url>"` when rewritten (`$removeparam`)
     */
    external fun nativeCheckRequest(
        handle: Long,
        url: String,
        sourceUrl: String,
        requestType: String,
        method: String
    ): String

    external fun nativeUrlCosmeticResources(
        handle: Long,
        url: String
    ): String

    external fun nativeHiddenClassIdSelectors(
        handle: Long,
        classesJson: String,
        idsJson: String,
        exceptionsJson: String
    ): String

    external fun nativeDestroy(handle: Long)
}
