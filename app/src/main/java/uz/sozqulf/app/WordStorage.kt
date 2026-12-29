package uz.sozqulf.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate

data class WordItem(
    val word: String,
    val translation: String,
    var wrongCount: Int = 0,
    var correctCount: Int = 0
)

data class DailyStats(
    val date: String,
    val correctCount: Int,
    val wrongCount: Int,
    val uniqueCorrectCount: Int
) {
    val accuracyPercent: Int
        get() {
            val total = correctCount + wrongCount
            return if (total == 0) 0 else (correctCount * 100) / total
        }
}

class WordStorage(context: Context) {

    companion object {
        const val DIR_FOREIGN_TO_NATIVE = 0
        const val DIR_NATIVE_TO_FOREIGN = 1
        const val DIR_MIXED = 2
    }

    private val prefs = context.getSharedPreferences("sozqulf_prefs", Context.MODE_PRIVATE)

    var appLanguage: String
        get() = prefs.getString("app_language", AppStrings.LANG_UZ) ?: AppStrings.LANG_UZ
        set(value) = prefs.edit().putString("app_language", value).apply()

    var dailyLimit: Int
        get() = prefs.getInt("daily_limit", 50).coerceAtLeast(1)
        set(value) = prefs.edit().putInt("daily_limit", value.coerceAtLeast(1)).apply()

    var wordsPerUnlock: Int
        get() = prefs.getInt("words_per_unlock", 5).coerceIn(1, 20)
        set(value) = prefs.edit().putInt("words_per_unlock", value.coerceIn(1, 20)).apply()

    var batchOffset: Int
        get() = prefs.getInt("batch_offset", 0).coerceAtLeast(0)
        set(value) = prefs.edit().putInt("batch_offset", value.coerceAtLeast(0)).apply()

    var isLockEnabled: Boolean
        get() = prefs.getBoolean("is_lock_enabled", false)
        set(value) = prefs.edit().putBoolean("is_lock_enabled", value).apply()

    // 0: Boshqa til -> Ona tili | 1: Ona tili -> Boshqa til | 2: Aralash
    var quizDirection: Int
        get() {
            if (prefs.contains("quiz_direction")) {
                return prefs.getInt("quiz_direction", DIR_FOREIGN_TO_NATIVE).coerceIn(0, 2)
            }
            return if (prefs.getBoolean("reverse_mode", false)) DIR_NATIVE_TO_FOREIGN else DIR_FOREIGN_TO_NATIVE
        }
        set(value) = prefs.edit().putInt("quiz_direction", value.coerceIn(0, 2)).apply()

    // Telefon ishlayotganda faol taymer (0 = o'chiq, 1..60 daqiqa)
    var activeTimerMinutes: Int
        get() = prefs.getInt("active_timer_minutes", 0).coerceIn(0, 60)
        set(value) = prefs.edit().putInt("active_timer_minutes", value.coerceIn(0, 60)).apply()

    // TTS sozlamalari
    var ttsLanguage: String
        get() = prefs.getString("tts_language", "en-US") ?: "en-US"
        set(value) = prefs.edit().putString("tts_language", value).apply()

    var autoSpeak: Boolean
        get() = prefs.getBoolean("auto_speak", false)
        set(value) = prefs.edit().putBoolean("auto_speak", value).apply()

    // Shoshilinch zamok kunlik limiti (0..50)
    var emergencyDailyLimit: Int
        get() = prefs.getInt("emergency_daily_limit", 5).coerceIn(0, 50)
        set(value) = prefs.edit().putInt("emergency_daily_limit", value.coerceIn(0, 50)).apply()

    // "Eslolmadim" funksiyasi kunlik limiti (5..60)
    var hintDailyLimit: Int
        get() = prefs.getInt("hint_daily_limit", 15).coerceIn(5, 60)
        set(value) = prefs.edit().putInt("hint_daily_limit", value.coerceIn(5, 60)).apply()

    private fun todayKey(): String = LocalDate.now().toString()

    // --- Ilovaga kirish paroli (SHA-256) ---

    fun hasAppPassword(): Boolean {
        return !prefs.getString("app_pass_hash", "").isNullOrEmpty()
    }

