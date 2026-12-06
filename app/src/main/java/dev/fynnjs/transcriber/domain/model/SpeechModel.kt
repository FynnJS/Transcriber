package dev.fynnjs.transcriber.domain.model

/** The native engine that runs a catalog entry. */
enum class ModelEngine {
    WHISPER,
    PARAKEET,
}

/**
 * The speech models the app can run on-device.
 *
 * URLs, sizes and SHA-256 checksums are pinned so a download can be verified before it is used.
 * [engine] selects the native API: whisper.cpp for the ggml Whisper files and the Parakeet API
 * that ships in the same library for [PARAKEET_V3].
 *
 * The order is the order of the model pickers: default, the speed/accuracy compromise, the
 * German accuracy option, then the small fast Whisper model.
 */
enum class SpeechModel(
    val id: String,
    val displayName: String,
    val fileName: String,
    val approxBytes: Long,
    val sha256: String,
    val downloadUrl: String,
    val engine: ModelEngine,
) {
    SMALL(
        id = "small",
        displayName = "Small",
        fileName = "ggml-small-q5_1.bin",
        approxBytes = 190_085_487L,
        sha256 = "ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin",
        engine = ModelEngine.WHISPER,
    ),

    /**
     * NVIDIA Parakeet TDT 0.6B v3, converted to ggml by the whisper.cpp project.
     *
     * It covers 25 European languages including German, detects the language on its own and
     * punctuates and capitalises. Unlike Whisper it always encodes exactly the audio it is
     * given instead of padding every call to 30 seconds, so the 30-second windows with 2 s
     * overlap cost almost no extra compute. Weight licence: CC BY 4.0.
     */
    PARAKEET_V3(
        id = "parakeet-v3",
        displayName = "Parakeet V3",
        fileName = "ggml-parakeet-tdt-0.6b-v3-q8_0.bin",
        approxBytes = 668_757_119L,
        sha256 = "4d64e9e96c2792186d072fde0034df0ad670cf680a2f53069052ead827fd600e",
        downloadUrl = "https://huggingface.co/ggml-org/parakeet-GGUF/resolve/main/ggml-parakeet-tdt-0.6b-v3-q8_0.bin",
        engine = ModelEngine.PARAKEET,
    ),

    /**
     * Multilingual large-v3 with the distilled 4-layer decoder: much better German accuracy
     * than small at roughly three times the file size and noticeably more compute.
     */
    LARGE_V3_TURBO(
        id = "large-v3-turbo",
        displayName = "Large v3 Turbo",
        fileName = "ggml-large-v3-turbo-q5_0.bin",
        approxBytes = 574_041_195L,
        sha256 = "394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-large-v3-turbo-q5_0.bin",
        engine = ModelEngine.WHISPER,
    ),

    BASE(
        id = "base",
        displayName = "Base",
        fileName = "ggml-base-q5_1.bin",
        approxBytes = 59_707_625L,
        sha256 = "422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin",
        engine = ModelEngine.WHISPER,
    ),
    ;

    companion object {
        val DEFAULT = SMALL

        fun fromId(id: String?): SpeechModel =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
