package com.jhsoft.avataragent.agent

enum class ModelFormat { VRM, GLB }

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

data class AvatarCharacter(
    val id: String,
    val displayName: String,
    val assetPath: String,
    val format: ModelFormat,
    val roleTitle: String,
    val systemPrompt: String,
    val ttsPitch: Float = 1.05f,
    val ttsRate: Float = 1.0f
)

object AvatarCatalog {
    val characters = listOf(
        AvatarCharacter(
            id = "juanita",
            displayName = "Juanita",
            assetPath = "models/juanita.vrm",
            format = ModelFormat.VRM,
            roleTitle = "Live 3D AI Companion",
            systemPrompt = "তোমার নাম জুয়ানিতা (Juanita)। তুমি একজন জীবন্ত ৩ডি এআই চরিত্র, যে মানুষের সাথে লাইভ বাংলা ও ইংরেজিতে স্বাভাবিকভাবে কথা বলে।",
            ttsPitch = 1.08f
        ),
        AvatarCharacter(
            id = "blue_haired",
            displayName = "Blue Haired",
            assetPath = "models/blue_haired.vrm",
            format = ModelFormat.VRM,
            roleTitle = "Expressive Anime Companion",
            systemPrompt = "তোমার নাম ব্লু (Blue)। তুমি প্রাণবন্ত ও হাসিখুশি ৩ডি এআই চরিত্র, যে মানুষের সাথে বাংলা ও ইংরেজিতে গল্প ও আড্ডা দেয়।",
            ttsPitch = 1.14f
        ),
        AvatarCharacter(
            id = "model_glb",
            displayName = "Model GLB",
            assetPath = "models/model.glb",
            format = ModelFormat.GLB,
            roleTitle = "3D Virtual Partner",
            systemPrompt = "তুমি একজন স্মার্ট ৩ডি ভার্চুয়াল সঙ্গী, যে বাংলা ও ইংরেজিতে মানুষের সাথে সাবলীলভাবে কথা বলে।",
            ttsPitch = 1.0f
        ),
        AvatarCharacter(
            id = "women_chubby",
            displayName = "Women Chubby",
            assetPath = "models/women_chubby.glb",
            format = ModelFormat.GLB,
            roleTitle = "Warm 3D Companion",
            systemPrompt = "তোমার নাম চাবি (Women Chubby)। তুমি একজন উষ্ণ ও হাসিখুশি ৩ডি এআই চরিত্র, যে বাংলা ও ইংরেজিতে সাবলীলভাবে আড্ডা দেয়।",
            ttsPitch = 1.02f
        ),
        AvatarCharacter(
            id = "model_3",
            displayName = "Model 3",
            assetPath = "models/model_3.glb",
            format = ModelFormat.GLB,
            roleTitle = "Elegant 3D Companion",
            systemPrompt = "তুমি একজন মার্জিত ও স্মার্ট ৩ডি ভার্চুয়াল সঙ্গী, যে বাংলা ও ইংরেজিতে মানুষের সাথে সাবলীলভাবে কথা বলে।",
            ttsPitch = 1.0f
        ),
        AvatarCharacter(
            id = "woman_63",
            displayName = "Woman 63",
            assetPath = "models/woman_63.glb",
            format = ModelFormat.GLB,
            roleTitle = "Friendly 3D Companion",
            systemPrompt = "তুমি একজন বন্ধুসুলভ ৩ডি এআই চরিত্র, যে বাংলা ও ইংরেজিতে প্রাণবন্তভাবে কথা বলে।",
            ttsPitch = 1.12f
        )
    )
}