    fun setAppPassword(rawPassword: String) {
        prefs.edit().putString("app_pass_hash", sha256(rawPassword)).apply()
    }

    fun clearAppPassword() {
        prefs.edit().remove("app_pass_hash").apply()
    }

    fun verifyAppPassword(rawPassword: String): Boolean {
        val saved = prefs.getString("app_pass_hash", "") ?: ""
        if (saved.isEmpty()) return true
        return saved == sha256(rawPassword)
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    // --- "Eslolmadim" kunlik limiti ---

    fun getHintsUsedToday(): Int {
        val savedDate = prefs.getString("hint_used_date", "") ?: ""
        return if (savedDate == todayKey()) {
            prefs.getInt("hint_used_count", 0).coerceAtLeast(0)
        } else {
            0
        }
    }

    fun getHintsRemaining(): Int {
        return (hintDailyLimit - getHintsUsedToday()).coerceAtLeast(0)
    }

    fun consumeHint(): Boolean {
        val used = getHintsUsedToday()
        if (used >= hintDailyLimit) return false
        prefs.edit()
            .putString("hint_used_date", todayKey())
            .putInt("hint_used_count", used + 1)
            .apply()
        return true
    }

    // --- Shoshilinch zamok kunlik limiti ---

    fun getEmergencyUsedToday(): Int {
        val savedDate = prefs.getString("emergency_used_date", "") ?: ""
        return if (savedDate == todayKey()) {
            prefs.getInt("emergency_used_count", 0).coerceAtLeast(0)
        } else {
            0
        }
    }

    fun getEmergencyRemaining(): Int {
        return (emergencyDailyLimit - getEmergencyUsedToday()).coerceAtLeast(0)
    }

    fun consumeEmergencyUnlock(): Boolean {
        val used = getEmergencyUsedToday()
        if (used >= emergencyDailyLimit) return false
        prefs.edit()
            .putString("emergency_used_date", todayKey())
            .putInt("emergency_used_count", used + 1)
            .apply()
        return true
    }

    // --- Kunlik statistika va Streak ---

    fun getCurrentStreak(): Int {
        val lastStr = prefs.getString("streak_last_date", "") ?: ""
        if (lastStr.isEmpty()) return 0
        val today = LocalDate.now()
        return if (lastStr == today.toString() || lastStr == today.minusDays(1).toString()) {
            prefs.getInt("streak_current", 0).coerceAtLeast(0)
        } else {
            0
        }
    }

    fun getBestStreak(): Int {
        return prefs.getInt("streak_best", 0).coerceAtLeast(getCurrentStreak())
    }

    fun isStreakActiveToday(): Boolean {
        return prefs.getString("streak_last_date", "") == todayKey()
    }

    fun getTodayStats(): DailyStats {
        val todayStr = todayKey()
        val savedDate = prefs.getString("stats_date", "") ?: ""
        if (savedDate != todayStr) {
            return DailyStats(todayStr, 0, 0, 0)
        }
        val correct = prefs.getInt("today_correct", 0).coerceAtLeast(0)
        val wrong = prefs.getInt("today_wrong", 0).coerceAtLeast(0)
        val uniqueCount = readUniqueSet().size
        return DailyStats(todayStr, correct, wrong, uniqueCount)
    }

    fun getLast7DaysStats(): List<DailyStats> {
        val today = LocalDate.now()
        val history = readHistoryJson()
        val todayStats = getTodayStats()
        val result = mutableListOf<DailyStats>()

        for (i in 6 downTo 0) {
            val dateStr = today.minusDays(i.toLong()).toString()
            if (dateStr == todayStats.date) {
                result.add(todayStats)
            } else {
                val obj = history.optJSONObject(dateStr)
                if (obj != null) {
                    result.add(
                        DailyStats(
                            date = dateStr,
                            correctCount = obj.optInt("c", 0),
                            wrongCount = obj.optInt("w", 0),
                            uniqueCorrectCount = obj.optInt("u", 0)
                        )
                    )
                } else {
                    result.add(DailyStats(dateStr, 0, 0, 0))
                }
            }
        }
        return result
    }

    fun getMasteredCount(): Int {
        return getAllWords().count { it.correctCount >= 3 && it.correctCount > it.wrongCount }
    }

    private fun ensureTodayStatsLoaded(todayStr: String) {
        val savedDate = prefs.getString("stats_date", "") ?: ""
        if (savedDate != todayStr) {
            prefs.edit()
                .putString("stats_date", todayStr)
                .putInt("today_correct", 0)
                .putInt("today_wrong", 0)
                .putString("today_unique_json", "[]")
                .apply()
        }
    }

    private fun updateStreakOnCorrectAnswer(today: LocalDate) {
        val todayStr = today.toString()
        val lastStr = prefs.getString("streak_last_date", "") ?: ""
        if (lastStr == todayStr) {
            val current = prefs.getInt("streak_current", 0).coerceAtLeast(1)
            val best = prefs.getInt("streak_best", 0).coerceAtLeast(current)
            prefs.edit()
                .putInt("streak_current", current)
                .putInt("streak_best", best)
                .apply()
            return
        }

        val yesterdayStr = today.minusDays(1).toString()
        val prevCurrent = prefs.getInt("streak_current", 0).coerceAtLeast(0)
        val newCurrent = if (lastStr == yesterdayStr) prevCurrent + 1 else 1
        val newBest = maxOf(prefs.getInt("streak_best", 0), newCurrent)

        prefs.edit()
            .putString("streak_last_date", todayStr)
            .putInt("streak_current", newCurrent)
            .putInt("streak_best", newBest)
            .apply()
    }

    private fun readUniqueSet(): MutableSet<String> {
        val raw = prefs.getString("today_unique_json", "[]") ?: "[]"
        val set = mutableSetOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val value = arr.optString(i, "")
                if (value.isNotEmpty()) set.add(value)
            }
        } catch (_: Exception) {
        }
        return set
    }

    private fun readHistoryJson(): JSONObject {
        val raw = prefs.getString("stats_history_json", "{}") ?: "{}"
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private fun saveDailyHistory(today: LocalDate, correct: Int, wrong: Int, uniqueCount: Int) {
        val history = readHistoryJson()
        val entry = JSONObject().apply {
            put("c", correct)
            put("w", wrong)
            put("u", uniqueCount)
        }
        history.put(today.toString(), entry)

        val cutoff = today.minusDays(30)
        val keysToRemove = mutableListOf<String>()
        val iter = history.keys()
        while (iter.hasNext()) {
            val key = iter.next()
            try {
                if (LocalDate.parse(key).isBefore(cutoff)) {
                    keysToRemove.add(key)
                }
            } catch (_: Exception) {
                keysToRemove.add(key)
            }
        }
        keysToRemove.forEach { history.remove(it) }

        prefs.edit().putString("stats_history_json", history.toString()).apply()
    }

    // --- So'zlar bazasi ---

    fun getAllWords(): MutableList<WordItem> {
        val raw = prefs.getString("words_json", "[]") ?: "[]"
        val list = mutableListOf<WordItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    WordItem(
                        word = obj.getString("w"),
                        translation = obj.getString("t"),
                        wrongCount = obj.optInt("wc", 0),
                        correctCount = obj.optInt("cc", 0)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveAllWords(words: List<WordItem>) {
        val arr = JSONArray()
        for (item in words) {
            val obj = JSONObject()
            obj.put("w", item.word)
            obj.put("t", item.translation)
            obj.put("wc", item.wrongCount)
            obj.put("cc", item.correctCount)
            arr.put(obj)
        }
        prefs.edit().putString("words_json", arr.toString()).apply()
    }

    fun addWords(newWords: List<WordItem>): Int {
        val existing = getAllWords()
        val existingKeys = existing.map { normalize(it.word) }.toMutableSet()
        var added = 0
        for (item in newWords) {
            val key = normalize(item.word)
            if (key.isNotEmpty() && item.translation.isNotBlank() && !existingKeys.contains(key)) {
                existing.add(item)
                existingKeys.add(key)
                added++
            }
        }
        saveAllWords(existing)
        return added
    }

    fun deleteWord(target: WordItem) {
        val existing = getAllWords()
        existing.removeAll { it.word == target.word && it.translation == target.translation }
        saveAllWords(existing)
        if (batchOffset >= existing.size) batchOffset = 0
    }

    fun clearAllWords() {
        saveAllWords(emptyList())
        batchOffset = 0
    }

    fun getDailyPool(): List<WordItem> {
        val all = getAllWords()
        if (all.isEmpty()) return emptyList()
        val start = if (batchOffset >= all.size) 0 else batchOffset
        val end = minOf(start + dailyLimit, all.size)
        return all.subList(start, end)
    }

    fun nextBatch(): Boolean {
        val all = getAllWords()
        if (all.isEmpty()) return false
        val next = batchOffset + dailyLimit
        batchOffset = if (next >= all.size) 0 else next
        return true
    }

    fun pickQuizWords(): List<WordItem> {
        val pool = getDailyPool()
        if (pool.isEmpty()) return emptyList()
        val count = minOf(wordsPerUnlock, pool.size)
        val prioritized = pool.shuffled().sortedByDescending { it.wrongCount - it.correctCount }
        val candidates = prioritized.take(minOf(pool.size, count * 2)).shuffled()
        return candidates.take(count)
    }

    fun recordResult(target: WordItem, isCorrect: Boolean) {
        val all = getAllWords()
        val found = all.find { it.word == target.word && it.translation == target.translation }
        if (found != null) {
            if (isCorrect) found.correctCount++ else found.wrongCount++
            saveAllWords(all)
        }

        val today = LocalDate.now()
        val todayStr = today.toString()
        ensureTodayStatsLoaded(todayStr)

        var correct = prefs.getInt("today_correct", 0).coerceAtLeast(0)
        var wrong = prefs.getInt("today_wrong", 0).coerceAtLeast(0)
        val uniqueSet = readUniqueSet()

        if (isCorrect) {
            correct++
            val key = normalize(target.word)
            if (key.isNotEmpty()) uniqueSet.add(key)
            updateStreakOnCorrectAnswer(today)
        } else {
            wrong++
        }

        val uniqueArr = JSONArray()
        uniqueSet.forEach { uniqueArr.put(it) }

        prefs.edit()
            .putInt("today_correct", correct)
            .putInt("today_wrong", wrong)
            .putString("today_unique_json", uniqueArr.toString())
            .apply()

        saveDailyHistory(today, correct, wrong, uniqueSet.size)
    }

    fun parseTextToWords(rawText: String): List<WordItem> {
        val result = mutableListOf<WordItem>()
        val separators = listOf("\t", " - ", " — ", " – ", " = ", " : ", ";", ",", "-")
        rawText.lines().forEach { rawLine ->
            var line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            // Boshidagi tartib raqamlarini tozalash (masalan: "1. apple - olma" -> "apple - olma")
            line = line.replace(Regex("^\\d+[.)]\\s+"), "")
            for (sep in separators) {
                val idx = line.indexOf(sep)
                if (idx > 0) {
                    val left = line.substring(0, idx).trim().trim('"')
                    val right = line.substring(idx + sep.length).trim().trim('"')
                    if (left.isNotEmpty() && right.isNotEmpty()) {
                        // Sarlavha qatorlarini tashlab ketish (Word / Translation)
                        val lLow = left.lowercase()
                        val rLow = right.lowercase()
                        if ((lLow == "word" || lLow == "so'z" || lLow == "слово") &&
                            (rLow == "translation" || rLow == "tarjima" || rLow == "перевод")
                        ) {
                            break
                        }
                        result.add(WordItem(left, right))
                        break
                    }
                }
            }
        }
        return result
    }

    fun checkAnswer(expected: String, userInput: String): Boolean {
        val cleanInput = normalize(userInput)
        if (cleanInput.isEmpty()) return false
        if (cleanInput == normalize(expected)) return true
        val variants = expected.split("/", ",", ";").map { normalize(it) }
        return variants.any { it.isNotEmpty() && it == cleanInput }
    }

    private fun normalize(text: String): String {
        return text.trim()
            .lowercase()
            .replace("ʻ", "'")
            .replace("’", "'")
            .replace("‘", "'")
            .replace("`", "'")
            .replace(Regex("\\s+"), " ")
    }
}
