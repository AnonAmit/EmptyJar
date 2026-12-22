package com.anonamit.emptyjar.jar3d.render

import android.util.Log
import androidx.compose.ui.graphics.Color
import com.anonamit.emptyjar.jar3d.JarQuality
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Skybox
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.filamat.MaterialBuilder
import io.github.sceneview.loaders.MaterialLoader

/**
 * Materials and environment for the jar scene (v3.0.0, neutral studio).
 *
 * Glass is a custom Filament material compiled at runtime with filamat's
 * MaterialBuilder (screen-space refraction on HIGH/BALANCED, a fresnel
 * blend on LITE). Crack lines are fed into the glass shader through the
 * `crackMap` sampler so the break ceremony needs no overlay mesh.
 *
 * Failure handling (v2 swallowed this silently, which is one way the jar
 * could end up as flat translucent plastic with no trace of why):
 *  1. Refraction shader fails  -> retry the simple fresnel shader.
 *  2. Simple shader fails      -> translucent colour instance.
 * Every downgrade is logged (tag `EmptyJarJar`) and recorded in
 * [JarMaterials.glassFailureReason] for [com.anonamit.emptyjar.jar3d.JarRendererDiagnostics].
 *
 * Paper, lid, ground and motes use SceneView's MaterialLoader instances.
 * Palette is neutral throughout: clear glass, brushed-silver lid, ivory
 * paper, slate contact shadow. No amber anywhere.
 */

internal const val JAR_LOG_TAG = "EmptyJarJar"

/** Resolved (non-AUTO) quality tier with its concrete budgets. */
enum class ResolvedTier(
    val shadowMapSize: Int,
    val slipCap: Int,
    val moteCount: Int,
    val latheSegments: Int,
    val refraction: Boolean,
    val iblIntensity: Float
) {
    // v3: IBL intensity roughly halved vs v2 (26000/22000/16000). v2's IBL
    // wash flattened directional shading and shadow contrast; depth now
    // comes from the key light + softbox reflections, not ambient flood.
    HIGH(shadowMapSize = 2048, slipCap = 140, moteCount = 24, latheSegments = 80, refraction = true, iblIntensity = 15000f),
    BALANCED(shadowMapSize = 1024, slipCap = 90, moteCount = 14, latheSegments = 64, refraction = true, iblIntensity = 13000f),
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
    /** True when the custom glass shader is active (crack sampler available). */
    val glassHasCrackSampler: Boolean,
    /** True when the active glass shader uses screen-space refraction. */
    val glassRefractionActive: Boolean,
    /** Why glass degraded, or null when the intended shader compiled. */
    val glassFailureReason: String?,
    val paperInstances: List<MaterialInstance>,
    val lidInstance: MaterialInstance,
    val groundInstance: MaterialInstance,
    val moteInstance: MaterialInstance,
    val crackTextures: List<Texture>,
    val emptyTexture: Texture,
    val indirectLight: IndirectLight,
    val skybox: Skybox,
    private val ownedMaterials: List<Material>,
    private val ownedTextures: List<Texture>,
    private val cubemapTextures: List<Texture>
) {
    private val crackSampler: TextureSampler = TextureSampler().apply {
        setMagFilter(TextureSampler.MagFilter.LINEAR)
        setMinFilter(TextureSampler.MinFilter.LINEAR)
        setWrapModeS(TextureSampler.WrapMode.CLAMP_TO_EDGE)
        setWrapModeT(TextureSampler.WrapMode.CLAMP_TO_EDGE)
    }

    /** Shows crack reveal [step] (-1 clears cracks). No-op on fallback glass. */
    fun setCrackStep(step: Int) {
        if (!glassHasCrackSampler) return
        val texture = if (step < 0) emptyTexture else crackTextures[step.coerceIn(0, crackTextures.size - 1)]
        glassInstance.setParameter("crackMap", texture, crackSampler)
    }

    fun destroy(engine: Engine) {
        // MaterialLoader instances are owned by the loader; destroy only ours.
        if (ownedMaterials.isNotEmpty()) {
            engine.destroyMaterialInstance(glassInstance)
        }
        for (material in ownedMaterials) {
            engine.destroyMaterial(material)
        }
        for (texture in ownedTextures) engine.destroyTexture(texture)
        engine.destroyIndirectLight(indirectLight)
        engine.destroySkybox(skybox)
        for (texture in cubemapTextures) engine.destroyTexture(texture)
    }
}

