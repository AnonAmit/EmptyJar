package com.anonamit.emptyjar.jar3d.render

import androidx.compose.ui.graphics.Color
import com.anonamit.emptyjar.diagnostics.EngineGuard
import com.anonamit.emptyjar.jar3d.JarQuality
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Skybox
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import io.github.sceneview.loaders.MaterialLoader

/**
 * Materials and environment for the jar scene (v3.0.3, neutral studio).
 *
 * v3.0.2 device crash: breadcrumbs proved the process died natively
 * inside buildJarMaterials on the CMF Phone 2 Pro (Mali-G615) after
 * Engine.create and MaterialLoader had already succeeded. The only
 * exotic native work in that step was filamat runtime shader
 * compilation (MaterialBuilder.init/build compiling the custom glass
 * GLSL — screen-space refraction, transmission, TWO_PASSES_TWO_SIDES —
 * on-device). Texture uploads and SceneView's own materials are the
 * standard path every SceneView app exercises.
 *
 * v3.0.3 therefore removes runtime material compilation entirely:
 *  - Glass is SceneView's precompiled `transparent_colored.filamat`
 *    (via MaterialLoader.createColorInstance with alpha < 1): clear
 *    ice-neutral PBR, low alpha, near-zero roughness, high reflectance
 *    so the studio IBL softboxes streak across it. No refraction —
 *    honest trade for a jar that actually opens.
 *  - Cracks move to a separate overlay mesh (same jar geometry,
 *    scaled 1.004) with SceneView's precompiled
 *    `transparent_textured.filamat`; setCrackStep swaps its texture.
 *  - The filamat dependency is dropped from the build altogether.
 *
 * Every sub-step is breadcrumbed via [EngineGuard.step] so any future
 * native death names the exact material/texture/environment step.
 * Palette is neutral throughout: clear glass, brushed-silver lid,
 * ivory paper, slate contact shadow. No amber anywhere.
 */

internal const val JAR_LOG_TAG = "EmptyJarJar"

/** Resolved (non-AUTO) quality tier with its concrete budgets. */
enum class ResolvedTier(
    val shadowMapSize: Int,
    val slipCap: Int,
    val moteCount: Int,
    val latheSegments: Int,
    /** Screen-space refraction: off on every tier since v3.0.3 (see header). */
    val refraction: Boolean,
    val iblIntensity: Float
) {
    // v3: IBL intensity roughly halved vs v2 (26000/22000/16000). v2's IBL
    // wash flattened directional shading and shadow contrast; depth now
    // comes from the key light + softbox reflections, not ambient flood.
    HIGH(shadowMapSize = 2048, slipCap = 140, moteCount = 24, latheSegments = 80, refraction = false, iblIntensity = 15000f),
    BALANCED(shadowMapSize = 1024, slipCap = 90, moteCount = 14, latheSegments = 64, refraction = false, iblIntensity = 13000f),
    LITE(shadowMapSize = 0, slipCap = 50, moteCount = 0, latheSegments = 48, refraction = false, iblIntensity = 11000f)
}

/** Maps the public [JarQuality] to a concrete tier, resolving AUTO by device class. */
fun resolveTier(quality: JarQuality, totalRamBytes: Long, cpuCores: Int): ResolvedTier {
    return when (quality) {
        JarQuality.HIGH -> ResolvedTier.HIGH
        JarQuality.BALANCED -> ResolvedTier.BALANCED
        JarQuality.LITE -> ResolvedTier.LITE
        JarQuality.AUTO -> {
            val gb = totalRamBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
            when {
                gb >= 5.5 && cpuCores >= 8 -> ResolvedTier.HIGH
                gb >= 2.8 -> ResolvedTier.BALANCED
                else -> ResolvedTier.LITE
            }
        }
    }
}

/** All GPU resources for one jar scene instance. Destroy with [destroy]. */
class JarMaterials(
    val glassInstance: MaterialInstance,
    /** Crack overlay instance (transparent textured, texture swapped per step). */
    val crackInstance: MaterialInstance,
    /** Why glass degraded, or null on the intended path. */
    val glassFailureReason: String?,
    val paperInstances: List<MaterialInstance>,
    val lidInstance: MaterialInstance,
    val groundInstance: MaterialInstance,
    val moteInstance: MaterialInstance,
    val crackTextures: List<Texture>,
    val emptyTexture: Texture,
    val indirectLight: IndirectLight,
    val skybox: Skybox,
    private val ownedTextures: List<Texture>,
    private val cubemapTextures: List<Texture>
) {
    private val crackSampler: TextureSampler = TextureSampler().apply {
        setMagFilter(TextureSampler.MagFilter.LINEAR)
        setMinFilter(TextureSampler.MinFilter.LINEAR)
        setWrapModeS(TextureSampler.WrapMode.CLAMP_TO_EDGE)
        setWrapModeT(TextureSampler.WrapMode.CLAMP_TO_EDGE)
    }

    /** Shows crack reveal [step] (-1 clears cracks to a transparent texture). */
    fun setCrackStep(step: Int) {
        val texture = if (step < 0) emptyTexture else crackTextures[step.coerceIn(0, crackTextures.size - 1)]
        // SceneView's textured materials expose the map as "texture"
        // (MaterialInstanceKt.setTexture default parameter name).
        crackInstance.setParameter("texture", texture, crackSampler)
    }

    fun destroy(engine: Engine) {
        // All material instances are owned by SceneView's MaterialLoader;
        // destroy only the textures/environment built here.
        for (texture in ownedTextures) engine.destroyTexture(texture)
        engine.destroyIndirectLight(indirectLight)
        engine.destroySkybox(skybox)
        for (texture in cubemapTextures) engine.destroyTexture(texture)
    }
}

