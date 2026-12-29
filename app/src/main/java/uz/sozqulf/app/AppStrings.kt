package uz.sozqulf.app

import java.time.DayOfWeek

object AppStrings {

    const val LANG_UZ = "uz"
    const val LANG_RU = "ru"
    const val LANG_EN = "en"

    fun t(lang: String, key: String, vararg args: Any): String {
        val map = when (lang) {
            LANG_RU -> ru
            LANG_EN -> en
            else -> uz
        }
        val template = map[key] ?: uz[key] ?: key
        return if (args.isEmpty()) template else try {
            String.format(template, *args)
        } catch (_: Exception) {
            template
        }
    }

    fun dayShort(lang: String, day: DayOfWeek): String = when (lang) {
        LANG_RU -> when (day) {
            DayOfWeek.MONDAY -> "Пн"
            DayOfWeek.TUESDAY -> "Вт"
            DayOfWeek.WEDNESDAY -> "Ср"
            DayOfWeek.THURSDAY -> "Чт"
            DayOfWeek.FRIDAY -> "Пт"
            DayOfWeek.SATURDAY -> "Сб"
            DayOfWeek.SUNDAY -> "Вс"
        }
        LANG_EN -> when (day) {
            DayOfWeek.MONDAY -> "Mo"
            DayOfWeek.TUESDAY -> "Tu"
            DayOfWeek.WEDNESDAY -> "We"
            DayOfWeek.THURSDAY -> "Th"
            DayOfWeek.FRIDAY -> "Fr"
            DayOfWeek.SATURDAY -> "Sa"
            DayOfWeek.SUNDAY -> "Su"
        }
        else -> when (day) {
            DayOfWeek.MONDAY -> "Du"
            DayOfWeek.TUESDAY -> "Se"
            DayOfWeek.WEDNESDAY -> "Ch"
            DayOfWeek.THURSDAY -> "Pa"
            DayOfWeek.FRIDAY -> "Ju"
            DayOfWeek.SATURDAY -> "Sh"
            DayOfWeek.SUNDAY -> "Ya"
        }
    }