private fun glassFragment(refraction: Boolean): String {
    return if (refraction) {
        // Clear glass: near-white base, IOR 1.52, high transmission, thin
        // absorption that eats a trace of red so thick edges (base, rim)
        // read faintly aqua like real soda-lime glass — never amber.
        // Emissive fresnel is deliberately tiny (v2 used 0.30 warm, which
        // washed the whole silhouette into a flat gradient); the rim now
        // comes from real env reflection + the rim light.
        """
        void material(inout MaterialInputs material) {
            prepareMaterial(material);
            vec4 crack = texture(materialParams_crackMap, getUV0());
            float fresnel = pow(1.0 - saturate(dot(getWorldNormal(), getWorldViewVector())), 3.0);
            material.baseColor = vec4(mix(vec3(0.985, 0.995, 1.0), vec3(1.0), crack.a * 0.7), 1.0);
            material.roughness = 0.04;
            material.metallic = 0.0;
            material.reflectance = 0.5;
            material.transmission = 1.0;
            material.ior = 1.52;
            material.thickness = 0.28;
            material.absorption = vec3(0.045, 0.018, 0.006);
            material.emissive = vec4(vec3(1.0) * (fresnel * 0.07) + crack.rgb * crack.a * 0.85, 1.0);
        }
        """.trimIndent()
    } else {
        // LITE / degraded glass: fresnel alpha so face-on glass nearly
        // disappears and edges catch light — still clear and neutral.
        """
        void material(inout MaterialInputs material) {
            prepareMaterial(material);
            vec4 crack = texture(materialParams_crackMap, getUV0());
            float fresnel = pow(1.0 - saturate(dot(getWorldNormal(), getWorldViewVector())), 2.5);
            material.baseColor = vec4(0.96, 0.98, 1.0, 0.08 + fresnel * 0.48 + crack.a * 0.5);
            material.roughness = 0.05;
            material.metallic = 0.0;
            material.reflectance = 0.7;
            material.emissive = vec4(vec3(1.0) * fresnel * 0.10 + crack.rgb * crack.a * 0.8, 1.0);
        }
        """.trimIndent()
    }
}

/**
 * Compiles the custom glass material. Returns the instance, or null (with
 * the failure logged) so the caller can step down a level.
 */
private fun compileGlassMaterial(
    engine: Engine,
    refraction: Boolean,
    ownedMaterials: MutableList<Material>
): MaterialInstance? {
    return try {
        MaterialBuilder.init()
        val builder = MaterialBuilder()
            .name(if (refraction) "EmptyJarGlass" else "EmptyJarGlassSimple")
            .shading(MaterialBuilder.Shading.LIT)
            .blending(MaterialBuilder.BlendingMode.TRANSPARENT)
            .transparencyMode(MaterialBuilder.TransparencyMode.TWO_PASSES_TWO_SIDES)
            .depthWrite(false)
            .doubleSided(true)
            .require(MaterialBuilder.VertexAttribute.UV0)
            .samplerParameter(
                MaterialBuilder.SamplerType.SAMPLER_2D,
                MaterialBuilder.SamplerFormat.FLOAT,
                MaterialBuilder.ParameterPrecision.DEFAULT,
                "crackMap"
            )
            .material(glassFragment(refraction))
        if (refraction) {
            builder.refractionMode(MaterialBuilder.RefractionMode.SCREEN_SPACE)
            builder.refractionType(MaterialBuilder.RefractionType.SOLID)
        }
        // filamat's build() returns a MaterialPackage (compiled blob), not a
        // Material; an invalid package means the shader failed to compile.
        val materialPackage = builder.build()
        if (!materialPackage.isValid) {
            Log.w(JAR_LOG_TAG, "Glass material package invalid (refraction=$refraction)")
            return null
        }
        val payload = materialPackage.buffer
        val material = Material.Builder()
            .payload(payload, payload.remaining())
            .build(engine)
        ownedMaterials.add(material)
        material.createInstance()
    } catch (t: Throwable) {
        Log.w(JAR_LOG_TAG, "Glass material compile failed (refraction=$refraction)", t)
        null
    }
}

