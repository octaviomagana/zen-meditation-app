package com.example.model

enum class BellTone(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val baseFreqHz: Float,
    val harmonicRatios: FloatArray,
    val harmonicAmplitudes: FloatArray,
    val beatHz: Float,
    val decaySeconds: Float,
    val durationSeconds: Float
) {
    DEEP_SINGING_BOWL(
        id = "deep_singing_bowl",
        displayName = "Deep Singing Bowl",
        subtitle = "Warm bronze resonance",
        baseFreqHz = 196.0f, // G3
        harmonicRatios = floatArrayOf(1.0f, 2.756f, 5.404f, 8.933f),
        harmonicAmplitudes = floatArrayOf(0.62f, 0.24f, 0.10f, 0.04f),
        beatHz = 1.4f,
        decaySeconds = 2.1f,
        durationSeconds = 4.2f
    ),
    TEMPLE_BONSHO(
        id = "temple_bonsho",
        displayName = "Temple Bonsho",
        subtitle = "Low meditative sanctuary gong",
        baseFreqHz = 146.83f, // D3
        harmonicRatios = floatArrayOf(1.0f, 2.0f, 3.02f, 4.18f, 6.24f),
        harmonicAmplitudes = floatArrayOf(0.58f, 0.22f, 0.12f, 0.05f, 0.03f),
        beatHz = 0.8f,
        decaySeconds = 2.6f,
        durationSeconds = 4.8f
    ),
    TIBETAN_TINGSHA(
        id = "tibetan_tingsha",
        displayName = "Tibetan Tingsha",
        subtitle = "Crisp shimmering chime",
        baseFreqHz = 783.99f, // G5
        harmonicRatios = floatArrayOf(1.0f, 1.505f, 2.48f, 3.96f),
        harmonicAmplitudes = floatArrayOf(0.55f, 0.25f, 0.14f, 0.06f),
        beatHz = 2.8f,
        decaySeconds = 1.4f,
        durationSeconds = 3.2f
    ),
    CRYSTAL_LOTUS(
        id = "crystal_lotus",
        displayName = "Crystal Lotus Bowl",
        subtitle = "Pure luminous harmonic hum",
        baseFreqHz = 432.0f, // A4 432Hz
        harmonicRatios = floatArrayOf(1.0f, 2.0f, 3.0f),
        harmonicAmplitudes = floatArrayOf(0.74f, 0.18f, 0.08f),
        beatHz = 0.9f,
        decaySeconds = 2.0f,
        durationSeconds = 4.0f
    ),
    ZEN_WOODBLOCK(
        id = "zen_woodblock",
        displayName = "Zen Mokugyo",
        subtitle = "Gentle wooden posture tap",
        baseFreqHz = 392.0f, // G4
        harmonicRatios = floatArrayOf(1.0f, 1.58f, 2.41f),
        harmonicAmplitudes = floatArrayOf(0.68f, 0.22f, 0.10f),
        beatHz = 0.0f,
        decaySeconds = 0.18f,
        durationSeconds = 0.75f
    );

    companion object {
        fun fromId(id: String?): BellTone =
            entries.firstOrNull { it.id == id } ?: DEEP_SINGING_BOWL
    }
}
