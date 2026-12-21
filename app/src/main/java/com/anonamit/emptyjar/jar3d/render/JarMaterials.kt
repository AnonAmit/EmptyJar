package com.anonamit.emptyjar.jar3d.render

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
 * Materials and environment for the jar scene.
 *
 * Glass is a custom Filament material compiled at runtime with filamat's
 * MaterialBuilder (screen-space refraction on HIGH/BALANCED, a simple
 * fresnel blend on LITE). Crack lines are fed into the glass shader through
 * the `crackMap` sampler so the break ceremony needs no overlay mesh.
 * If runtime material compilation fails for any reason, glass falls back to
 * a translucent SceneView colour instance and the scene still renders.
 *
 * Paper, lid, ground and motes use SceneView's MaterialLoader instances.
 */

/** Resolved (non-AUTO) quality tier with its concrete budgets. */
enum class ResolvedTier(
    val shadowMapSize: Int,
    val slipCap: Int,
    val moteCount: Int,
    val latheSegments: Int,
    val refraction: Boolean,
    val iblIntensity: Float
) {
    HIGH(shadowMapSize = 2048, slipCap = 140, moteCount = 28, latheSegments = 72, refraction = true, iblIntensity = 26000f),
    BALANCED(shadowMapSize = 1024, slipCap = 90, moteCount = 16, latheSegments = 56, refraction = true, iblIntensity = 22000f),
    LITE(shadowMapSize = 0, slipCap = 50, moteCount = 0, latheSegments = 40, refraction = false, iblIntensity = 16000f)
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
    private val cubemapTexture: Texture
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
        engine.destroyTexture(cubemapTexture)
    }
}

private fun glassFragment(refraction: Boolean): String {
    return if (refraction) {
        """
        void material(inout MaterialInputs material) {
            prepareMaterial(material);
            vec4 crack = texture(materialParams_crackMap, getUV0());
            float fresnel = pow(1.0 - saturate(dot(getWorldNormal(), getWorldViewVector())), 3.0);
            material.baseColor = vec4(mix(vec3(0.99, 0.97, 0.93), vec3(1.0), crack.a * 0.7), 1.0);
            material.roughness = 0.07;
            material.metallic = 0.0;
            material.reflectance = 0.5;
            material.transmission = 1.0;
            material.ior = 1.5;
            material.thickness = 0.4;
            material.absorption = vec3(0.02, 0.03, 0.05);
            material.emissive = vec4(vec3(1.0, 0.98, 0.92) * (fresnel * 0.30) + crack.rgb * crack.a * 0.85, 1.0);
        }
        """.trimIndent()
    } else {
        """
        void material(inout MaterialInputs material) {
            prepareMaterial(material);
            vec4 crack = texture(materialParams_crackMap, getUV0());
            float fresnel = pow(1.0 - saturate(dot(getWorldNormal(), getWorldViewVector())), 2.5);
            material.baseColor = vec4(0.98, 0.96, 0.92, 0.14 + fresnel * 0.35 + crack.a * 0.5);
            material.roughness = 0.12;
            material.metallic = 0.0;
            material.reflectance = 0.6;
            material.emissive = vec4(vec3(1.0, 0.98, 0.92) * fresnel * 0.25 + crack.rgb * crack.a * 0.8, 1.0);
        }
        """.trimIndent()
    }
}

/**
 * Builds every material + the IBL environment. Throws only if Filament itself
 * is unusable; the caller treats that as an engine failure and falls back.
 */
fun buildJarMaterials(engine: Engine, materialLoader: MaterialLoader, tier: ResolvedTier): JarMaterials {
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
    val cubemapTexture = createCubemap(engine, cubemapFaceBitmaps())

    // --- Environment (IBL reflections + matching skybox) --------------------
    val indirectLight = IndirectLight.Builder()
        .reflections(cubemapTexture)
        .intensity(tier.iblIntensity)
        .build(engine)
    val skybox = Skybox.Builder()
        .environment(cubemapTexture)
        .build(engine)

    // --- Glass (custom shader, colour-instance fallback) --------------------
    var glassHasCrackSampler = false
    val glassInstance: MaterialInstance = try {
        MaterialBuilder.init()
        val builder = MaterialBuilder()
            .name("EmptyJarGlass")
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
            .material(glassFragment(tier.refraction))
        if (tier.refraction) {
            builder.refractionMode(MaterialBuilder.RefractionMode.SCREEN_SPACE)
            builder.refractionType(MaterialBuilder.RefractionType.SOLID)
        }
        // filamat's build() returns a MaterialPackage (compiled blob), not a
        // Material; an invalid package means the shader failed to compile.
        val materialPackage = builder.build()
        if (!materialPackage.isValid) {
            throw IllegalStateException("Glass material failed to compile")
        }
        val payload = materialPackage.buffer
        val material = Material.Builder()
            .payload(payload, payload.remaining())
            .build(engine)
        ownedMaterials.add(material)
        glassHasCrackSampler = true
        material.createInstance()
    } catch (t: Throwable) {
        glassHasCrackSampler = false
        materialLoader.createColorInstance(
            Color(0.98f, 0.96f, 0.92f, 0.18f),
            metallic = 0f,
            roughness = 0.08f,
            reflectance = 0.6f
        )
    }

    // --- Paper / lid / ground / motes via MaterialLoader --------------------
    val paperInstances = paperTextures.map { texture ->
        materialLoader.createTextureInstance(
            texture,
            isOpaque = true,
            metallic = 0f,
            roughness = 0.92f,
            reflectance = 0.35f
        )
    }
    val lidInstance = materialLoader.createColorInstance(
        Color(0.79f, 0.59f, 0.25f, 1f),
        metallic = 1f,
        roughness = 0.38f,
        reflectance = 0.9f
    )
    val groundInstance = materialLoader.createTextureInstance(
        groundTexture,
        isOpaque = false,
        metallic = 0f,
        roughness = 1f,
        reflectance = 0.2f
    )
    val moteInstance = materialLoader.createImageInstance(moteTexture)

    val materials = JarMaterials(
        glassInstance = glassInstance,
        glassHasCrackSampler = glassHasCrackSampler,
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
        cubemapTexture = cubemapTexture
    )
    materials.setCrackStep(-1)
    return materials
}
