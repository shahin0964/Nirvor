package com.nirvor.app.games.carrom

/**
 * Carrom Pool-style Arena progression: 15 arenas unlocked by player level,
 * scaling from free Dhaka Club (Lv 1) up to 5,00,000 coin Legends Prime (Lv 25).
 */
data class CarromArena(
    val id: String,
    val name: String,
    val emoji: String,
    val unlockLevel: Int,
    val entry: Int,
    val prize: Int,
    val colorA: Long,
    val colorB: Long,
)

object CarromArenas {
    val all: List<CarromArena> = listOf(
        CarromArena("dhaka", "ঢাকা ক্লাব", "🏙️", unlockLevel = 1, entry = 0, prize = 50, colorA = 0xFF16A34A, colorB = 0xFF15803D),
        CarromArena("coxs", "কক্সবাজার বিচ", "🌊", unlockLevel = 2, entry = 100, prize = 180, colorA = 0xFF0284C7, colorB = 0xFF0369A1),
        CarromArena("sylhet", "সিলেট লাউঞ্জ", "🍵", unlockLevel = 3, entry = 300, prize = 550, colorA = 0xFF0D9488, colorB = 0xFF0F766E),
        CarromArena("barishal", "বরিশাল রিভার", "⛵", unlockLevel = 4, entry = 700, prize = 1_300, colorA = 0xFF2563EB, colorB = 0xFF1D4ED8),
        CarromArena("sundarban", "সুন্দরবন এরিনা", "🌿", unlockLevel = 5, entry = 1_500, prize = 2_700, colorA = 0xFF059669, colorB = 0xFF047857),
        CarromArena("mahasthan", "মহাস্থানগড় হল", "🏛️", unlockLevel = 7, entry = 3_000, prize = 5_400, colorA = 0xFFD97706, colorB = 0xFFB45309),
        CarromArena("sonargaon", "সোনারগাঁও প্যালেস", "🏰", unlockLevel = 9, entry = 7_500, prize = 13_500, colorA = 0xFFEA580C, colorB = 0xFFC2410C),
        CarromArena("padma", "পদ্মা গ্র্যান্ড", "🌉", unlockLevel = 11, entry = 15_000, prize = 27_000, colorA = 0xFF4F46E5, colorB = 0xFF3730A3),
        CarromArena("bandarban", "বান্দরবান স্কাই", "🏔️", unlockLevel = 13, entry = 30_000, prize = 54_000, colorA = 0xFF0891B2, colorB = 0xFF0E7490),
        CarromArena("diamond", "রয়েল ডায়মন্ড", "💎", unlockLevel = 15, entry = 60_000, prize = 110_000, colorA = 0xFF7C3AED, colorB = 0xFF5B21B6),
        CarromArena("elite", "এলিট মাস্টার্স", "🔥", unlockLevel = 17, entry = 100_000, prize = 180_000, colorA = 0xFFDC2626, colorB = 0xFF991B1B),
        CarromArena("thunder", "থান্ডার সুপার", "⚡", unlockLevel = 19, entry = 150_000, prize = 270_000, colorA = 0xFF9333EA, colorB = 0xFF6B21A8),
        CarromArena("grand", "গ্র্যান্ড চ্যাম্পিয়ন্স", "👑", unlockLevel = 21, entry = 250_000, prize = 450_000, colorA = 0xFFCA8A04, colorB = 0xFF854D0E),
        CarromArena("empire", "গোল্ডেন এম্পায়ার", "🏆", unlockLevel = 23, entry = 350_000, prize = 630_000, colorA = 0xFFBE185D, colorB = 0xFF831843),
        CarromArena("legends", "লেজেন্ডস প্রাইম", "🌟", unlockLevel = 25, entry = 500_000, prize = 900_000, colorA = 0xFF1E293B, colorB = 0xFF0F172A),
    )
}
