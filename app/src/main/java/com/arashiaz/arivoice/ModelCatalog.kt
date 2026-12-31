package com.arashiaz.arivoice

/** Static model files only; no command, audio or prompt is sent to these hosts. */
object ModelCatalog {
    const val PERSIAN_STT = "https://alphacephei.com/vosk/models/vosk-model-small-fa-0.42.zip"
    const val ENGLISH_STT = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
    // SHA-256 of the official archives (checked 2026-12-31) so a corrupted or swapped file is rejected.
    const val PERSIAN_STT_SHA256 = "977cb5faa538f3a835ccfd35f5f6d8284b5c450b89c700b9bd4736b66536ad46"
    const val ENGLISH_STT_SHA256 = "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498"
    // Official Qwen GGUF repository, pinned revision. License: Apache 2.0.
    const val CHAT = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/9217f5db79a29953eb74d5343926648285ec7e67/qwen2.5-0.5b-instruct-q4_k_m.gguf"
    const val CHAT_SHA256 = "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"
}
