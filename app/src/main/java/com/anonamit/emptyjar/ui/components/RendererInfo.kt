package com.anonamit.emptyjar.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.anonamit.emptyjar.jar3d.JarRendererDiagnostics
import com.anonamit.emptyjar.jar3d.JarRendererKind

/**
 * Renderer indicator for Settings → Developer.
 *
 * Wired to the live [JarRendererDiagnostics] state published by jar3d,
 * so a device test proves which path actually came up: full Filament
 * PBR glass, Filament with the simple-glass shader fallback, or the
 * Canvas pseudo-3D fallback (with the failure reason that caused it).
 */
object JarRendererInfo {

    /** Human-readable live renderer description for the Developer section. */
    @Composable
    fun rendererLabel(): String {
        val state by JarRendererDiagnostics.state.collectAsState()
        val base = when (state.kind) {
            JarRendererKind.UNKNOWN -> "Not initialised yet — open the jar first"
            JarRendererKind.FILAMENT ->
                "Filament PBR" +
                    if (state.refractionActive) " · refraction on" else ""
            JarRendererKind.FILAMENT_SIMPLE_GLASS ->
                "Filament · simple glass (shader fallback)"
            JarRendererKind.CANVAS_FALLBACK -> "Canvas fallback (Filament unavailable)"
        }
        val tier = state.qualityTier?.let { " · $it" } ?: ""
        val stepped = if (state.adaptiveStepDown) " · adaptive step-down" else ""
        val reason = state.failureReason?.let { "\n$it" } ?: ""
        return base + tier + stepped + reason
    }
}
