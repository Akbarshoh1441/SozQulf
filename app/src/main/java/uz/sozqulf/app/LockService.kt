package uz.sozqulf.app

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.CountDownTimer
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.random.Random

class LockService : Service() {

    companion object {
        const val ACTION_SHOW_TEST = "uz.sozqulf.app.SHOW_TEST"
        const val ACTION_RELOAD_SETTINGS = "uz.sozqulf.app.RELOAD_SETTINGS"
        private const val CHANNEL_ID = "sozqulf_service_channel"
        private const val NOTIF_ID = 1001
    }

    private lateinit var windowManager: WindowManager
    private lateinit var storage: WordStorage
    private var overlayView: View? = null
    private var activeCountDown: CountDownTimer? = null

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingSpeech: String? = null

    // Telefon ishlayotganda so'z-qulfni ishga tushiruvchi taymer
    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeTimerRunnable = Runnable {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (storage.isLockEnabled && pm.isInteractive && !km.isKeyguardLocked && overlayView == null) {
            showLockOverlay(triggeredByTimer = true)
        } else {
            scheduleActiveUsageTimer()
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> cancelActiveUsageTimer()
                Intent.ACTION_USER_PRESENT -> {
                    cancelActiveUsageTimer()
                    showLockOverlay(triggeredByTimer = false)
                }
                Intent.ACTION_SCREEN_ON -> {
                    val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                    if (!km.isKeyguardLocked) {
                        cancelActiveUsageTimer()
                        showLockOverlay(triggeredByTimer = false)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        storage = WordStorage(this)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                tts?.setSpeechRate(0.92f)
                pendingSpeech?.let {
                    speakWord(it)
                    pendingSpeech = null
                }
            }
        }

        createNotificationChannel()
        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        scheduleActiveUsageTimer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!storage.isLockEnabled && intent?.action != ACTION_SHOW_TEST) {
            stopSelf()
            return START_NOT_STICKY
        }
        updateNotification()
        when (intent?.action) {
            ACTION_SHOW_TEST -> showLockOverlay(triggeredByTimer = false)
            ACTION_RELOAD_SETTINGS -> scheduleActiveUsageTimer()
            else -> scheduleActiveUsageTimer()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        cancelActiveUsageTimer()
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        removeOverlay(rescheduleTimer = false)
        tts?.stop()
        tts?.shutdown()
        tts = null
        isTtsReady = false
    }

    private fun scheduleActiveUsageTimer() {
        cancelActiveUsageTimer()
        if (!storage.isLockEnabled) return
        val minutes = storage.activeTimerMinutes
        if (minutes <= 0) return

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) return

        mainHandler.postDelayed(activeTimerRunnable, minutes * 60_000L)
    }

    private fun cancelActiveUsageTimer() {
        mainHandler.removeCallbacks(activeTimerRunnable)
    }

    private fun tr(key: String, vararg args: Any): String {
        return AppStrings.t(storage.appLanguage, key, *args)
    }

