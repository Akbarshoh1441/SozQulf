package uz.sozqulf.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var storage: WordStorage
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private var currentTab = 0 // 0: Home, 1: Words, 2: Settings
    private var isUnlockedThisSession = false
    private var skipNextRelock = false
    private var backgroundedAt = 0L
    private var searchQuery = ""

    private lateinit var rootFrame: FrameLayout
    private lateinit var contentContainer: LinearLayout
    private lateinit var statusPill: TextView
    private lateinit var tabButtons: List<Button>

    private val ttsLanguages = listOf(
        "en-US" to "English (US)",
        "en-GB" to "English (UK)",
        "tr-TR" to "Türkçe",
        "ru-RU" to "Русский",
        "de-DE" to "Deutsch",
        "fr-FR" to "Français",
        "ar-SA" to "العربية",
        "ko-KR" to "한국어",
        "es-ES" to "Español"
    )

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            importDocumentAsync(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storage = WordStorage(this)
        rootFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#090D16"))
        }
        setContentView(rootFrame)

        if (!storage.hasAppPassword()) {
            isUnlockedThisSession = true
        }
        renderRoot()
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = System.currentTimeMillis()
    }

    override fun onResume() {
        super.onResume()
        if (storage.hasAppPassword() && isUnlockedThisSession && !skipNextRelock) {
            if (backgroundedAt > 0L && (System.currentTimeMillis() - backgroundedAt) > 3_000L) {
                isUnlockedThisSession = false
            }
        }
        skipNextRelock = false
        renderRoot()
    }

    private fun tr(key: String, vararg args: Any): String {
        return AppStrings.t(storage.appLanguage, key, *args)
    }

    private fun renderRoot() {
        rootFrame.removeAllViews()
        if (storage.hasAppPassword() && !isUnlockedThisSession) {
            rootFrame.addView(buildPasswordGate())
        } else {
            rootFrame.addView(buildMainShell())
            renderCurrentTab()
        }
    }

    // =========================================================================
    // Password Gate Screen
    // =========================================================================

    private fun buildPasswordGate(): View {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#090D16"))
            setPadding(dp(28), dp(40), dp(28), dp(40))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_sozqulf_logo)
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72)).apply {
                bottomMargin = dp(16)
            }
        }

        val brand = TextView(this).apply {
            text = "Söz-QULF"
            textSize = 26f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.05f
        }

        val subtitle = TextView(this).apply {
            text = tr("gate_subtitle")
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(26))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#111827", 20f, "#283548")
            setPadding(dp(20), dp(22), dp(20), dp(20))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val passInput = EditText(this).apply {
            hint = tr("gate_hint")
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 17f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            background = roundedBg("#090D16", 12f, "#334155")
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }

        val errText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#FCA5A5"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(10))
        }

        val unlockBtn = makeButton(tr("gate_unlock_btn"), "#4F46E5", null) {
            val entered = passInput.text.toString()
            if (storage.verifyAppPassword(entered)) {
                isUnlockedThisSession = true
                renderRoot()
            } else {
                errText.text = tr("gate_wrong")
                passInput.setText("")
            }
        }

        card.addView(passInput)
        card.addView(errText)
        card.addView(unlockBtn)

        wrapper.addView(logo)
        wrapper.addView(brand)
        wrapper.addView(subtitle)
        wrapper.addView(card)
        return wrapper
    }

    // =========================================================================
    // Main App Shell (Top Brand Bar + Scrollable Body + Bottom 3-Tab Bar)
    // =========================================================================

    private fun buildMainShell(): View {
        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#090D16"))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#0D1322"))
            setPadding(dp(18), dp(14), dp(18), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val logoImg = ImageView(this).apply {
            setImageResource(R.drawable.ic_sozqulf_logo)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                marginEnd = dp(12)
            }
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleText = TextView(this).apply {
            text = "Söz-QULF"
            textSize = 20f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        val tagText = TextView(this).apply {
            text = tr("app_tagline")
            textSize = 11.5f
            setTextColor(Color.parseColor("#94A3B8"))
        }
        titleCol.addView(titleText)
        titleCol.addView(tagText)

        statusPill = TextView(this).apply {
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }

        topBar.addView(logoImg)
        topBar.addView(titleCol)
        topBar.addView(statusPill)

        val topDivider = View(this).apply {
            setBackgroundColor(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        }

        // Scrollable Tab Content
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        scroll.addView(contentContainer)

        val bottomDivider = View(this).apply {
            setBackgroundColor(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        }

        // Bottom Navigation Bar
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#0D1322"))
            setPadding(dp(10), dp(8), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val tabSpecs = listOf(
            0 to tr("tab_home"),
            1 to tr("tab_words"),
            2 to tr("tab_settings")
        )
        tabButtons = tabSpecs.map { (idx, label) ->
            Button(this).apply {
                text = label
                textSize = 13f
                isAllCaps = false
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(6), dp(10), dp(6), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                }
                setOnClickListener {
                    if (currentTab != idx) {
                        currentTab = idx
                        renderCurrentTab()
                    }
                }
            }
        }
        tabButtons.forEach { bottomBar.addView(it) }

        shell.addView(topBar)
        shell.addView(topDivider)
        shell.addView(scroll)
        shell.addView(bottomDivider)
        shell.addView(bottomBar)
        return shell
    }

    private fun updateTopAndBottomBars() {
        if (storage.isLockEnabled) {
            statusPill.text = "● ${tr("status_active")}"
            statusPill.setTextColor(Color.parseColor("#6EE7B7"))
            statusPill.background = roundedBg("#064E3B", 14f, "#10B981")
        } else {
            statusPill.text = "○ ${tr("status_inactive")}"
            statusPill.setTextColor(Color.parseColor("#94A3B8"))
            statusPill.background = roundedBg("#1E293B", 14f, "#334155")
        }

        tabButtons.forEachIndexed { idx, btn ->
            val selected = idx == currentTab
            btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#94A3B8"))
            btn.background = if (selected) {
                roundedBg("#4F46E5", 12f, "#818CF8")
            } else {
                roundedBg("#0D1322", 12f, null)
            }
        }
    }

    private fun renderCurrentTab() {
        updateTopAndBottomBars()
        contentContainer.removeAllViews()
        when (currentTab) {
            0 -> renderHomeTab()
            1 -> renderWordsTab()
            2 -> renderSettingsTab()
        }
    }

    // =========================================================================
    // TAB 0: HOME (Hero Control, Permissions, Stats & 7-Day Chart)
    // =========================================================================

    private fun renderHomeTab() {
        // 1. Hero Lock Card
        val heroCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(
                if (storage.isLockEnabled) "#13213C" else "#111827",
                20f,
                if (storage.isLockEnabled) "#6366F1" else "#283548"
            )
            setPadding(dp(18), dp(18), dp(18), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }

        val timerShort = if (storage.activeTimerMinutes > 0) {
            tr("timer_min_short", storage.activeTimerMinutes)
        } else {
            tr("timer_off_short")
        }

        val heroTitle = TextView(this).apply {
            text = if (storage.isLockEnabled) tr("status_active") else tr("status_inactive")
            textSize = 18f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        }
        val heroSub = TextView(this).apply {
            text = if (storage.isLockEnabled) {
                tr("hero_sub_active", storage.wordsPerUnlock, timerShort)
            } else {
                tr("hero_sub_inactive")
            }
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, dp(4), 0, dp(14))
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }

        val toggleBtn = Button(this).apply {
            text = if (storage.isLockEnabled) tr("lock_turn_off") else tr("lock_turn_on")
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = roundedBg(if (storage.isLockEnabled) "#DC2626" else "#10B981", 12f, null)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { toggleLockService() }
        }

        val testBtn = Button(this).apply {
            text = tr("test_now")
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = roundedBg("#4F46E5", 12f, null)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { testLockNow() }
        }
        btnRow.addView(toggleBtn)
        btnRow.addView(testBtn)

        val bootInfo = TextView(this).apply {
            text = "✓ ${tr("boot_hint")}"
            textSize = 11.5f
            setTextColor(Color.parseColor("#64748B"))
        }

        heroCard.addView(heroTitle)
        heroCard.addView(heroSub)
        heroCard.addView(btnRow)
        heroCard.addView(bootInfo)
        contentContainer.addView(heroCard)

        // 2. Permissions Card
        val hasOverlay = Settings.canDrawOverlays(this)
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val ignoringBattery = pm.isIgnoringBatteryOptimizations(packageName)

        if (hasOverlay && ignoringBattery) {
            val okBanner = TextView(this).apply {
                text = "✓  ${tr("perm_all_ok")}"
                textSize = 13f
                setTextColor(Color.parseColor("#6EE7B7"))
                setTypeface(null, Typeface.BOLD)
                background = roundedBg("#09221B", 14f, "#065F46")
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(14)
                }
            }
            contentContainer.addView(okBanner)
        } else {
            val permCard = makeCard(tr("perm_title"))
            permCard.addView(
                makeButton(
                    if (hasOverlay) "✓ ${tr("perm_overlay_ok")}" else "✕ ${tr("perm_overlay_no")}",
                    if (hasOverlay) "#065F46" else "#B45309",
                    null
                ) {
                    skipNextRelock = true
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    )
                }
            )
            permCard.addView(
                makeButton(
                    if (ignoringBattery) "✓ ${tr("perm_battery_ok")}" else "✕ ${tr("perm_battery_no")}",
                    if (ignoringBattery) "#065F46" else "#334155",
                    null
                ) {
                    skipNextRelock = true
                    try {
                        startActivity(
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
                        )
                    } catch (_: Exception) {
                        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                }
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permCard.addView(
                    makeButton(tr("perm_notif"), "#1E293B", "#334155") {
                        skipNextRelock = true
                        ActivityCompat.requestPermissions(
                            this,
                            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                            100
                        )
                    }
                )
            }
            contentContainer.addView(permCard)
        }

        // 3. Statistics & Streak Card
        val allCount = storage.getAllWords().size
        val poolSize = storage.getDailyPool().size
        val currentStreak = storage.getCurrentStreak()
        val bestStreak = storage.getBestStreak()
        val activeToday = storage.isStreakActiveToday()
        val todayStats = storage.getTodayStats()
        val mastered = storage.getMasteredCount()

        val dashCard = makeCard(tr("stats_title"))

        val metricRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }

        val streakBox = makeMetricBox(8)
        streakBox.addView(makeSmallLabel(tr("streak_label"), "#FBBF24", true))
        streakBox.addView(makeBigValue(tr("streak_days", currentStreak)))
        streakBox.addView(
            makeSmallLabel(
                if (activeToday) tr("streak_done", bestStreak) else tr("streak_wait", bestStreak),
                "#94A3B8",
                false
            )
        )

        val todayBox = makeMetricBox(0)
        todayBox.addView(makeSmallLabel(tr("today_label"), "#34D399", true))
        todayBox.addView(makeBigValue(tr("today_words", todayStats.uniqueCorrectCount, poolSize)))
        todayBox.addView(
            makeSmallLabel(
                tr("today_accuracy", todayStats.correctCount, todayStats.accuracyPercent),
                "#94A3B8",
                false
            )
        )

        metricRow.addView(streakBox)
        metricRow.addView(todayBox)
        dashCard.addView(metricRow)

        val coverage = if (poolSize == 0) 0 else ((todayStats.uniqueCorrectCount * 100) / poolSize).coerceIn(0, 100)
        dashCard.addView(makeSmallLabel(tr("today_coverage", coverage, todayStats.uniqueCorrectCount, poolSize), "#CBD5E1", false).apply {
            setPadding(0, 0, 0, dp(6))
        })

        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = coverage
            progressTintList = ColorStateList.valueOf(Color.parseColor("#10B981"))
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#1F2937"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8)).apply {
                bottomMargin = dp(10)
            }
        }
        dashCard.addView(progressBar)

        dashCard.addView(
            makeSmallLabel(tr("mastered_info", mastered, allCount, todayStats.wrongCount), "#94A3B8", false).apply {
                setPadding(0, 0, 0, dp(14))
            }
        )

        dashCard.addView(makeSmallLabel(tr("week_chart_title"), "#E2E8F0", true).apply {
            setPadding(0, 0, 0, dp(8))
        })
        dashCard.addView(buildWeekChart())
        contentContainer.addView(dashCard)
    }

    private fun buildWeekChart(): View {
        val chart = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            background = roundedBg("#090D16", 14f, "#1E293B")
            setPadding(dp(8), dp(12), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val weekStats = storage.getLast7DaysStats()
        val maxCorrect = (weekStats.maxOfOrNull { it.correctCount } ?: 0).coerceAtLeast(1)
        val todayStr = LocalDate.now().toString()

        weekStats.forEach { dayStat ->
            val isToday = dayStat.date == todayStr
            val dayLabel = try {
                AppStrings.dayShort(storage.appLanguage, LocalDate.parse(dayStat.date).dayOfWeek)
            } catch (_: Exception) {
                ""
            }

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val countTv = TextView(this).apply {
                text = dayStat.correctCount.toString()
                textSize = 11f
                setTextColor(if (isToday) Color.parseColor("#34D399") else Color.parseColor("#94A3B8"))
                setPadding(0, 0, 0, dp(4))
            }

            val barHeight = if (dayStat.correctCount == 0) {
                dp(4)
            } else {
                dp(10) + ((dayStat.correctCount.toFloat() / maxCorrect) * dp(54)).toInt()
            }
            val barColor = when {
                isToday && dayStat.correctCount > 0 -> "#10B981"
                dayStat.correctCount > 0 -> "#6366F1"
                else -> "#1F2937"
            }

            val barView = View(this).apply {
                background = roundedBg(barColor, 5f, null)
                layoutParams = LinearLayout.LayoutParams(dp(18), barHeight)
            }

            val dayTv = TextView(this).apply {
                text = dayLabel
                textSize = 11f
                setTextColor(if (isToday) Color.WHITE else Color.parseColor("#64748B"))
                if (isToday) setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(5), 0, 0)
            }

            col.addView(countTv)
            col.addView(barView)
            col.addView(dayTv)
            chart.addView(col)
        }
        return chart
    }

    // =========================================================================
    // TAB 1: WORDS (Multi-format Import, Manual Add, Searchable List)
    // =========================================================================

    private fun renderWordsTab() {
        val allWords = storage.getAllWords()
        val pool = storage.getDailyPool()
        val startNum = if (allWords.isEmpty()) 0 else storage.batchOffset + 1
        val endNum = if (allWords.isEmpty()) 0 else minOf(storage.batchOffset + pool.size, allWords.size)

        // Summary & Batch Switcher
        val batchCard = makeCard(tr("words_summary", allWords.size, startNum, endNum, pool.size))
        batchCard.addView(
            makeButton(tr("next_batch"), "#1E293B", "#334155") {
                if (storage.nextBatch()) {
                    renderCurrentTab()
                    toast(tr("toast_batch_next"))
                } else {
                    toast(tr("toast_need_words"))
                }
            }
        )
        contentContainer.addView(batchCard)

        // Multi-Format File Import Card
        val importCard = makeCard(tr("import_title"))
        val badgeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }
        listOf("TXT", "CSV", "PDF", "DOC/DOCX", "XLS/XLSX").forEachIndexed { i, ext ->
            val pill = TextView(this).apply {
                text = ext
                textSize = 10.5f
                setTextColor(Color.parseColor("#C7D2FE"))
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = roundedBg("#1E1B4B", 8f, "#4338CA")
                setPadding(dp(6), dp(4), dp(6), dp(4))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (i < 4) marginEnd = dp(6)
                }
            }
            badgeRow.addView(pill)
        }
        importCard.addView(badgeRow)
        importCard.addView(
            makeSmallLabel(tr("import_hint"), "#94A3B8", false).apply {
                setPadding(0, 0, 0, dp(12))
            }
        )
        importCard.addView(
            makeButton(tr("import_btn"), "#6366F1", null) {
                skipNextRelock = true
                filePickerLauncher.launch(arrayOf("*/*"))
            }
        )
        contentContainer.addView(importCard)

        // Manual Entry Card
        val manualCard = makeCard(tr("manual_title"))
        val wordInput = makeInput(tr("hint_word"), InputType.TYPE_CLASS_TEXT)
        val transInput = makeInput(tr("hint_trans"), InputType.TYPE_CLASS_TEXT)

        manualCard.addView(wordInput)
        manualCard.addView(transInput)
        manualCard.addView(
            makeButton(tr("add_word_btn"), "#0284C7", null) {
                val w = wordInput.text.toString().trim()
                val t = transInput.text.toString().trim()
                if (w.isEmpty() || t.isEmpty()) {
                    toast(tr("toast_fill_both"))
                } else {
                    val added = storage.addWords(listOf(WordItem(w, t)))
                    wordInput.setText("")
                    transInput.setText("")
                    renderCurrentTab()
                    toast(if (added > 0) tr("toast_word_added") else tr("toast_word_exists"))
                }
            }
        )

        val utilRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val sampleBtn = Button(this).apply {
            text = tr("add_samples_btn")
            textSize = 12.5f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = roundedBg("#1E293B", 10f, "#334155")
            setPadding(dp(8), dp(10), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener {
                val samples = listOf(
                    WordItem("apple", "olma"),
                    WordItem("book", "kitob"),
                    WordItem("water", "suv"),
                    WordItem("sun", "quyosh"),
                    WordItem("friend", "do'st"),
                    WordItem("knowledge", "bilim"),
                    WordItem("time", "vaqt"),
                    WordItem("house", "uy"),
                    WordItem("road", "yo'l"),
                    WordItem("success", "muvaffaqiyat")
                )
                val added = storage.addWords(samples)
                renderCurrentTab()
                toast(tr("toast_samples_added", added))
            }
        }
        val clearBtn = Button(this).apply {
            text = tr("clear_words_btn")
            textSize = 12.5f
            isAllCaps = false
            setTextColor(Color.parseColor("#FCA5A5"))
            background = roundedBg("#3B1219", 10f, "#7F1D1D")
            setPadding(dp(8), dp(10), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle(tr("dlg_confirm_title"))
                    .setMessage(tr("dlg_clear_msg"))
                    .setPositiveButton(tr("dlg_yes_delete")) { _, _ ->
                        storage.clearAllWords()
                        renderCurrentTab()
                        toast(tr("toast_cleared"))
                    }
                    .setNegativeButton(tr("dlg_cancel"), null)
                    .show()
            }
        }
        utilRow.addView(sampleBtn)
        utilRow.addView(clearBtn)
        manualCard.addView(utilRow)
        contentContainer.addView(manualCard)

        // Searchable Word List Card
        val listCard = makeCard(tr("words_list_title", allWords.size))
        val searchInput = makeInput(tr("search_hint"), InputType.TYPE_CLASS_TEXT).apply {
            setText(searchQuery)
        }
        val listHolder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun populateWordRows(filter: String) {
            listHolder.removeAllViews()
            val q = filter.trim().lowercase()
            val filtered = if (q.isEmpty()) {
                allWords
            } else {
                allWords.filter { it.word.lowercase().contains(q) || it.translation.lowercase().contains(q) }
            }

            if (filtered.isEmpty()) {
                listHolder.addView(makeSmallLabel(tr("words_empty"), "#94A3B8", false))
                return
            }

            filtered.take(60).forEachIndexed { idx, item ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundedBg("#090D16", 10f, "#1E293B")
                    setPadding(dp(12), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(6)
                    }
                }

                val textCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val mainLine = TextView(this).apply {
                    text = "${idx + 1}. ${item.word} — ${item.translation}"
                    textSize = 14f
                    setTextColor(Color.WHITE)
                    setTypeface(null, Typeface.BOLD)
                }
                val subLine = TextView(this).apply {
                    text = tr("word_stats_fmt", item.correctCount, item.wrongCount)
                    textSize = 11.5f
                    setTextColor(Color.parseColor("#64748B"))
                }
                textCol.addView(mainLine)
                textCol.addView(subLine)

                val delBtn = TextView(this).apply {
                    text = "✕"
                    textSize = 15f
                    setTextColor(Color.parseColor("#F87171"))
                    setPadding(dp(10), dp(4), dp(6), dp(4))
                    setOnClickListener {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle(tr("delete_word_title"))
                            .setMessage(tr("delete_word_msg", item.word))
                            .setPositiveButton(tr("dlg_yes_delete")) { _, _ ->
                                storage.deleteWord(item)
                                renderCurrentTab()
                            }
                            .setNegativeButton(tr("dlg_cancel"), null)
                            .show()
                    }
                }

                row.addView(textCol)
                row.addView(delBtn)
                listHolder.addView(row)
            }

            if (filtered.size > 60) {
                listHolder.addView(
                    makeSmallLabel("... +${filtered.size - 60}", "#64748B", false).apply {
                        gravity = Gravity.CENTER
                        setPadding(0, dp(4), 0, 0)
                    }
                )
            }
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString() ?: ""
                populateWordRows(searchQuery)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        populateWordRows(searchQuery)
        listCard.addView(searchInput)
        listCard.addView(listHolder)
        contentContainer.addView(listCard)
    }

    // =========================================================================
    // TAB 2: SETTINGS (Direction, Limits, Active Timer, Hint Limit, Zipper Limit, TTS, Password, Language)
    // =========================================================================

    private fun renderSettingsTab() {
        // 1. App Interface Language Card (UZ / RU / EN)
        val langCard = makeCard(tr("set_app_lang_title"))
        val langRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val appLangs = listOf(
            AppStrings.LANG_UZ to "O'zbekcha",
            AppStrings.LANG_RU to "Русский",
            AppStrings.LANG_EN to "English"
        )
        appLangs.forEachIndexed { idx, (code, label) ->
            val selected = storage.appLanguage == code
            val btn = Button(this).apply {
                text = label
                textSize = 13f
                isAllCaps = false
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#94A3B8"))
                background = roundedBg(
                    if (selected) "#4F46E5" else "#090D16",
                    10f,
                    if (selected) "#818CF8" else "#283548"
                )
                setPadding(dp(4), dp(10), dp(4), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < appLangs.lastIndex) marginEnd = dp(6)
                }
                setOnClickListener {
                    storage.appLanguage = code
                    notifyServiceReload()
                    renderRoot()
                }
            }
            langRow.addView(btn)
        }
        langCard.addView(langRow)
        contentContainer.addView(langCard)

        // 2. Quiz & Direction Card
        val quizCard = makeCard(tr("set_quiz_title"))
        quizCard.addView(makeSmallLabel(tr("set_direction_lbl"), "#CBD5E1", true).apply {
            setPadding(0, 0, 0, dp(8))
        })

        val dirOptions = listOf(
            WordStorage.DIR_FOREIGN_TO_NATIVE to tr("dir_foreign_native"),
            WordStorage.DIR_NATIVE_TO_FOREIGN to tr("dir_native_foreign"),
            WordStorage.DIR_MIXED to tr("dir_mixed")
        )
        dirOptions.forEach { (dirCode, label) ->
            val selected = storage.quizDirection == dirCode
            quizCard.addView(
                makeButton(
                    if (selected) "✓  $label" else label,
                    if (selected) "#4F46E5" else "#090D16",
                    if (selected) "#818CF8" else "#283548"
                ) {
                    storage.quizDirection = dirCode
                    renderCurrentTab()
                }
            )
        }

        quizCard.addView(makeSmallLabel(tr("set_daily_limit_lbl"), "#CBD5E1", true).apply {
            setPadding(0, dp(6), 0, dp(6))
        })
        val limitInput = makeInput(tr("set_daily_limit_lbl"), InputType.TYPE_CLASS_NUMBER).apply {
            setText(storage.dailyLimit.toString())
        }
        quizCard.addView(makeChipRow(listOf(20, 30, 50, 100), "#1E293B", "#334155") { v ->
            storage.dailyLimit = v
            limitInput.setText(v.toString())
            toast(tr("toast_saved"))
        })
        quizCard.addView(limitInput)

        quizCard.addView(makeSmallLabel(tr("set_per_unlock_lbl"), "#CBD5E1", true).apply {
            setPadding(0, dp(4), 0, dp(6))
        })
        val perUnlockInput = makeInput(tr("set_per_unlock_lbl"), InputType.TYPE_CLASS_NUMBER).apply {
            setText(storage.wordsPerUnlock.toString())
        }
        quizCard.addView(perUnlockInput)
        contentContainer.addView(quizCard)

        // 3. Active Phone Usage Timer Card (0..60 minutes)
        val timerCard = makeCard(tr("set_active_timer_title"))
        timerCard.addView(makeSmallLabel(tr("set_active_timer_desc"), "#94A3B8", false).apply {
            setPadding(0, 0, 0, dp(8))
        })
        val timerStatus = if (storage.activeTimerMinutes == 0) {
            tr("set_active_timer_status_off")
        } else {
            tr("set_active_timer_status_on", storage.activeTimerMinutes)
        }
        timerCard.addView(makeSmallLabel(timerStatus, "#34D399", true).apply {
            setPadding(0, 0, 0, dp(10))
        })
        val activeTimerInput = makeInput(tr("set_active_timer_hint"), InputType.TYPE_CLASS_NUMBER).apply {
            setText(storage.activeTimerMinutes.toString())
        }
        timerCard.addView(makeChipRow(listOf(0, 5, 15, 30, 45, 60), "#0F2922", "#10B981") { mins ->
            storage.activeTimerMinutes = mins
            activeTimerInput.setText(mins.toString())
            notifyServiceReload()
            renderCurrentTab()
            toast(tr("toast_saved"))
        })
        timerCard.addView(activeTimerInput)
        contentContainer.addView(timerCard)

        // 4. Hint Limit (5..60) & Emergency Zipper Limit (0..50) Card
        val limitsCard = makeCard(tr("set_limits_title"))

        limitsCard.addView(
            makeSmallLabel(
                tr(
                    "set_hint_limit_status",
                    storage.getHintsUsedToday(),
                    storage.hintDailyLimit,
                    storage.getHintsRemaining()
                ),
                "#FBBF24",
                true
            ).apply {
                setPadding(0, 0, 0, dp(8))
            }
        )
        val hintLimitInput = makeInput(tr("set_hint_limit_hint"), InputType.TYPE_CLASS_NUMBER).apply {
            setText(storage.hintDailyLimit.toString())
        }
        limitsCard.addView(makeChipRow(listOf(5, 10, 20, 30, 60), "#2B2110", "#D97706") { lim ->
            storage.hintDailyLimit = lim
            hintLimitInput.setText(lim.toString())
            renderCurrentTab()
            toast(tr("toast_saved"))
        })
        limitsCard.addView(hintLimitInput)

        val emText = if (storage.emergencyDailyLimit == 0) {
            tr("set_emergency_status_off")
        } else {
            tr(
                "set_emergency_status_on",
                storage.getEmergencyUsedToday(),
                storage.emergencyDailyLimit,
                storage.getEmergencyRemaining()
            )
        }
        limitsCard.addView(makeSmallLabel(emText, "#FCA5A5", true).apply {
            setPadding(0, dp(8), 0, dp(8))
        })
        val emergencyInput = makeInput(tr("set_emergency_hint"), InputType.TYPE_CLASS_NUMBER).apply {
            setText(storage.emergencyDailyLimit.toString())
        }
        limitsCard.addView(makeChipRow(listOf(0, 2, 3, 5, 10), "#3B1219", "#DC2626") { lim ->
            storage.emergencyDailyLimit = lim
            emergencyInput.setText(lim.toString())
            renderCurrentTab()
            toast(tr("toast_saved"))
        })
        limitsCard.addView(emergencyInput)

        limitsCard.addView(
            makeButton(tr("save_settings_btn"), "#4F46E5", null) {
                limitInput.text.toString().toIntOrNull()?.let { if (it > 0) storage.dailyLimit = it }
                perUnlockInput.text.toString().toIntOrNull()?.let { if (it in 1..20) storage.wordsPerUnlock = it }
                activeTimerInput.text.toString().toIntOrNull()?.let { if (it in 0..60) storage.activeTimerMinutes = it }
                hintLimitInput.text.toString().toIntOrNull()?.let { if (it in 5..60) storage.hintDailyLimit = it }
                emergencyInput.text.toString().toIntOrNull()?.let { if (it in 0..50) storage.emergencyDailyLimit = it }
                notifyServiceReload()
                renderCurrentTab()
                toast(tr("toast_saved"))
            }
        )
        contentContainer.addView(limitsCard)

        // 5. TTS Pronunciation Card
        val ttsCard = makeCard(tr("set_tts_title"))
        val currentTtsLabel = ttsLanguages.find { it.first == storage.ttsLanguage }?.second ?: storage.ttsLanguage
        ttsCard.addView(
            makeButton("🔊  ${tr("tts_lang_btn", currentTtsLabel)}", "#1E293B", "#6366F1") {
                showTtsLanguageDialog()
            }
        )
        ttsCard.addView(
            makeButton(
                if (storage.autoSpeak) tr("auto_speak_on") else tr("auto_speak_off"),
                if (storage.autoSpeak) "#065F46" else "#1E293B",
                if (storage.autoSpeak) "#10B981" else "#334155"
            ) {
                storage.autoSpeak = !storage.autoSpeak
                renderCurrentTab()
            }
        )
        ttsCard.addView(
            makeButton(tr("tts_offline_btn"), "#090D16", "#283548") {
                skipNextRelock = true
                try {
                    startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            }
        )
        contentContainer.addView(ttsCard)

        // 6. App Access Password Card
        val secCard = makeCard(tr("set_security_title"))
        val hasPass = storage.hasAppPassword()
        secCard.addView(
            makeSmallLabel(
                if (hasPass) tr("pass_status_on") else tr("pass_status_off"),
                if (hasPass) "#34D399" else "#94A3B8",
                true
            ).apply {
                setPadding(0, 0, 0, dp(10))
            }
        )
        if (!hasPass) {
            secCard.addView(
                makeButton(tr("pass_create_btn"), "#4F46E5", null) {
                    showCreateOrChangePasswordDialog(isChanging = false)
                }
            )
        } else {
            secCard.addView(
                makeButton(tr("pass_change_btn"), "#1E293B", "#6366F1") {
                    showCreateOrChangePasswordDialog(isChanging = true)
                }
            )
            secCard.addView(
                makeButton(tr("pass_remove_btn"), "#3B1219", "#7F1D1D") {
                    showRemovePasswordDialog()
                }
            )
        }
        contentContainer.addView(secCard)
    }

    // =========================================================================
    // Dialogs & Actions
    // =========================================================================

    private fun showCreateOrChangePasswordDialog(isChanging: Boolean) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(4))
        }

        val oldInput = EditText(this).apply {
            hint = tr("dlg_old_pass")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val newInput = EditText(this).apply {
            hint = tr("dlg_new_pass")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val confirmInput = EditText(this).apply {
            hint = tr("dlg_confirm_pass")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        if (isChanging) layout.addView(oldInput)
        layout.addView(newInput)
        layout.addView(confirmInput)

        AlertDialog.Builder(this)
            .setTitle(if (isChanging) tr("pass_change_btn") else tr("pass_create_btn"))
            .setView(layout)
            .setPositiveButton(tr("dlg_save")) { _, _ ->
                if (isChanging && !storage.verifyAppPassword(oldInput.text.toString())) {
                    toast(tr("pass_old_wrong"))
                    return@setPositiveButton
                }
                val newPass = newInput.text.toString()
                val confirm = confirmInput.text.toString()
                when {
                    newPass.length < 4 -> toast(tr("pass_short_err"))
                    newPass != confirm -> toast(tr("pass_mismatch_err"))
                    else -> {
                        storage.setAppPassword(newPass)
                        isUnlockedThisSession = true
                        renderCurrentTab()
                        toast(tr("pass_saved"))
                    }
                }
            }
            .setNegativeButton(tr("dlg_cancel"), null)
            .show()
    }

    private fun showRemovePasswordDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(4))
        }
        val oldInput = EditText(this).apply {
            hint = tr("dlg_old_pass")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        layout.addView(oldInput)

        AlertDialog.Builder(this)
            .setTitle(tr("pass_remove_btn"))
            .setView(layout)
            .setPositiveButton(tr("dlg_yes_delete")) { _, _ ->
                if (storage.verifyAppPassword(oldInput.text.toString())) {
                    storage.clearAppPassword()
                    isUnlockedThisSession = true
                    renderCurrentTab()
                    toast(tr("pass_removed"))
                } else {
                    toast(tr("pass_old_wrong"))
                }
            }
            .setNegativeButton(tr("dlg_cancel"), null)
            .show()
    }

    private fun showTtsLanguageDialog() {
        val labels = ttsLanguages.map { it.second }.toTypedArray()
        val currentIdx = ttsLanguages.indexOfFirst { it.first == storage.ttsLanguage }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(tr("tts_lang_dialog"))
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                storage.ttsLanguage = ttsLanguages[which].first
                renderCurrentTab()
                dialog.dismiss()
            }
            .setNegativeButton(tr("dlg_cancel"), null)
            .show()
    }

    private fun toggleLockService() {
        if (!storage.isLockEnabled) {
            if (!Settings.canDrawOverlays(this)) {
                toast(tr("toast_need_overlay"))
                return
            }
            if (storage.getDailyPool().isEmpty()) {
                toast(tr("toast_need_words"))
                return
            }
            storage.isLockEnabled = true
            startLockService()
            toast(tr("toast_lock_on"))
        } else {
            storage.isLockEnabled = false
            stopService(Intent(this, LockService::class.java))
            toast(tr("toast_lock_off"))
        }
        renderCurrentTab()
    }

    private fun startLockService() {
        val intent = Intent(this, LockService::class.java)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun notifyServiceReload() {
        if (storage.isLockEnabled) {
            val intent = Intent(this, LockService::class.java).apply {
                action = LockService.ACTION_RELOAD_SETTINGS
            }
            ContextCompat.startForegroundService(this, intent)
        }
    }

    private fun testLockNow() {
        if (!Settings.canDrawOverlays(this)) {
            toast(tr("toast_need_overlay"))
            return
        }
        if (storage.getDailyPool().isEmpty()) {
            toast(tr("toast_need_words"))
            return
        }
        val intent = Intent(this, LockService::class.java).apply {
            action = LockService.ACTION_SHOW_TEST
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun importDocumentAsync(uri: Uri) {
        toast(tr("toast_import_loading"))
        ioExecutor.execute {
            try {
                val extracted = DocumentParser.extractTextFromUri(this, uri)
                val parsed = storage.parseTextToWords(extracted)
                runOnUiThread {
                    if (parsed.isEmpty()) {
                        toast(tr("toast_import_empty"))
                    } else {
                        val added = storage.addWords(parsed)
                        renderCurrentTab()
                        toast(tr("toast_import_ok", added))
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    toast(tr("toast_import_err", e.message ?: "Error"))
                }
            }
        }
    }

    // =========================================================================
    // UI Helpers
    // =========================================================================

    private fun makeChipRow(
        values: List<Int>,
        fillHex: String,
        strokeHex: String,
        onSelect: (Int) -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }
        values.forEachIndexed { idx, v ->
            val chip = Button(this).apply {
                text = v.toString()
                textSize = 12.5f
                minimumWidth = 0
                minWidth = 0
                setPadding(0, dp(8), 0, dp(8))
                setTextColor(Color.WHITE)
                background = roundedBg(fillHex, 10f, strokeHex)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < values.lastIndex) marginEnd = dp(5)
                }
                setOnClickListener { onSelect(v) }
            }
            row.addView(chip)
        }
        return row
    }

    private fun makeMetricBox(marginEndDp: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#090D16", 14f, "#1E293B")
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (marginEndDp > 0) marginEnd = dp(marginEndDp)
            }
        }
    }

    private fun makeSmallLabel(txt: String, colorHex: String, bold: Boolean): TextView {
        return TextView(this).apply {
            text = txt
            textSize = 12f
            setTextColor(Color.parseColor(colorHex))
            if (bold) setTypeface(null, Typeface.BOLD)
        }
    }

    private fun makeBigValue(txt: String): TextView {
        return TextView(this).apply {
            text = txt
            textSize = 21f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(2))
        }
    }

    private fun makeCard(header: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#111827", 18f, "#1F2937")
            setPadding(dp(16), dp(16), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }

            val titleView = TextView(this@MainActivity).apply {
                text = header
                textSize = 15.5f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 0, 0, dp(12))
            }
            addView(titleView)
        }
    }

    private fun makeButton(label: String, bgHex: String, strokeHex: String?, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 13.5f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = roundedBg(bgHex, 12f, strokeHex)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeInput(hintText: String, type: Int): EditText {
        return EditText(this).apply {
            hint = hintText
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 14.5f
            inputType = type
            background = roundedBg("#090D16", 10f, "#283548")
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }
    }

    private fun roundedBg(fillHex: String, radiusDp: Float, strokeHex: String?): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            cornerRadius = dp(radiusDp.toInt()).toFloat()
            if (strokeHex != null) {
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