    private val uz = mapOf(
        "app_tagline" to "Intizomli til o'rganish qulfi",
        "tab_home" to "Asosiy",
        "tab_words" to "So'zlar",
        "tab_settings" to "Sozlamalar",

        // Lock control & Hero
        "status_active" to "QULF FAOL",
        "status_inactive" to "QULF O'CHIQ",
        "lock_turn_on" to "Qulfni yoqish",
        "lock_turn_off" to "Qulfni o'chirish",
        "test_now" to "Qulfni sinash",
        "hero_sub_active" to "Har ochishda %d ta so'z  •  Faol taymer: %s",
        "hero_sub_inactive" to "Yoqilganda har ekran ochilishida so'zlar so'raladi",
        "timer_off_short" to "o'chiq",
        "timer_min_short" to "%d daq",
        "boot_hint" to "Telefon qayta yonganda avtomatik ishga tushadi",

        // Permissions
        "perm_title" to "Tizim ruxsatlari",
        "perm_all_ok" to "Barcha ruxsatlar faol  •  Tizim tayyor",
        "perm_overlay_ok" to "Ekran ustidan ko'rsatish: Yoqilgan",
        "perm_overlay_no" to "Ekran ustidan ko'rsatish: Ruxsat berish",
        "perm_battery_ok" to "Batareya cheklovi: O'chirilgan",
        "perm_battery_no" to "Batareya cheklovi: O'chirish",
        "perm_notif" to "Bildirishnoma ruxsatini berish",

        // Stats & Streak
        "stats_title" to "Statistika va Streak",
        "streak_label" to "STREAK",
        "streak_days" to "%d kun",
        "streak_done" to "Rekord: %d  •  Bugun bajarildi",
        "streak_wait" to "Rekord: %d  •  Kutilmoqda",
        "today_label" to "BUGUN YODLANDI",
        "today_words" to "%d / %d",
        "today_accuracy" to "To'g'ri: %d  •  Aniqlik: %d%%",
        "today_coverage" to "Kunlik qamrov: %d%% (%d / %d noyob so'z)",
        "mastered_info" to "O'zlashtirilgan (≥3 to'g'ri): %d / %d  •  Bugun xato: %d",
        "week_chart_title" to "So'nggi 7 kunlik faollik",

        // Words tab
        "words_summary" to "Jami baza: %d ta  •  Faol to'plam: %d–%d (%d ta)",
        "next_batch" to "Keyingi to'plamga o'tish",
        "import_title" to "Fayldan so'z yuklash",
        "import_hint" to "Qo'llab-quvvatlanadi: TXT, CSV, PDF, DOC, DOCX, XLS, XLSX.\nHar qatorda: so'z - tarjima  yoki  2 ustunli jadval.",
        "import_btn" to "Fayl tanlash (PDF / Word / Excel / TXT)",
        "manual_title" to "Qo'lda so'z qo'shish",
        "hint_word" to "Boshqa tildagi so'z",
        "hint_trans" to "Tarjimasi (sinonimlar uchun / ishlating)",
        "add_word_btn" to "So'zni qo'shish",
        "add_samples_btn" to "10 ta namuna so'z qo'shish",
        "clear_words_btn" to "Barcha so'zlarni o'chirish",
        "search_hint" to "So'zlar ichidan qidirish...",
        "words_list_title" to "Faol va barcha so'zlar (%d)",
        "words_empty" to "Hozircha so'z yo'q. Fayl yuklang yoki qo'lda kiriting.",
        "word_stats_fmt" to "✓ %d   ✕ %d",
        "delete_word_title" to "So'zni o'chirish",
        "delete_word_msg" to "'%s' so'zini bazadan o'chirmoqchimisiz?",

        // Settings tab
        "set_quiz_title" to "Test va kunlik limit",
        "set_daily_limit_lbl" to "Kunlik so'zlar limiti",
        "set_per_unlock_lbl" to "Har ochishda so'raladigan so'z soni (1–20)",
        "set_direction_lbl" to "So'rash yo'nalishi",
        "dir_foreign_native" to "Boshqa til → O'zbekcha",
        "dir_native_foreign" to "O'zbekcha → Boshqa til",
        "dir_mixed" to "Aralash (har ikki yo'nalish)",

        "set_active_timer_title" to "Telefon ishlayotganda faol taymer",
        "set_active_timer_desc" to "Telefondan uzluksiz foydalanayotganingizda ham belgilangan daqiqa o'tgach Söz-QULF chiqadi (0 = o'chiq, 1–60 daqiqa).",
        "set_active_timer_status_off" to "Holati: O'chirilgan",
        "set_active_timer_status_on" to "Holati: Har %d daqiqada ishga tushadi",
        "set_active_timer_hint" to "Daqiqa (0–60)",

        "set_limits_title" to "Yordam va shoshilinch limitlar",
        "set_hint_limit_status" to "«Eslolmadim» limiti (bugun): %d / %d  •  qoldi: %d",
        "set_hint_limit_hint" to "Kunlik «Eslolmadim» limiti (5–60)",
        "set_emergency_status_off" to "Shoshilinch zamok: o'chirilgan (0)",
        "set_emergency_status_on" to "Shoshilinch zamok (bugun): %d / %d  •  qoldi: %d",
        "set_emergency_hint" to "Kunlik shoshilinch ochish limiti (0–50)",
        "save_settings_btn" to "Sozlamalarni saqlash",

        "set_tts_title" to "Talaffuz (Text-to-Speech)",
        "tts_lang_btn" to "Talaffuz tili: %s",
        "tts_lang_dialog" to "Talaffuz tilini tanlang",
        "auto_speak_on" to "Avto-talaffuz: YOQILGAN",
        "auto_speak_off" to "Avto-talaffuz: O'CHIQ",
        "tts_offline_btn" to "Oflayn ovoz paketlarini sozlash",

        "set_security_title" to "Ilovaga kirish paroli",
        "pass_status_on" to "Parol himoyasi: FAOL",
        "pass_status_off" to "Parol himoyasi: O'RNATILMAGAN",
        "pass_create_btn" to "Yangi parol yaratish",
        "pass_change_btn" to "Parolni o'zgartirish",
        "pass_remove_btn" to "Parolni o'chirish",

        "set_app_lang_title" to "Ilova interfeys tili",

        // Password dialogs & Gate
        "gate_title" to "Ilova himoyalangan",
        "gate_subtitle" to "Davom etish uchun parolni kiriting",
        "gate_hint" to "Parolni kiriting...",
        "gate_unlock_btn" to "Kirish",
        "gate_wrong" to "Parol noto'g'ri!",
        "dlg_old_pass" to "Joriy parol",
        "dlg_new_pass" to "Yangi parol (kamida 4 belgi)",
        "dlg_confirm_pass" to "Yangi parolni tasdiqlang",
        "dlg_save" to "Saqlash",
        "dlg_cancel" to "Bekor qilish",
        "dlg_yes_delete" to "Ha, o'chirish",
        "dlg_confirm_title" to "Tasdiqlash",
        "dlg_clear_msg" to "Barcha so'zlar o'chirilsinmi? (Streak va tarix saqlanadi)",
        "pass_short_err" to "Parol kamida 4 ta belgidan iborat bo'lishi kerak",
        "pass_mismatch_err" to "Parollar mos kelmadi",
        "pass_old_wrong" to "Joriy parol noto'g'ri",
        "pass_saved" to "Parol muvaffaqiyatli o'rnatildi",
        "pass_removed" to "Parol himoyasi o'chirildi",

        // Lock Overlay & Zipper
        "lock_subtitle_normal" to "Telefonni ochish uchun tarjimasini yozing",
        "lock_subtitle_timer" to "Faol taymer: davom etish uchun so'zlarni yozing",
        "lock_mini_stats" to "Streak: %d kun  •  Bugun: %d / %d",
        "lock_dir_badge_f2n" to "Boshqa til → Ona tili",
        "lock_dir_badge_n2f" to "Ona tili → Boshqa til",
        "lock_speak_btn" to "Talaffuzni tinglash",
        "lock_input_hint" to "Tarjimani yozing...",
        "lock_check_btn" to "Tekshirish",
        "lock_wrong" to "Noto'g'ri! Yana urinib ko'ring.",
        "lock_hint_btn" to "Eslolmadim (10s)  •  %d/%d",
        "lock_hint_exhausted" to "Eslolmadim limiti tugadi (0/%d)",
        "lock_hint_wait" to "Kuting... %d soniya",
        "lock_hint_answer" to "To'g'ri javob: %s (5 soniya)",
        "lock_hint_type" to "Endi yoddan yozib tasdiqlang",
        "lock_done_toast" to "Barakalla! Streak: %d kun",

        "zipper_label" to "SHOSHILINCH",
        "zipper_sub" to "Pastga torting",
        "zipper_opening" to "Ochilmoqda...",
        "zipper_exhausted" to "LIMIT TUGADI",
        "zipper_used_toast" to "Shoshilinch ochish ishlatildi. Qoldi: %d / %d",
        "zipper_none_toast" to "Bugungi shoshilinch limit tugagan!",

        // Notification & Toasts
        "notif_title" to "Söz-QULF faol",
        "notif_text" to "%d ta so'z  •  Taymer: %s  •  Streak: %d kun",
        "toast_need_overlay" to "Avval 'Ekran ustidan ko'rsatish' ruxsatini bering!",
        "toast_need_words" to "Avval kamida bir nechta so'z qo'shing!",
        "toast_lock_on" to "Söz-QULF yoqildi!",
        "toast_lock_off" to "Söz-QULF o'chirildi",
        "toast_saved" to "Sozlamalar saqlandi",
        "toast_batch_next" to "Keyingi kunlik to'plam faollashdi",
        "toast_fill_both" to "Ikkala maydonni ham to'ldiring",
        "toast_word_added" to "So'z qo'shildi",
        "toast_word_exists" to "Bu so'z allaqachon mavjud",
        "toast_samples_added" to "%d ta namuna so'z qo'shildi",
        "toast_cleared" to "So'zlar bazasi tozalandi",
        "toast_import_loading" to "Fayl o'qilmoqda...",
        "toast_import_ok" to "Fayldan %d ta yangi so'z yuklandi!",
        "toast_import_empty" to "Fayldan so'z juftliklari topilmadi (format: so'z - tarjima)",
        "toast_import_err" to "Faylni o'qishda xatolik: %s",
        "toast_tts_missing" to "Ushbu til ovoz paketi telefonda o'rnatilmagan (%s)"
    )

