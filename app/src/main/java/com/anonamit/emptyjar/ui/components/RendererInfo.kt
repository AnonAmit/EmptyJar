package com.anonamit.emptyjar.ui.components

import androidx.compose.runtime.Composable

/**
 * Renderer indicator for Settings → Developer. Since v4.0.0 the jar
 * is painted with Compose Canvas; there is no native engine.
 */
object JarRendererInfo {
    @Composable
    fun rendererLabel(): String = "Compose Canvas · painted jar, no native engine"
}