    private fun speakWord(rawText: String) {
        val cleanText = rawText.split("/", ";").firstOrNull()?.trim().orEmpty()
        if (cleanText.isEmpty()) return

        if (!isTtsReady || tts == null) {
            pendingSpeech = cleanText
            return
        }

        val locale = Locale.forLanguageTag(storage.ttsLanguage)
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Toast.makeText(
                this,
                tr("toast_tts_missing", storage.ttsLanguage),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "sozqulf_tts")
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Söz-QULF",
            NotificationManager.IMPORTANCE_LOW
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE
        )
        val timerText = if (storage.activeTimerMinutes > 0) {
            tr("timer_min_short", storage.activeTimerMinutes)
        } else {
            tr("timer_off_short")
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(tr("notif_title"))
            .setContentText(tr("notif_text", storage.wordsPerUnlock, timerText, storage.getCurrentStreak()))
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification())
    }

    private fun showLockOverlay(triggeredByTimer: Boolean) {
        if (overlayView != null) return
        if (!Settings.canDrawOverlays(this)) return

        val quizWords = storage.pickQuizWords()
        if (quizWords.isEmpty()) return

        cancelActiveUsageTimer()

        val poolSize = storage.getDailyPool().size
        val dirMode = storage.quizDirection
        // Har bir so'z uchun yo'nalish: true = Ona tili -> Boshqa til, false = Boshqa til -> Ona tili
        val perWordReverse = quizWords.map {
            when (dirMode) {
                WordStorage.DIR_NATIVE_TO_FOREIGN -> true
                WordStorage.DIR_MIXED -> Random.nextBoolean()
                else -> false
            }
        }
        var currentIndex = 0

        val themedContext = ContextThemeWrapper(this, R.style.Theme_SozQulf)

        val root = object : FrameLayout(themedContext) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) return true
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(Color.parseColor("#090D16"))
            isFocusableInTouchMode = true
        }

        val scroll = ScrollView(themedContext).apply {
            isFillViewport = true
        }

        val container = LinearLayout(themedContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(38), dp(22), dp(26))
        }

        // Branded Header (Logo + Söz-QULF)
        val headerRow = LinearLayout(themedContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(6)
            }
        }
        val logoView = ImageView(themedContext).apply {
            setImageResource(R.drawable.ic_sozqulf_logo)
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply {
                marginEnd = dp(10)
            }
        }
        val brandText = TextView(themedContext).apply {
            text = "Söz-QULF"
            textSize = 18f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        headerRow.addView(logoView)
        headerRow.addView(brandText)

        val badgeText = TextView(themedContext).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#818CF8"))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val miniStatsText = TextView(themedContext).apply {
            textSize = 12.5f
            setTextColor(Color.parseColor("#FBBF24"))
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(10))
        }

        val progressBar = ProgressBar(
            themedContext,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = quizWords.size
            progress = 1
            progressTintList = ColorStateList.valueOf(Color.parseColor("#10B981"))
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#1F2937"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(7)
            ).apply {
                bottomMargin = dp(10)
            }
        }

        val subtitleText = TextView(themedContext).apply {
            text = if (triggeredByTimer) tr("lock_subtitle_timer") else tr("lock_subtitle_normal")
            textSize = 13.5f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(14))
        }

        // Question Card
        val card = LinearLayout(themedContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundedBg("#111827", 22f, "#283548")
            setPadding(dp(22), dp(22), dp(22), dp(20))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(16)
            }
        }

        val dirPill = TextView(themedContext).apply {
            textSize = 11.5f
            setTextColor(Color.parseColor("#93C5FD"))
            setTypeface(null, Typeface.BOLD)
            background = roundedBg("#1E293B", 12f, "#334155")
            setPadding(dp(12), dp(4), dp(12), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }

        val wordText = TextView(themedContext).apply {
            textSize = 29f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val speakBtn = Button(themedContext).apply {
            text = "🔊  ${tr("lock_speak_btn")}"
            textSize = 13.5f
            isAllCaps = false
            setTextColor(Color.parseColor("#C7D2FE"))
            background = roundedBg("#1A2234", 20f, "#6366F1")
            setPadding(dp(18), dp(8), dp(18), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(14)
            }
        }

        val feedbackText = TextView(themedContext).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#FCA5A5"))
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }

        card.addView(dirPill)
        card.addView(wordText)
        card.addView(speakBtn)
        card.addView(feedbackText)

        val answerInput = EditText(themedContext).apply {
            hint = tr("lock_input_hint")
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 17f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_DONE
            isSingleLine = true
            background = roundedBg("#111827", 14f, "#6366F1")
            setPadding(dp(18), dp(15), dp(18), dp(15))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }

        val checkBtn = Button(themedContext).apply {
            text = tr("lock_check_btn")
            textSize = 15.5f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = roundedBg("#4F46E5", 14f, null)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }

        val hintBtn = Button(themedContext).apply {
            textSize = 13.5f
            isAllCaps = false
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(16)
            }
        }

        // Kiyim zamogi ko'rinishidagi shoshilinch ochish
        val emLimit = storage.emergencyDailyLimit
        val emRemaining = storage.getEmergencyRemaining()

        val zipperView = ZipperUnlockView(themedContext).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(162)
            )
            visibility = if (emLimit == 0) View.GONE else View.VISIBLE
            updateState(
                label = tr("zipper_label"),
                subLabel = tr("zipper_sub"),
                opening = tr("zipper_opening"),
                exhausted = tr("zipper_exhausted"),
                rem = emRemaining,
                limit = emLimit
            )
            onUnlocked = {
                if (storage.consumeEmergencyUnlock()) {
                    val left = storage.getEmergencyRemaining()
                    hideKeyboard(answerInput)
                    Toast.makeText(
                        this@LockService,
                        tr("zipper_used_toast", left, storage.emergencyDailyLimit),
                        Toast.LENGTH_LONG
                    ).show()
                    removeOverlay(rescheduleTimer = true)
                } else {
                    updateState(
                        label = tr("zipper_label"),
                        subLabel = tr("zipper_sub"),
                        opening = tr("zipper_opening"),
                        exhausted = tr("zipper_exhausted"),
                        rem = 0,
                        limit = storage.emergencyDailyLimit
                    )
                    Toast.makeText(this@LockService, tr("zipper_none_toast"), Toast.LENGTH_SHORT).show()
                }
            }
            onExhaustedTap = {
                Toast.makeText(this@LockService, tr("zipper_none_toast"), Toast.LENGTH_SHORT).show()
            }
        }

        fun updateHintButtonState() {
            val rem = storage.getHintsRemaining()
            val lim = storage.hintDailyLimit
            if (rem > 0) {
                hintBtn.isEnabled = true
                hintBtn.text = tr("lock_hint_btn", rem, lim)
                hintBtn.setTextColor(Color.parseColor("#E2E8F0"))
                hintBtn.background = roundedBg("#1E293B", 14f, "#334155")
            } else {
                hintBtn.isEnabled = false
                hintBtn.text = tr("lock_hint_exhausted", lim)
                hintBtn.setTextColor(Color.parseColor("#64748B"))
                hintBtn.background = roundedBg("#111827", 14f, "#1F2937")
            }
        }

        fun updateLiveStats() {
            val todayStats = storage.getTodayStats()
            val streak = storage.getCurrentStreak()
            miniStatsText.text = tr("lock_mini_stats", streak, todayStats.uniqueCorrectCount, poolSize)
        }

        fun isCurrentReverse() = perWordReverse[currentIndex]
        fun getQuestion(item: WordItem) = if (isCurrentReverse()) item.translation else item.word
        fun getExpected(item: WordItem) = if (isCurrentReverse()) item.word else item.translation

        speakBtn.setOnClickListener {
            if (currentIndex in quizWords.indices) {
                val item = quizWords[currentIndex]
                val spoken = if (isCurrentReverse()) getExpected(item) else getQuestion(item)
                speakWord(spoken)
            }
        }

        fun renderCurrentWord() {
            activeCountDown?.cancel()
            val item = quizWords[currentIndex]
            val rev = isCurrentReverse()
            badgeText.text = "${currentIndex + 1} / ${quizWords.size}"
            progressBar.progress = currentIndex + 1
            dirPill.text = if (rev) tr("lock_dir_badge_n2f") else tr("lock_dir_badge_f2n")
            updateLiveStats()
            updateHintButtonState()

            wordText.text = getQuestion(item)
            feedbackText.text = ""
            answerInput.setText("")

            speakBtn.visibility = if (rev) View.GONE else View.VISIBLE
            if (!rev && storage.autoSpeak) {
                speakWord(getQuestion(item))
            }

            answerInput.requestFocus()
        }

        fun verifyAnswer() {
            val item = quizWords[currentIndex]
            val expected = getExpected(item)
            val typed = answerInput.text.toString()

            if (storage.checkAnswer(expected, typed)) {
                storage.recordResult(item, true)
                updateLiveStats()
                currentIndex++
                if (currentIndex >= quizWords.size) {
                    val streakNow = storage.getCurrentStreak()
                    updateNotification()
                    hideKeyboard(answerInput)
                    Toast.makeText(
                        this,
                        tr("lock_done_toast", streakNow),
                        Toast.LENGTH_SHORT
                    ).show()
                    removeOverlay(rescheduleTimer = true)
                } else {
                    renderCurrentWord()
                }
            } else {
                storage.recordResult(item, false)
                updateLiveStats()
                feedbackText.setTextColor(Color.parseColor("#FCA5A5"))
                feedbackText.text = tr("lock_wrong")
                answerInput.selectAll()
            }
        }

        checkBtn.setOnClickListener { verifyAnswer() }

        answerInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                verifyAnswer()
                true
            } else {
                false
            }
        }

        hintBtn.setOnClickListener {
            if (!storage.consumeHint()) {
                updateHintButtonState()
                return@setOnClickListener
            }
            val item = quizWords[currentIndex]
            val expected = getExpected(item)
            val rev = isCurrentReverse()
            storage.recordResult(item, false)
            updateLiveStats()
            hintBtn.isEnabled = false
            activeCountDown?.cancel()

            activeCountDown = object : CountDownTimer(10_000, 1_000) {
                override fun onTick(millisUntilFinished: Long) {
                    val sec = (millisUntilFinished / 1000) + 1
                    hintBtn.text = tr("lock_hint_wait", sec)
                }

                override fun onFinish() {
                    feedbackText.setTextColor(Color.parseColor("#FDE047"))
                    feedbackText.text = tr("lock_hint_answer", expected)
                    hintBtn.text = tr("lock_hint_type")

                    if (rev) {
                        speakBtn.visibility = View.VISIBLE
                        speakWord(expected)
                    }

                    activeCountDown = object : CountDownTimer(5_000, 1_000) {
                        override fun onTick(millisUntilFinished: Long) {}
                        override fun onFinish() {
                            feedbackText.text = ""
                            if (rev) speakBtn.visibility = View.GONE
                            updateHintButtonState()
                        }
                    }.start()
                }
            }.start()
        }

        container.addView(headerRow)
        container.addView(badgeText)
        container.addView(miniStatsText)
        container.addView(progressBar)
        container.addView(subtitleText)
        container.addView(card)
        container.addView(answerInput)
        container.addView(checkBtn)
        container.addView(hintBtn)
        container.addView(zipperView)
        scroll.addView(container)
        root.addView(scroll)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        try {
            windowManager.addView(root, params)
            overlayView = root
            renderCurrentWord()
            answerInput.postDelayed({
                answerInput.requestFocus()
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(answerInput, InputMethodManager.SHOW_IMPLICIT)
            }, 250)
        } catch (_: Exception) {
            overlayView = null
            scheduleActiveUsageTimer()
        }
    }

    private fun hideKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun removeOverlay(rescheduleTimer: Boolean) {
        activeCountDown?.cancel()
        activeCountDown = null
        pendingSpeech = null
        tts?.stop()
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        if (rescheduleTimer) {
            scheduleActiveUsageTimer()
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

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
