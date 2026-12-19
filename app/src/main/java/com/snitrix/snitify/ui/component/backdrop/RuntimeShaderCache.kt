/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 *
 * Vendored so the library ships as source with this app (binary AARs compiled
 * against older Compose broke at runtime) and to add a backdrop resolution
 * scale for cheaper effect rendering. KMP expect/actual declarations were
 * merged into this single Android source set. Package renamed accordingly.
 */
package com.snitrix.snitify.ui.component.backdrop

import org.intellij.lang.annotations.Language

sealed interface RuntimeShaderCache {

    fun obtainRuntimeShader(key: String, @Language("AGSL") string: String): RuntimeShader

    fun obtainRuntimeShaderOrNull(key: String, @Language("AGSL") string: String): RuntimeShader? {
        return try {
            obtainRuntimeShader(key, string)
        } catch (_: Throwable) {
            null
        }
    }
}

internal class RuntimeShaderCacheImpl : RuntimeShaderCache {

    private val runtimeShaders = mutableMapOf<String, RuntimeShader>()
    private val failedShaderKeys = mutableSetOf<String>()

    override fun obtainRuntimeShader(key: String, string: String): RuntimeShader {
        return runtimeShaders.getOrPut(key) { RuntimeShader(string) }
    }

    override fun obtainRuntimeShaderOrNull(key: String, string: String): RuntimeShader? {
        if (key in failedShaderKeys) return null
        runtimeShaders[key]?.let { return it }
        return try {
            RuntimeShader(string).also { runtimeShaders[key] = it }
        } catch (_: Throwable) {
            failedShaderKeys.add(key)
            null
        }
    }

    fun clear() {
        runtimeShaders.clear()
    }
}