/**
 * Builds every material + the neutral studio environment from
 * precompiled SceneView materials only — no runtime shader
 * compilation anywhere. Throws only if Filament itself is unusable;
 * the caller treats that as an engine failure and falls back to
 * Canvas (recording the reason in diagnostics).
 */
fun buildJarMaterials(
    engine: Engine,
    materialLoader: MaterialLoader,
    tier: ResolvedTier,
    darkTheme: Boolean = false
): JarMaterials {
    val ownedTextures = mutableListOf<Texture>()

    // --- Textures -----------------------------------------------------------
    EngineGuard.step("materials: paper textures")
    val paperTextures = (0 until 4).map { variant ->
        EngineGuard.step("materials: paper bitmap $variant")
        createTexture2D(engine, paperBitmap(variant), label = "paper$variant")
            .also { ownedTextures.add(it) }
    }
    EngineGuard.step("materials: ground/mote/empty textures")
    val groundTexture = createTexture2D(engine, groundBitmap(), label = "ground").also { ownedTextures.add(it) }
    val moteTexture = createTexture2D(engine, moteBitmap(), mipmaps = false, label = "mote").also { ownedTextures.add(it) }
    val emptyTexture = createTexture2D(engine, emptyBitmap(), mipmaps = false, label = "empty").also { ownedTextures.add(it) }
    EngineGuard.step("materials: crack textures")
    val crackTextures = (0 until CRACK_STEPS).map { step ->
        createTexture2D(engine, crackBitmap(step), mipmaps = false, label = "crack$step")
            .also { ownedTextures.add(it) }
    }
    // Separate cubemaps: contrasty studio for reflections, near-flat
    // background-matched studio for the visible skybox (see JarTextures).
    EngineGuard.step("materials: IBL cubemap upload")
    val iblCubemap = createCubemap(engine, iblCubemapFaceBitmaps(darkTheme), label = "ibl")
    EngineGuard.step("materials: skybox cubemap upload")
    val skyboxCubemap = createCubemap(engine, skyboxCubemapFaceBitmaps(darkTheme), label = "skybox")

    // --- Environment (IBL reflections + matching skybox) --------------------
    EngineGuard.step("materials: IndirectLight build")
    val indirectLight = IndirectLight.Builder()
        .reflections(iblCubemap)
        .intensity(tier.iblIntensity)
        .build(engine)
    EngineGuard.step("materials: Skybox build")
    val skybox = Skybox.Builder()
        .environment(skyboxCubemap)
        .build(engine)

    // --- Glass: precompiled transparent PBR (no runtime compile) ------------
    // Clear ice-neutral, low alpha so slips stay readable through the
    // wall; roughness near zero + high reflectance so the studio
    // softboxes draw bright streaks that define the silhouette.
    EngineGuard.step("materials: glass instance (precompiled transparent)")
    val glassInstance = materialLoader.createColorInstance(
        Color(0.92f, 0.96f, 1.0f, 0.20f),
        metallic = 0f,
        roughness = 0.06f,
        reflectance = 0.9f
    )
    // Crack overlay: transparent textured instance, texture swapped by
    // setCrackStep; starts on the fully transparent empty texture.
    EngineGuard.step("materials: crack overlay instance")
    val crackInstance = materialLoader.createTextureInstance(
        emptyTexture,
        isOpaque = false,
        metallic = 0f,
        roughness = 0.35f,
        reflectance = 0.6f
    )

    // --- Paper / lid / ground / motes via MaterialLoader --------------------
    EngineGuard.step("materials: paper instances")
    val paperInstances = paperTextures.map { texture ->
        materialLoader.createTextureInstance(
            texture,
            isOpaque = true,
            metallic = 0f,
            roughness = 0.85f,
            reflectance = 0.4f
        )
    }
    EngineGuard.step("materials: lid/ground/mote instances")
    // Brushed silver lid (v2 was brass 0.79/0.59/0.25 — a major amber source).
    val lidInstance = materialLoader.createColorInstance(
        Color(0.76f, 0.79f, 0.83f, 1f),
        metallic = 1f,
        roughness = 0.34f,
        reflectance = 0.9f
    )
    val groundInstance = materialLoader.createTextureInstance(
        groundTexture,
        isOpaque = false,
        metallic = 0f,
        roughness = 0.4f,
        reflectance = 0.55f
    )
    val moteInstance = materialLoader.createImageInstance(moteTexture)

    EngineGuard.step("materials: done")
    val materials = JarMaterials(
        glassInstance = glassInstance,
        crackInstance = crackInstance,
        glassFailureReason = null,
        paperInstances = paperInstances,
        lidInstance = lidInstance,
        groundInstance = groundInstance,
        moteInstance = moteInstance,
        crackTextures = crackTextures,
        emptyTexture = emptyTexture,
        indirectLight = indirectLight,
        skybox = skybox,
        ownedTextures = ownedTextures,
        cubemapTextures = listOf(iblCubemap, skyboxCubemap)
    )
    materials.setCrackStep(-1)
    return materials
}