/**
 * Builds every material + the neutral studio environment. Throws only if
 * Filament itself is unusable; the caller treats that as an engine failure
 * and falls back to Canvas (recording the reason in diagnostics).
 */
fun buildJarMaterials(
    engine: Engine,
    materialLoader: MaterialLoader,
    tier: ResolvedTier,
    darkTheme: Boolean = false
): JarMaterials {
    val ownedMaterials = mutableListOf<Material>()
    val ownedTextures = mutableListOf<Texture>()

    // --- Textures -----------------------------------------------------------
    val paperTextures = (0 until 4).map { variant ->
        createTexture2D(engine, paperBitmap(variant)).also { ownedTextures.add(it) }
    }
    val groundTexture = createTexture2D(engine, groundBitmap()).also { ownedTextures.add(it) }
    val moteTexture = createTexture2D(engine, moteBitmap(), mipmaps = false).also { ownedTextures.add(it) }
    val emptyTexture = createTexture2D(engine, emptyBitmap(), mipmaps = false).also { ownedTextures.add(it) }
    val crackTextures = (0 until CRACK_STEPS).map { step ->
        createTexture2D(engine, crackBitmap(step), mipmaps = false).also { ownedTextures.add(it) }
    }
    // Separate cubemaps: contrasty studio for reflections, near-flat
    // background-matched studio for the visible skybox (see JarTextures).
    val iblCubemap = createCubemap(engine, iblCubemapFaceBitmaps(darkTheme))
    val skyboxCubemap = createCubemap(engine, skyboxCubemapFaceBitmaps(darkTheme))

    // --- Environment (IBL reflections + matching skybox) --------------------
    val indirectLight = IndirectLight.Builder()
        .reflections(iblCubemap)
        .intensity(tier.iblIntensity)
        .build(engine)
    val skybox = Skybox.Builder()
        .environment(skyboxCubemap)
        .build(engine)

    // --- Glass (two-stage shader fallback, never silent) --------------------
    var glassFailureReason: String? = null
    var glassRefractionActive = false
    var glassInstance: MaterialInstance? = null
    if (tier.refraction) {
        glassInstance = compileGlassMaterial(engine, refraction = true, ownedMaterials)
        if (glassInstance != null) {
            glassRefractionActive = true
        } else {
            glassFailureReason = "Refraction glass shader failed to compile; using simple fresnel glass"
            Log.w(JAR_LOG_TAG, glassFailureReason)
        }
    }
    if (glassInstance == null) {
        glassInstance = compileGlassMaterial(engine, refraction = false, ownedMaterials)
        if (glassInstance == null) {
            val reason = "Custom glass shader failed to compile; using translucent colour instance"
            glassFailureReason = listOfNotNull(glassFailureReason, reason).joinToString("; ")
            Log.w(JAR_LOG_TAG, reason)
        }
    }
    val glassHasCrackSampler = glassInstance != null
    val resolvedGlassInstance: MaterialInstance = glassInstance ?: materialLoader.createColorInstance(
        // Clear ice-neutral, low alpha: last-resort glass must still not
        // look like translucent brown plastic.
        Color(0.90f, 0.95f, 1.0f, 0.16f),
        metallic = 0f,
        roughness = 0.05f,
        reflectance = 0.8f
    )

    // --- Paper / lid / ground / motes via MaterialLoader --------------------
    val paperInstances = paperTextures.map { texture ->
        materialLoader.createTextureInstance(
            texture,
            isOpaque = true,
            metallic = 0f,
            roughness = 0.85f,
            reflectance = 0.4f
        )
    }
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

    val materials = JarMaterials(
        glassInstance = resolvedGlassInstance,
        glassHasCrackSampler = glassHasCrackSampler,
        glassRefractionActive = glassRefractionActive,
        glassFailureReason = glassFailureReason,
        paperInstances = paperInstances,
        lidInstance = lidInstance,
        groundInstance = groundInstance,
        moteInstance = moteInstance,
        crackTextures = crackTextures,
        emptyTexture = emptyTexture,
        indirectLight = indirectLight,
        skybox = skybox,
        ownedMaterials = ownedMaterials,
        ownedTextures = ownedTextures,
        cubemapTextures = listOf(iblCubemap, skyboxCubemap)
    )
    materials.setCrackStep(-1)
    return materials
}
