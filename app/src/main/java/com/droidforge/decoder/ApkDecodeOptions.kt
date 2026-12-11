package com.droidforge.decoder

/**
 * User-selected APK decode options.
 * The untouched APK and original compiled XML remain in the private backup.
 */
data class ApkDecodeOptions(
    val decompileResources: Boolean = true,
    val decompileClassesDex: Boolean = true,
    val decompileAllDex: Boolean = false,
    val createNoMedia: Boolean = true,
    val decodeAdditionalXml: Boolean = false,
    val useBuiltInFramework: Boolean = true
)
