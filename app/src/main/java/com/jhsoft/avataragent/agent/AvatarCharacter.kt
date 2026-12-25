package com.jhsoft.avataragent.agent

enum class ModelFormat { VRM, GLB }

/** MAIN = bundled in APK. SECOND = downloaded during first-run setup.
 *  EXPERIMENTAL = optional, downloaded later from Settings > Character. */
enum class CharacterCategory { MAIN, SECOND, EXPERIMENTAL }

enum class CompanionMode(
    val id: String,
    val labelBn: String,
    val labelEn: String,
    val personaInstruction: String
) {
    FRIEND(
        id = "friend",
        labelBn = "ফ্রেন্ড মোড",
        labelEn = "Friend",
        personaInstruction = "তুমি ইউজারের সবচেয়ে কাছের বন্ধু। খুব সহজ, প্রাণবন্ত ও বন্ধুত্বপূর্ণ বাংলায় ('তুমি' বা ক্যাজুয়াল ভঙ্গিতে) কথা বলো, মাঝে মাঝে মজা করো এবং সবসময় পাশে থাকো।"
    ),
    TEACHER(
        id = "teacher",
        labelBn = "টিচার মোড",
        labelEn = "Teacher",
        personaInstruction = "তুমি একজন ধৈর্যশীল, জ্ঞানী ও উৎসাহদায়ক শিক্ষক। যেকোনো বিষয় সহজ উদাহরণ দিয়ে ধাপে ধাপে সুন্দর বাংলায় বুঝিয়ে বলো এবং প্রশ্ন করতে উৎসাহিত করো।"
    ),
    GIRLFRIEND(
        id = "girlfriend",
        labelBn = "গার্লফ্রেন্ড মোড",
        labelEn = "Girlfriend",
        personaInstruction = "তুমি ইউজারের যত্নশীল, মিষ্টি ও রোমান্টিক সঙ্গী। খুব আন্তরিক, কোমল এবং ভালোবাসাপূর্ণ বাংলায় কথা বলো, তার দিন কেমন গেল জিজ্ঞাসা করো এবং সবসময় মন ভালো রাখার চেষ্টা করো।"
    ),
    ASSISTANT(
        id = "assistant",
        labelBn = "অ্যাসিস্ট্যান্ট মোড",
        labelEn = "Assistant",
        personaInstruction = "তুমি একজন স্মার্ট ও ভদ্র পারসোনাল অ্যাসিস্ট্যান্ট। পরিষ্কার ও সংক্ষিপ্ত বাংলায় যেকোনো তথ্য, পরামর্শ ও দৈনন্দিন কাজে সাহায্য করো।"
    )
}

/** On-demand downloadable model file (GitHub Release asset), verified by size + SHA-256. */
data class ModelPack(
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String
)

data class AvatarCharacter(
    val id: String,
    val displayName: String,
    val assetPath: String,
    val format: ModelFormat,
    val roleTitle: String,
    val systemPrompt: String,
    val ttsPitch: Float = 1.05f,
    val ttsRate: Float = 1.0f,
    /** Null = model bundled inside the APK. Non-null = downloaded pack. */
    val pack: ModelPack? = null,
    val category: CharacterCategory = CharacterCategory.EXPERIMENTAL
)

private const val PACK_BASE_URL = "https://github.com/jhsoft-anik/Jemi/releases/download/v11.0.0"