    private val ru = mapOf(
        "app_tagline" to "Дисциплинированный замок для изучения слов",
        "tab_home" to "Главная",
        "tab_words" to "Слова",
        "tab_settings" to "Настройки",

        "status_active" to "ЗАМОК АКТИВЕН",
        "status_inactive" to "ЗАМОК ВЫКЛЮЧЕН",
        "lock_turn_on" to "Включить замок",
        "lock_turn_off" to "Выключить замок",
        "test_now" to "Проверить замок",
        "hero_sub_active" to "%d слов при входе  •  Таймер: %s",
        "hero_sub_inactive" to "При включении запрашивает слова при разблокировке",
        "timer_off_short" to "выкл",
        "timer_min_short" to "%d мин",
        "boot_hint" to "Автозапуск после перезагрузки телефона активен",

        "perm_title" to "Разрешения системы",
        "perm_all_ok" to "Все разрешения выданы  •  Система готова",
        "perm_overlay_ok" to "Поверх других окон: Включено",
        "perm_overlay_no" to "Поверх других окон: Разрешить",
        "perm_battery_ok" to "Ограничение батареи: Отключено",
        "perm_battery_no" to "Ограничение батареи: Отключить",
        "perm_notif" to "Разрешить уведомления",

        "stats_title" to "Статистика и Серия",
        "streak_label" to "СЕРИЯ (STREAK)",
        "streak_days" to "%d дн.",
        "streak_done" to "Рекорд: %d  •  Сегодня выполнено",
        "streak_wait" to "Рекорд: %d  •  Ожидается",
        "today_label" to "ВЫУЧЕНО СЕГОДНЯ",
        "today_words" to "%d / %d",
        "today_accuracy" to "Верно: %d  •  Точность: %d%%",
        "today_coverage" to "Дневной охват: %d%% (%d / %d уник. слов)",
        "mastered_info" to "Освоено (≥3 верно): %d / %d  •  Ошибок сегодня: %d",
        "week_chart_title" to "Активность за 7 дней",

        "words_summary" to "Всего в базе: %d  •  Активный набор: %d–%d (%d)",
        "next_batch" to "Перейти к следующему набору",
        "import_title" to "Импорт слов из файла",
        "import_hint" to "Поддерживаются: TXT, CSV, PDF, DOC, DOCX, XLS, XLSX.\nФормат: слово - перевод  или таблица из 2 столбцов.",
        "import_btn" to "Выбрать файл (PDF / Word / Excel / TXT)",
        "manual_title" to "Добавить слово вручную",
        "hint_word" to "Иностранное слово",
        "hint_trans" to "Перевод (для синонимов используйте /)",
        "add_word_btn" to "Добавить слово",
        "add_samples_btn" to "Добавить 10 примеров",
        "clear_words_btn" to "Удалить все слова",
        "search_hint" to "Поиск среди слов...",
        "words_list_title" to "Список слов (%d)",
        "words_empty" to "Слов пока нет. Загрузите файл или добавьте вручную.",
        "word_stats_fmt" to "✓ %d   ✕ %d",
        "delete_word_title" to "Удаление слова",
        "delete_word_msg" to "Удалить слово '%s' из базы?",

        "set_quiz_title" to "Тест и дневной лимит",
        "set_daily_limit_lbl" to "Дневной лимит слов",
        "set_per_unlock_lbl" to "Слов за одну разблокировку (1–20)",
        "set_direction_lbl" to "Направление перевода",
        "dir_foreign_native" to "Иностранный → Родной",
        "dir_native_foreign" to "Родной → Иностранный",
        "dir_mixed" to "Смешанный (оба направления)",

        "set_active_timer_title" to "Таймер при активном использовании",
        "set_active_timer_desc" to "Пока телефон включен и используется, Söz-QULF появится через заданное число минут (0 = выкл, 1–60 мин).",
        "set_active_timer_status_off" to "Статус: Выключен",
        "set_active_timer_status_on" to "Статус: Каждые %d мин.",
        "set_active_timer_hint" to "Минуты (0–60)",

        "set_limits_title" to "Лимиты подсказок и срочного входа",
        "set_hint_limit_status" to "Лимит «Не помню» (сегодня): %d / %d  •  осталось: %d",
        "set_hint_limit_hint" to "Дневной лимит «Не помню» (5–60)",
        "set_emergency_status_off" to "Срочная молния: отключена (0)",
        "set_emergency_status_on" to "Срочная молния (сегодня): %d / %d  •  осталось: %d",
        "set_emergency_hint" to "Дневной лимит срочного входа (0–50)",
        "save_settings_btn" to "Сохранить настройки",

        "set_tts_title" to "Произношение (TTS)",
        "tts_lang_btn" to "Язык озвучки: %s",
        "tts_lang_dialog" to "Выберите язык произношения",
        "auto_speak_on" to "Авто-озвучка: ВКЛЮЧЕНА",
        "auto_speak_off" to "Авто-озвучка: ВЫКЛЮЧЕНА",
        "tts_offline_btn" to "Настроить офлайн-голоса",

        "set_security_title" to "Пароль входа в приложение",
        "pass_status_on" to "Защита паролем: АКТИВНА",
        "pass_status_off" to "Защита паролем: НЕ УСТАНОВЛЕНА",
        "pass_create_btn" to "Создать новый пароль",
        "pass_change_btn" to "Изменить пароль",
        "pass_remove_btn" to "Удалить пароль",

        "set_app_lang_title" to "Язык интерфейса",

        "gate_title" to "Доступ защищён",
        "gate_subtitle" to "Введите пароль для входа в приложение",
        "gate_hint" to "Введите пароль...",
        "gate_unlock_btn" to "Войти",
        "gate_wrong" to "Неверный пароль!",
        "dlg_old_pass" to "Текущий пароль",
        "dlg_new_pass" to "Новый пароль (минимум 4 символа)",
        "dlg_confirm_pass" to "Подтвердите новый пароль",
        "dlg_save" to "Сохранить",
        "dlg_cancel" to "Отмена",
        "dlg_yes_delete" to "Да, удалить",
        "dlg_confirm_title" to "Подтверждение",
        "dlg_clear_msg" to "Удалить все слова? (Серия и статистика сохранятся)",
        "pass_short_err" to "Пароль должен содержать не менее 4 символов",
        "pass_mismatch_err" to "Пароли не совпадают",
        "pass_old_wrong" to "Текущий пароль неверен",
        "pass_saved" to "Пароль успешно установлен",
        "pass_removed" to "Защита паролем отключена",

        "lock_subtitle_normal" to "Введите перевод, чтобы разблокировать телефон",
        "lock_subtitle_timer" to "Активный таймер: переведите слова, чтобы продолжить",
        "lock_mini_stats" to "Серия: %d дн.  •  Сегодня: %d / %d",
        "lock_dir_badge_f2n" to "Иностранный → Родной",
        "lock_dir_badge_n2f" to "Родной → Иностранный",
        "lock_speak_btn" to "Прослушать",
        "lock_input_hint" to "Введите перевод...",
        "lock_check_btn" to "Проверить",
        "lock_wrong" to "Неверно! Попробуйте ещё раз.",
        "lock_hint_btn" to "Не помню (10с)  •  %d/%d",
        "lock_hint_exhausted" to "Лимит подсказок исчерпан (0/%d)",
        "lock_hint_wait" to "Подождите... %d сек.",
        "lock_hint_answer" to "Верный ответ: %s (5 сек.)",
        "lock_hint_type" to "Теперь введите по памяти",
        "lock_done_toast" to "Отлично! Серия: %d дн.",

        "zipper_label" to "СРОЧНО",
        "zipper_sub" to "Потяните вниз",
        "zipper_opening" to "Открывается...",
        "zipper_exhausted" to "ЛИМИТ ИСЧЕРПАН",
        "zipper_used_toast" to "Срочное открытие использовано. Осталось: %d / %d",
        "zipper_none_toast" to "Дневной лимит срочных открытий исчерпан!",

        "notif_title" to "Söz-QULF активен",
        "notif_text" to "%d слов  •  Таймер: %s  •  Серия: %d дн.",
        "toast_need_overlay" to "Сначала выдайте разрешение «Поверх других окон»!",
        "toast_need_words" to "Сначала добавьте хотя бы несколько слов!",
        "toast_lock_on" to "Söz-QULF включён!",
        "toast_lock_off" to "Söz-QULF выключен",
        "toast_saved" to "Настройки сохранены",
        "toast_batch_next" to "Активирован следующий набор слов",
        "toast_fill_both" to "Заполните оба поля",
        "toast_word_added" to "Слово добавлено",
        "toast_word_exists" to "Это слово уже существует",
        "toast_samples_added" to "Добавлено %d примеров",
        "toast_cleared" to "База слов очищена",
        "toast_import_loading" to "Чтение файла...",
        "toast_import_ok" to "Из файла загружено %d новых слов!",
        "toast_import_empty" to "Слова не найдены (формат: слово - перевод)",
        "toast_import_err" to "Ошибка чтения файла: %s",
        "toast_tts_missing" to "Голосовой пакет не установлен на телефоне (%s)"
    )

    private val en = mapOf(
        "app_tagline" to "Disciplined vocabulary lock screen",
        "tab_home" to "Home",
        "tab_words" to "Words",
        "tab_settings" to "Settings",

        "status_active" to "LOCK ACTIVE",
        "status_inactive" to "LOCK OFF",
        "lock_turn_on" to "Enable Lock",
        "lock_turn_off" to "Disable Lock",
        "test_now" to "Test Lock Now",
        "hero_sub_active" to "%d words per unlock  •  Timer: %s",
        "hero_sub_inactive" to "Prompts vocabulary quiz every time you unlock",
        "timer_off_short" to "off",
        "timer_min_short" to "%d min",
        "boot_hint" to "Auto-starts automatically after device reboot",

        "perm_title" to "System Permissions",
        "perm_all_ok" to "All permissions granted  •  Ready",
        "perm_overlay_ok" to "Display over apps: Granted",
        "perm_overlay_no" to "Display over apps: Grant Now",
        "perm_battery_ok" to "Battery unrestricted: Enabled",
        "perm_battery_no" to "Battery unrestricted: Disable Limit",
        "perm_notif" to "Grant Notification Permission",

        "stats_title" to "Statistics & Streak",
        "streak_label" to "STREAK",
        "streak_days" to "%d days",
        "streak_done" to "Best: %d  •  Completed today",
        "streak_wait" to "Best: %d  •  Pending today",
        "today_label" to "LEARNED TODAY",
        "today_words" to "%d / %d",
        "today_accuracy" to "Correct: %d  •  Accuracy: %d%%",
        "today_coverage" to "Daily coverage: %d%% (%d / %d unique words)",
        "mastered_info" to "Mastered (≥3 correct): %d / %d  •  Wrong today: %d",
        "week_chart_title" to "Last 7 Days Activity",

        "words_summary" to "Total: %d  •  Active batch: %d–%d (%d)",
        "next_batch" to "Switch to Next Daily Batch",
        "import_title" to "Import Words from File",
        "import_hint" to "Supported: TXT, CSV, PDF, DOC, DOCX, XLS, XLSX.\nFormat: word - translation  or a 2-column table.",
        "import_btn" to "Choose File (PDF / Word / Excel / TXT)",
        "manual_title" to "Add Word Manually",
        "hint_word" to "Target language word",
        "hint_trans" to "Translation (use / for synonyms)",
        "add_word_btn" to "Add Word",
        "add_samples_btn" to "Add 10 Sample Words",
        "clear_words_btn" to "Clear All Words",
        "search_hint" to "Search vocabulary...",
        "words_list_title" to "Vocabulary List (%d)",
        "words_empty" to "No words yet. Import a file or add words manually.",
        "word_stats_fmt" to "✓ %d   ✕ %d",
        "delete_word_title" to "Delete Word",
        "delete_word_msg" to "Delete '%s' from your list?",

        "set_quiz_title" to "Quiz & Daily Limit",
        "set_daily_limit_lbl" to "Daily word pool limit",
        "set_per_unlock_lbl" to "Words asked per unlock (1–20)",
        "set_direction_lbl" to "Quiz Direction",
        "dir_foreign_native" to "Foreign → Native",
        "dir_native_foreign" to "Native → Foreign",
        "dir_mixed" to "Mixed (Both Directions)",

        "set_active_timer_title" to "Active Usage Timer",
        "set_active_timer_desc" to "Triggers Söz-QULF periodically even while you are actively using your phone (0 = off, 1–60 min).",
        "set_active_timer_status_off" to "Status: Disabled",
        "set_active_timer_status_on" to "Status: Triggers every %d min",
        "set_active_timer_hint" to "Minutes (0–60)",

        "set_limits_title" to "Hint & Emergency Limits",
        "set_hint_limit_status" to "Hint daily limit (today): %d / %d  •  left: %d",
        "set_hint_limit_hint" to "Daily hint limit (5–60)",
        "set_emergency_status_off" to "Emergency zipper: disabled (0)",
        "set_emergency_status_on" to "Emergency zipper (today): %d / %d  •  left: %d",
        "set_emergency_hint" to "Daily emergency unlock limit (0–50)",
        "save_settings_btn" to "Save Settings",

        "set_tts_title" to "Pronunciation (TTS)",
        "tts_lang_btn" to "Speech Language: %s",
        "tts_lang_dialog" to "Select Speech Language",
        "auto_speak_on" to "Auto-Speak: ON",
        "auto_speak_off" to "Auto-Speak: OFF",
        "tts_offline_btn" to "Configure Offline Voice Packs",

        "set_security_title" to "App Access Password",
        "pass_status_on" to "Password Lock: ENABLED",
        "pass_status_off" to "Password Lock: NOT SET",
        "pass_create_btn" to "Create New Password",
        "pass_change_btn" to "Change Password",
        "pass_remove_btn" to "Remove Password",

        "set_app_lang_title" to "App Interface Language",

        "gate_title" to "App Locked",
        "gate_subtitle" to "Enter your password to continue",
        "gate_hint" to "Enter password...",
        "gate_unlock_btn" to "Unlock",
        "gate_wrong" to "Incorrect password!",
        "dlg_old_pass" to "Current password",
        "dlg_new_pass" to "New password (min 4 chars)",
        "dlg_confirm_pass" to "Confirm new password",
        "dlg_save" to "Save",
        "dlg_cancel" to "Cancel",
        "dlg_yes_delete" to "Yes, Delete",
        "dlg_confirm_title" to "Confirmation",
        "dlg_clear_msg" to "Delete all words? (Streak and history will be kept)",
        "pass_short_err" to "Password must be at least 4 characters",
        "pass_mismatch_err" to "Passwords do not match",
        "pass_old_wrong" to "Current password is incorrect",
        "pass_saved" to "Password set successfully",
        "pass_removed" to "Password lock removed",

        "lock_subtitle_normal" to "Type the translation to unlock your phone",
        "lock_subtitle_timer" to "Active timer: translate words to continue",
        "lock_mini_stats" to "Streak: %d d  •  Today: %d / %d",
        "lock_dir_badge_f2n" to "Foreign → Native",
        "lock_dir_badge_n2f" to "Native → Foreign",
        "lock_speak_btn" to "Listen",
        "lock_input_hint" to "Type translation...",
        "lock_check_btn" to "Check Answer",
        "lock_wrong" to "Incorrect! Try again.",
        "lock_hint_btn" to "Forgot (10s)  •  %d/%d",
        "lock_hint_exhausted" to "Daily hint limit reached (0/%d)",
        "lock_hint_wait" to "Wait... %d sec",
        "lock_hint_answer" to "Correct answer: %s (5 sec)",
        "lock_hint_type" to "Now type it from memory",
        "lock_done_toast" to "Well done! Streak: %d days",

        "zipper_label" to "EMERGENCY",
        "zipper_sub" to "Pull down to unlock",
        "zipper_opening" to "Unlocking...",
        "zipper_exhausted" to "LIMIT REACHED",
        "zipper_used_toast" to "Emergency unlock used. Remaining: %d / %d",
        "zipper_none_toast" to "Daily emergency limit reached!",

        "notif_title" to "Söz-QULF Active",
        "notif_text" to "%d words  •  Timer: %s  •  Streak: %d d",
        "toast_need_overlay" to "Please grant 'Display over other apps' permission first!",
        "toast_need_words" to "Please add some words first!",
        "toast_lock_on" to "Söz-QULF enabled!",
        "toast_lock_off" to "Söz-QULF disabled",
        "toast_saved" to "Settings saved",
        "toast_batch_next" to "Next daily batch activated",
        "toast_fill_both" to "Please fill in both fields",
        "toast_word_added" to "Word added",
        "toast_word_exists" to "This word already exists",
        "toast_samples_added" to "Added %d sample words",
        "toast_cleared" to "Vocabulary cleared",
        "toast_import_loading" to "Reading file...",
        "toast_import_ok" to "Imported %d new words from file!",
        "toast_import_empty" to "No word pairs found (format: word - translation)",
        "toast_import_err" to "Failed to read file: %s",
        "toast_tts_missing" to "Voice pack not installed on device (%s)"
    )
}