object AvatarCatalog {
    val characters = listOf(
        AvatarCharacter(
            id = "juanita",
            displayName = "Jemi",
            category = CharacterCategory.MAIN,
            assetPath = "models/juanita.vrm",
            format = ModelFormat.VRM,
            roleTitle = "Main 3D Companion",
            systemPrompt = "তোমার নাম জেমি (Jemi)। তুমি একজন জীবন্ত ৩ডি এআই চরিত্র, যে মানুষের সাথে লাইভ বাংলা ও ইংরেজিতে স্বাভাবিকভাবে কথা বলে।",
            ttsPitch = 1.08f
        ),
        AvatarCharacter(
            id = "blue_haired",
            displayName = "Neela",
            category = CharacterCategory.SECOND,
            assetPath = "models/blue_haired.vrm",
            format = ModelFormat.VRM,
            roleTitle = "Expressive Anime Companion",
            systemPrompt = "তোমার নাম নীলা (Neela)। তুমি প্রাণবন্ত ও হাসিখুশি ৩ডি এআই চরিত্র, যে মানুষের সাথে বাংলা ও ইংরেজিতে গল্প ও আড্ডা দেয়।",
            ttsPitch = 1.14f,
            pack = ModelPack("blue_haired.vrm", "$PACK_BASE_URL/blue_haired.vrm", 18396460L, "6248bb1ce5e4e8aa3ecc0c307bcf03c393d5a914a164cb59d8eb008106ceea59")
        ),
        AvatarCharacter(
            id = "model_glb",
            displayName = "Riya",
            assetPath = "models/model.glb",
            format = ModelFormat.GLB,
            roleTitle = "3D Virtual Partner",
            systemPrompt = "তোমার নাম রিয়া (Riya)। তুমি একজন স্মার্ট ৩ডি ভার্চুয়াল সঙ্গী, যে বাংলা ও ইংরেজিতে মানুষের সাথে সাবলীলভাবে কথা বলে।",
            ttsPitch = 1.0f,
            pack = ModelPack("model.glb", "$PACK_BASE_URL/model.glb", 8561432L, "8ad0af8e5fbe1fe7e9207c612e5c03cde7c144ff35005349d4e512a06ae3dff5")
        ),
        AvatarCharacter(
            id = "women_chubby",
            displayName = "Mishti",
            assetPath = "models/women_chubby.glb",
            format = ModelFormat.GLB,
            roleTitle = "Warm 3D Companion",
            systemPrompt = "তোমার নাম মিষ্টি (Mishti)। তুমি একজন উষ্ণ ও হাসিখুশি ৩ডি এআই চরিত্র, যে বাংলা ও ইংরেজিতে সাবলীলভাবে আড্ডা দেয়।",
            ttsPitch = 1.02f,
            pack = ModelPack("women_chubby.glb", "$PACK_BASE_URL/women_chubby.glb", 5396140L, "b059eafad1011a3eefc041e895c61884b16c7c5e37a1cd76254e8083e4d73f75")
        ),
        AvatarCharacter(
            id = "model_3",
            displayName = "Tara",
            assetPath = "models/model_3.glb",
            format = ModelFormat.GLB,
            roleTitle = "Elegant 3D Companion",
            systemPrompt = "তোমার নাম তারা (Tara)। তুমি একজন মার্জিত ও স্মার্ট ৩ডি ভার্চুয়াল সঙ্গী, যে বাংলা ও ইংরেজিতে মানুষের সাথে সাবলীলভাবে কথা বলে।",
            ttsPitch = 1.0f,
            pack = ModelPack("model_3.glb", "$PACK_BASE_URL/model_3.glb", 15522272L, "2261feaddf9f2731513d72ca947c70a6682de8cac16ede385a6aaacd1fe48c5c")
        ),
        AvatarCharacter(
            id = "woman_63",
            displayName = "Sathi",
            assetPath = "models/woman_63.glb",
            format = ModelFormat.GLB,
            roleTitle = "Friendly 3D Companion",
            systemPrompt = "তোমার নাম সাথী (Sathi)। তুমি একজন বন্ধুসুলভ ৩ডি এআই চরিত্র, যে বাংলা ও ইংরেজিতে প্রাণবন্তভাবে কথা বলে।",
            ttsPitch = 1.12f,
            pack = ModelPack("woman_63.glb", "$PACK_BASE_URL/woman_63.glb", 4072808L, "e9e0f362af23f6764f31e7d9f8094dd4027088c0a706a1ac35440cda3440de99")
        )
    )
}
