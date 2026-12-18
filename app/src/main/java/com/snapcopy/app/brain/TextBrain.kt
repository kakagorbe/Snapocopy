package com.snapcopy.app.brain

// مغز تشخیص اسنپ‌کپی: از متن خوانده‌شدهٔ اسکرین‌شات، شماره کارت، شبا و موبایل را پیدا می‌کند.
object TextBrain {

    data class Found(
        val kind: String,
        val value: String,
        val display: String,
        val detail: String
    ) {
        // متنی که واقعاً کپی می‌شود؛ مقدار داخلی رسید و چت کپی نمی‌شود.
        val copyText: String
            get() = when (kind) {
                "رسید بانکی" -> display
                "چت" -> if (detail.isNotEmpty()) detail + "\n" + display else display
                else -> value
            }
    }

    // فهرست کامل پیش‌شمارهٔ کارت بانک‌ها و مؤسسه‌های ایرانی.
    private val bankNames = mapOf(
        "207177" to "بانک توسعه صادرات",
        "502229" to "بانک پاسارگاد",
        "502806" to "بانک شهر",
        "502908" to "بانک توسعه تعاون",
        "502910" to "بانک کارآفرین",
        "502938" to "بانک دی",
        "504172" to "بانک رسالت",
        "504599" to "بانک قوامین",
        "504706" to "بانک شهر",
        "505416" to "بانک گردشگری",
        "505426" to "بانک گردشگری",
        "505785" to "بانک ایران زمین",
        "505801" to "مؤسسه اعتباری کوثر",
        "585947" to "بانک خاورمیانه",
        "585983" to "بانک تجارت",
        "589210" to "بانک سپه",
        "589463" to "بانک رفاه",
        "603769" to "بانک صادرات",
        "603770" to "بانک کشاورزی",
        "603799" to "بانک ملی",
        "606256" to "مؤسسه اعتباری ملل",
        "606373" to "قرض‌الحسنه مهر ایران",
        "610433" to "بانک ملت",
        "621986" to "بانک سامان",
        "622106" to "بانک پارسیان",
        "627353" to "بانک تجارت",
        "627381" to "بانک انصار",
        "627412" to "بانک اقتصاد نوین",
        "627488" to "بانک کارآفرین",
        "627648" to "بانک توسعه صادرات",
        "627760" to "پست بانک",
        "627884" to "بانک پارسیان",
        "627961" to "بانک صنعت و معدن",
        "628023" to "بانک مسکن",
        "628157" to "مؤسسه اعتباری توسعه",
        "636214" to "بانک آینده",
        "636949" to "بانک حکمت ایرانیان",
        "639194" to "بانک پارسیان",
        "639217" to "بانک کشاورزی",
        "639346" to "بانک سینا",
        "639347" to "بانک پاسارگاد",
        "639370" to "بانک مهر اقتصاد",
        "639599" to "بانک قوامین",
        "639607" to "بانک سرمایه",
        "991975" to "بانک ملت"
    )


    // کد بانک داخل شماره شبا؛ سه رقم بعد از دو رقم کنترلی.
    private val shabaBankNames = mapOf(
        "010" to "بانک مرکزی",
        "011" to "بانک صنعت و معدن",
        "012" to "بانک ملت",
        "013" to "بانک رفاه",
        "014" to "بانک مسکن",
        "015" to "بانک سپه",
        "016" to "بانک کشاورزی",
        "017" to "بانک ملی",
        "018" to "بانک تجارت",
        "019" to "بانک صادرات",
        "020" to "بانک توسعه صادرات",
        "021" to "پست بانک",
        "022" to "بانک توسعه تعاون",
        "051" to "بانک توسعه تعاون",
        "053" to "بانک کارآفرین",
        "054" to "بانک پارسیان",
        "055" to "بانک اقتصاد نوین",
        "056" to "بانک سامان",
        "057" to "بانک پاسارگاد",
        "058" to "بانک سرمایه",
        "059" to "بانک سینا",
        "060" to "قرض‌الحسنه مهر ایران",
        "061" to "بانک شهر",
        "062" to "بانک آینده",
        "063" to "بانک انصار",
        "064" to "بانک گردشگری",
        "065" to "بانک حکمت ایرانیان",
        "066" to "بانک دی",
        "069" to "بانک ایران زمین",
        "070" to "بانک رسالت",
        "073" to "بانک قوامین",
        "075" to "مؤسسه اعتباری ملل",
        "078" to "بانک خاورمیانه",
        "079" to "مؤسسه اعتباری کوثر",
        "080" to "مؤسسه اعتباری نور"
    )

    fun analyze(rawText: String): Found? = analyzeAll(rawText).firstOrNull()

    // همهٔ شماره‌های یک اسکرین‌شات برگردانده می‌شوند، نه فقط اولی؛
    // شمارهٔ تکراری در همان عکس فقط یک بار می‌آید.
    fun analyzeAll(rawText: String): List<Found> {
        val normalized = fixOcrConfusions(normalizeDigits(rawText))
        val compact = normalized.replace(Regex("(?<=\\d)[\\s\\-](?=\\d)"), "")
        val results = linkedMapOf<String, Found>()
        val cards = findCards(normalized)
        for (found in cards) {
            val reversed = found.value.reversed()
            val isReverseOfKnown = cards.any {
                it.value == reversed && bankNames.containsKey(it.value.substring(0, 6))
            }
            if (!isReverseOfKnown) results.putIfAbsent(found.value, found)
        }
        val shabas = findShabas(compact)
        for (found in shabas) results.putIfAbsent(found.value, found)
        for (found in findMobiles(compact)) results.putIfAbsent(found.value, found)
        // رشته‌ای که کارت یا شبا داخلش چسبیده، کد رهگیری نیست؛
        // مثل ساعت پیام چسبیده به شماره کارت.
        val knownDigits = results.values.map { it.value.removePrefix("IR") }
        for (found in findTracking(normalized)) {
            val glued = knownDigits.any { digits ->
                digits.length >= 11 && found.value.contains(digits)
            }
            if (!glued) results.putIfAbsent(found.value, found)
        }
        for (line in normalized.lines()) {
            // کد پیگیری داخل رسید بانکی، رکورد جدا نیست؛ فقط کد تنها ثبت می‌شود.
            if ((line.contains("پیگیری") || line.contains("رهگیری")) &&
                !line.contains("پرداخت") && !line.contains("رسید") &&
                !line.contains("مبلغ") && !line.contains("بانک") &&
                !line.contains("انتقال")) {
                for (match in Regex("(?<!\\d)\\d{8,12}(?!\\d)").findAll(line)) {
                    results.putIfAbsent(match.value, Found(
                        kind = "کد رهگیری",
                        value = match.value,
                        display = match.value,
                        detail = "کد پیگیری"
                    ))
                }
            }
        }
        return results.values.toList()
    }

    private fun findCards(text: String): List<Found> {
        // عددها گاهی با فاصله، خط تیره یا نویسه‌های پنهان خوانده می‌شوند.
        // خط جدید جداکننده است تا دو شمارهٔ پشت سر هم به هم نچسبند.
        val regex = Regex("[0-9](?:[ \\-\\u200c\\u200e\\u200f\\ufeff]*[0-9]){12,}")
        val found = linkedMapOf<String, Found>()
        for (match in regex.findAll(text)) {
            val sequence = match.value.filter { it.isDigit() }
            if (sequence.length == 16 && bankNames.containsKey(sequence.substring(0, 6)) && isValidCard(sequence)) {
                found.putIfAbsent(sequence, cardFound(sequence))
            } else if (sequence.length > 16) {
                // اگر مبلغ یا عدد دیگری در همان خط به کارت چسبیده باشد،
                // پنجره‌های شانزده‌رقمی با پیش‌شمارهٔ شناخته‌شدهٔ بانک بررسی می‌شوند.
                for (start in 0..sequence.length - 16) {
                    val number = sequence.substring(start, start + 16)
                    if (bankNames.containsKey(number.substring(0, 6)) && isValidCard(number)) {
                        found.putIfAbsent(number, cardFound(number))
                    }
                }
            }
        }
        return found.values.toList()
    }

    private fun cardFound(number: String): Found {
        val bank = bankNames[number.substring(0, 6)] ?: "کارت بانکی"
        return Found(
            kind = "شماره کارت",
            value = number,
            display = groupCard(number),
            detail = bank
        )
    }

    private fun findShabas(text: String): List<Found> {
        // شبا گاهی با فاصله نوشته می‌شود و خواندن متن گاهی IR را 1R می‌خواند.
        val cleaned = text.replace(Regex("(?i)(IR|1R)[\\s\\-]"), "IR")
        val regex = Regex("(?i)(?:IR|1R)\\d{24}")
        val withIr = regex.findAll(cleaned).map { match ->
            val value = "IR" + match.value.substring(2)
            Found(
                kind = "شماره شبا",
                value = value,
                display = value.chunked(4).joinToString(" "),
                detail = shabaBankNames[value.substring(4, 7)] ?: "حساب بانکی"
            )
        }.toList()
        val withoutIr = Regex("(?<!\\d)\\d{24}(?!\\d)").findAll(cleaned)
            .filter { shabaBankNames.containsKey(it.value.substring(2, 5)) }
            .map { match ->
                val value = "IR" + match.value
                Found(
                    kind = "شماره شبا",
                    value = value,
                    display = value.chunked(4).joinToString(" "),
                    detail = shabaBankNames[value.substring(4, 7)] ?: "حساب بانکی"
                )
            }.toList()
        return (withIr + withoutIr).distinctBy { it.value }
    }


    // کد رهگیری پستی و مرسوله: رشتهٔ بلند عددی که کارت و موبایل نیست.
    private fun findTracking(text: String): List<Found> {
        val regex = Regex("(?<!\\d)\\d{20,24}(?!\\d)")
        return regex.findAll(text)
            // عددهای جدول و پازل به هم می‌چسبند و رشتهٔ بلندی از چند رقم کوچک
            // تکراری می‌سازند؛ کد رهگیری واقعی چنین الگویی ندارد.
            .filter { match ->
                val digits = match.value.toSet()
                !(digits.size <= 4 && digits.all { it <= '5' })
            }
            .map { match ->
            val number = match.value
            Found(
                kind = "کد رهگیری",
                value = number,
                display = number.chunked(4).joinToString(" "),
                detail = "کد رهگیری پستی"
            )
        }.distinctBy { it.value }.toList()
    }

    private fun findMobiles(text: String): List<Found> {
        // موبایل با ۰۹، با +98 یا با 0098 نوشته می‌شود؛ همه به شکل 09 درمی‌آیند.
        val regex = Regex("(?<!\\d)(?:\\+98|0098|98|0)?(9\\d{9})(?!\\d)")
        return regex.findAll(text).map { match ->
            val value = "0" + match.groupValues[1]
            Found(
                kind = "شماره موبایل",
                value = value,
                display = value,
                detail = "تماس و پیام"
            )
        }.distinctBy { it.value }.toList()
    }

    private fun groupCard(number: String): String =
        number.chunked(4).joinToString(" ")

    // بررسی درستی شماره کارت با الگوریتم لان؛ جلوی تشخیص اشتباه عددهای شانزده‌رقمی را می‌گیرد.
    private fun isValidCard(number: String): Boolean {
        var sum = 0
        var double = false
        for (i in number.length - 1 downTo 0) {
            var digit = number[i] - '0'
            if (double) {
                digit *= 2
                if (digit > 9) digit -= 9
            }
            sum += digit
            double = !double
        }
        return sum % 10 == 0
    }

    // حرف‌هایی که خواندن متن گاهی جای عدد می‌خواند، وقتی کنار عدد باشند اصلاح می‌شوند.
    private fun fixOcrConfusions(text: String): String {
        val builder = StringBuilder(text.length)
        for (index in text.indices) {
            val char = text[index]
            val nearDigit = (index > 0 && text[index - 1].isDigit()) ||
                (index < text.length - 1 && text[index + 1].isDigit())
            builder.append(
                if (nearDigit) {
                    when (char) {
                        'O', 'o', 'Q' -> '0'
                        'l', 'I', '|' -> '1'
                        'S' -> '5'
                        'B' -> '8'
                        'Z' -> '2'
                        else -> char
                    }
                } else {
                    char
                }
            )
        }
        return builder.toString()
    }

    // در مبلغ رسید، خواندن متن گاهی صفر را o و ۹ را Q و ۴ را A می‌خواند؛
    // فقط داخل خوشهٔ عددیِ دارای رقم و جداکننده اصلاح می‌شود.
    private fun fixAmountOcr(line: String): String =
        Regex("[0-9۰-۹oOQlIAB,٬،.]{5,}").replace(line) { match ->
            val cluster = match.value
            if (cluster.any { it.isDigit() || it in '۰'..'۹' } &&
                cluster.any { it == ',' || it == '٬' || it == '،' }) {
                cluster.map { ch ->
                    when (ch) {
                        'o', 'O' -> '0'
                        'Q' -> '9'
                        'l', 'I' -> '1'
                        'A' -> '4'
                        'B' -> '8'
                        else -> ch
                    }
                }.joinToString("")
            } else {
                cluster
            }
        }

    private fun normalizeDigits(text: String): String {
        val builder = StringBuilder(text.length)
        for (char in text) {
            builder.append(
                when (char) {
                    in '۰'..'۹' -> '0' + (char - '۰')
                    in '٠'..'٩' -> '0' + (char - '٠')
                    else -> char
                }
            )
        }
        return builder.toString()
    }

    // موتور فارسی حروف را گاهی به شکل عربی می‌نویسد و عددها را هم عربی؛
    // قبل از تشخیص به شکل فارسی برگردانده می‌شوند تا کلمه‌های کلیدی، اسم بانک
    // و مبلغ پیدا شوند و اسم چت با خواندن قبلی یکی حساب شود، نه تکراری تازه.
    private fun normalizePersianLetters(text: String): String =
        text.replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('ى', 'ی')
            .map { ch -> if (ch in '٠'..'٩') '۰' + (ch - '٠') else ch }
            .joinToString("")

    // واژه‌های رایج پیام‌های کوتاه فارسی. این فهرست برای جدا کردن کلمه‌هایی
    // است که خواندن متن بدون فاصله به هم چسبانده؛ به جمله یا پایان خاصی
    // وابسته نیست و کنار واژه‌های جداگانهٔ خود اسکرین‌شات استفاده می‌شود.
    private val commonPersianWords = setOf(
        "من", "تو", "او", "ما", "شما", "اونا", "آنها", "این", "اون", "همین",
        "همون", "هر", "همه", "هیچ", "کسی", "چیزی", "خود", "خودم", "خودت",
        "خودش", "خودمون", "خودتون", "خودشون", "چی", "چرا", "کجا", "کی",
        "کدوم", "چطور", "چطوری", "چقدر", "چیکار", "کجایی", "سلام", "خداحافظ", "مرسی",
        "ممنون", "ببخشید", "لطفا", "لطفاً", "باشه", "حله", "آره", "نه", "آها",
        "وای", "آخ", "اوه", "ای", "ایی", "اییی", "ههه", "خخخ", "الان", "الآن",
        "امروز", "فردا", "دیروز", "امشب", "صبح", "ظهر", "عصر", "شب", "دیر",
        "زود", "حالا", "بعد", "قبل", "همیشه", "گاهی", "خوب", "بد", "خوشحال",
        "ناراحت", "خسته", "دل", "دلتنگ", "عزیز", "جون", "جان", "دوست", "رفیق",
        "مهربان", "قشنگ", "زیبا", "بزرگ", "کوچیک", "کوچک", "جدید", "قدیمی",
        "درست", "غلط", "آماده", "منتظر", "مواظب", "مراقب", "تنها", "باهم",
        "جدا", "نزدیک", "دور", "بالا", "پایین", "خونه", "خانه", "مدرسه",
        "دانشگاه", "کار", "کلاس", "گوشی", "صفحه", "پیام", "عکس", "فیلم",
        "غذا", "آب", "چای", "قهوه", "پول", "بانک", "کارت", "رسید", "گروه",
        "چت", "اسم", "شماره", "آدرس", "ساعت", "دقیقه", "روز", "هفته", "ماه",
        "سال", "هوا", "بارون", "برف", "گرما", "سرما", "بخیر", "نباشی",
        "قربون", "فدات", "فدای", "تنگ", "شده", "شدی", "هستم", "هستی", "هست",
        "هستیم", "هستید", "هستن", "بودم", "بودی", "بود", "شدم", "شد",
        "شدیم", "شدن", "دارم", "داری", "داره", "داریم", "دارید", "دارن",
        "داشتم", "می‌خوام", "می‌خوای", "می‌خواد", "می‌خوایم", "نمی‌خوام",
        "نمی‌خوای", "نمی‌خواد", "می‌تونم", "می‌تونی", "می‌تونه", "نمی‌تونم",
        "می‌کنم", "می‌کنی", "می‌کنه", "نمی‌کنم", "می‌رم", "می‌ری", "می‌ره",
        "نمی‌رم", "میام", "میای", "میاد", "نمیام", "می‌شه", "نمی‌شه",
        "می‌گم", "می‌گی", "می‌گه", "بگو", "بگم", "برم", "بری", "بره", "بیا",
        "بیام", "بیای", "ببین", "ببینم", "ببینی", "ببینه", "دیدم", "دیدی",
        "دید", "اومدم", "اومدی", "اومد", "اومدیم", "رفتم", "رفتی", "رفت",
        "رفتیم", "خوردم", "خوردی", "خورد", "خوابم", "خوابیدی", "خوابید",
        "بیدارم", "بیداری", "باشی", "باشم", "باش", "بشه", "بشم", "بگیر",
        "بگیرم", "بگیرید", "بگیره", "می‌گیرم", "می‌گیری", "می‌گیره",
        "گرفتم", "گرفتی", "گرفت", "دیگه", "بده", "بدم", "دادم", "بزن", "بزنم", "زدم",
        "بفرست", "فرستادم", "بخون", "خوندم", "بنویس", "نوشتم", "بتونم",
        "بتونی", "بتونه", "حرف", "صحبت", "اسکرین‌شات", "صفحات", "اسکرولی", "برات", "برام",
        "بهت", "بهش", "ازت", "ازش", "باهات", "باهام", "کردم", "کردی", "کرد",
        "کردیم", "می‌بینمت", "می‌بینم", "می‌بینی", "می‌بینه"
    )

    private val commonPersianByPlain =
        commonPersianWords.associateBy { it.replace("\u200c", "") }

    // صورت شناخته‌شدهٔ یک واژه: خودش در فهرست رایج باشد، یا با پیشوند
    // می/نمی و پسوندهای صرفی از واژهٔ رایج ساخته شده باشد.
    private fun knownPersianForm(plain: String): String? {
        commonPersianByPlain[plain]?.let { return it }
        for (prefix in listOf("نمی", "می")) {
            if (plain.startsWith(prefix) && plain.length > prefix.length + 1) {
                commonPersianByPlain[plain.substring(prefix.length)]?.let {
                    return prefix + "\u200c" + it
                }
            }
        }
        val suffixes = listOf(
            "هایی", "های", "ترین", "مان", "تان", "شان", "مون", "تون",
            "شون", "ایم", "اید", "اند", "ید", "یم", "ند", "ها", "تر",
            "ام", "ای", "است", "م", "ت", "ش", "ی"
        )
        for (suffix in suffixes) {
            if (plain.endsWith(suffix) && plain.length > suffix.length + 1) {
                val stem = plain.dropLast(suffix.length)
                if (commonPersianByPlain.containsKey(stem)) return plain
            }
        }
        return null
    }

    // سرکش «گ» در خواندن متن گاهی گم می‌شود و «بگیرید» می‌شود «بکیرید».
    // از روی یک خواندن تنها نمی‌شود فهمید کاربر خودش «ک» نوشته یا سرکش
    // گم شده است؛ پس اصلاح فقط وقتی انجام می‌شود که خواندن دیگری از همان
    // اسکرین‌شات همان واژه را با «گ» دیده باشد. اگر همهٔ خواندن‌ها «ک»
    // گفته باشند، متن کاربر همان‌طور که نوشته دست نمی‌خورد، حتی اگر
    // صورت درستش واژهٔ شناخته‌شده‌ای باشد. جهت برعکس هم اصلاح نمی‌شود:
    // «گ» اضافه‌شده به‌جای «ک» می‌تواند اشتباه خود کاربر باشد.
    private fun fixGafKafToken(
        token: String,
        contextWords: Map<String, String>,
        contextLines: List<String>
    ): String {
        val plain = token.replace("\u200c", "")
        if (plain.length < 3) return token
        if (knownPersianForm(plain) != null) return token
        val candidates = mutableMapOf<String, String>()
        for (index in plain.indices) {
            if (plain[index] != 'ک') continue
            val variant = plain.substring(0, index) + 'گ' +
                plain.substring(index + 1)
            val form = knownPersianForm(variant)
                ?: contextWords[variant]?.takeIf { variant != plain }
            if (form != null) candidates[variant] = form
        }
        if (candidates.size != 1) return token
        val (variant, form) = candidates.entries.single()
        // شاهد اصلاح: صورت «گ»دار در خواندن دیگری آمده باشد و صورت
        // «ک»دار فقط در همین یک خواندن دیده شده باشد. اگر «ک» در دو
        // خواندن یا بیشتر آمده، یعنی روی صفحه واقعاً «ک» نوشته شده و
        // صورت «گ»دارِ جای دیگری از صفحه، واژهٔ دیگری است.
        val wordSplit = Regex(
            "[^\\u0621-\\u064A\\u066E-\\u06D3\\u06FA-\\u06FC\\u06FF\\u200c]+"
        )
        var variantLines = 0
        var originalLines = 0
        for (line in contextLines) {
            val words = line.split(wordSplit)
                .map { it.replace("\u200c", "") }
            if (variant in words) variantLines++
            if (plain in words) originalLines++
        }
        return if (variantLines > 0 && originalLines < 2) form else token
    }

    // پیام کوتاه گاهی با فاصلهٔ گمشده خوانده می‌شود. هر نشانهٔ فارسی فقط
    // وقتی جدا می‌شود که همهٔ بخش‌هایش واژهٔ رایج، صورت صرفی شناخته‌شده،
    // یا واژه‌ای باشد که در بخش دیگری از همان اسکرین‌شات جدا آمده است.
    // کلمهٔ درستِ تنها، حتی اگر از ریشه و پسوند ساخته شده باشد، شکسته نمی‌شود.
    private fun fixShortMessageSpacing(
        message: String,
        contextLines: List<String>
    ): String {
        val contextWords = mutableMapOf<String, String>()
        for (line in contextLines) {
            for (word in line.split(Regex("[^\\u0621-\\u064A\\u066E-\\u06D3\\u06FA-\\u06FC\\u06FF\\u200c]+"))) {
                val plain = word.replace("\u200c", "")
                if (plain.length in 3..16) {
                    contextWords.putIfAbsent(plain, word)
                }
            }
        }
        return message.split(Regex("\\s+")).joinToString(" ") { token ->
            val match = Regex(
                "^([^\\u0600-\\u06FF]*)" +
                    "([\\u0621-\\u064A\\u066E-\\u06D3\\u06FA-\\u06FC\\u06FF\\u200c]+)" +
                    "([^\\u0621-\\u064A\\u066E-\\u06D3\\u06FA-\\u06FC\\u06FF]*)$"
            ).matchEntire(token)
            if (match == null) {
                token
            } else {
                // اصلاح گ/ک برای پیام بلند هم انجام می‌شود، ولی جدا کردن
                // کلمه‌های چسبیده فقط برای پیام کوتاه می‌ماند.
                val corrected = fixGafKafToken(
                    match.groupValues[2], contextWords, contextLines
                )
                val fixed = if (message.length > 48) {
                    corrected
                } else {
                    segmentGluedPersianToken(corrected, contextWords)
                }
                match.groupValues[1] + fixed + match.groupValues[3]
            }
        }
    }

    private fun segmentGluedPersianToken(
        token: String,
        contextWords: Map<String, String>
    ): String {
        val plain = token.replace("\u200c", "")
        if (plain.length < 5) return token

        fun candidateForm(
            part: String,
            allowContext: Boolean = true
        ): Pair<String, Double>? {
            commonPersianByPlain[part]?.let { return it to 5.0 }
            if (allowContext) {
                contextWords[part]?.let { return it to 6.0 }
            }
            if (Regex("^(.)\\1{2,}ی?$").matches(part)) return part to 4.0
            for (prefix in listOf("نمی", "می")) {
                if (part.startsWith(prefix) && part.length > prefix.length + 1) {
                    val rest = part.substring(prefix.length)
                    commonPersianByPlain[rest]?.let {
                        return (prefix + "\u200c" + it) to 4.0
                    }
                }
            }
            val suffixes = listOf(
                "هایی", "های", "ترین", "مان", "تان", "شان", "مون", "تون",
                "شون", "ایم", "اید", "اند", "ید", "یم", "ند", "ها", "تر", "ام", "ای", "است",
                "م", "ت", "ش", "ی"
            )
            for (suffix in suffixes) {
                if (part.endsWith(suffix) && part.length > suffix.length + 1) {
                    val stem = part.dropLast(suffix.length)
                    if (commonPersianByPlain.containsKey(stem) ||
                        (allowContext && contextWords.containsKey(stem))
                    ) {
                        return part to 3.0
                    }
                }
            }
            return null
        }

        // صورت کاملِ شناخته‌شده یک کلمه است؛ مثل «خوشحالم» یا «مهربان».
        // نیم‌فاصلهٔ صورت رایج برگردانده می‌شود، مثل «می‌کنی».
        commonPersianByPlain[plain]?.let { return it }
        if (candidateForm(plain, allowContext = false) != null) return token

        val length = plain.length
        val best = DoubleArray(length + 1) { Double.NEGATIVE_INFINITY }
        val previous = IntArray(length + 1) { -1 }
        val chosen = arrayOfNulls<String>(length + 1)
        val partCount = IntArray(length + 1)
        best[0] = 0.0
        for (start in 0 until length) {
            if (best[start] == Double.NEGATIVE_INFINITY) continue
            for (end in start + 1..minOf(length, start + 16)) {
                // کل نشانه یک بخش حساب نمی‌شود؛ وگرنه حضور خودش در متن
                // اسکرین‌شات جلوی جدا شدنش را می‌گیرد.
                if (start == 0 && end == length) continue
                val part = plain.substring(start, end)
                val form = if (part == "و" && start > 0 && end < length) {
                    "و" to 3.0
                } else if (part.length >= 2) {
                    candidateForm(part)
                } else {
                    null
                } ?: continue
                val score = best[start] + part.length * part.length.toDouble() + form.second -
                    3.0 - if (part.length == 2) 1.0 else 0.0
                if (score > best[end]) {
                    best[end] = score
                    previous[end] = start
                    chosen[end] = form.first
                    partCount[end] = partCount[start] + 1
                }
            }
        }
        if (previous[length] < 0 || partCount[length] < 2) return token
        val parts = mutableListOf<String>()
        var cursor = length
        while (cursor > 0) {
            val word = chosen[cursor] ?: return token
            parts.add(word)
            cursor = previous[cursor]
        }
        return parts.reversed().joinToString(" ")
    }

    // موتور فارسی مبلغ را راست‌به‌چپ می‌خواند: گروه‌های سه‌رقمی برعکس می‌شوند،
    // گروه تمام‌صفر گاهی «۰» یا «۵» یا خالی می‌شود و صفر پایانی گروه گاهی «۵».
    // این بازسازی عمومی است و به نمونهٔ خاصی وابسته نیست.
    // مبلغی که در خواندن‌های دیگر (خارج از موتور فارسی) عیناً آمده باشد،
    // برای حل ابهام صفر و پنج واقعی به کار می‌رود.
    private fun amountCorroborated(
        digits: String,
        lines: List<String>,
        start: Int,
        end: Int
    ): Boolean =
        lines.withIndex().any { (index, line) ->
            (index <= start || index >= end) &&
                Regex("[0-9][0-9,\\s]*[0-9]")
                    .findAll(normalizeDigits(line))
                    .any { match -> match.value.filter { it.isDigit() } == digits }
        }

    private fun reconstructPaddleAmount(lines: List<String>, start: Int, end: Int): String? {
        if (start < 0 || end <= start) return null
        val excluded = listOf(
            "پیگیری", "مرجع", "تاریخ", "ساعت", "کارت", "موجودی", "مانده",
            "کارمزد", "سند", "رمز", "رهگیری", "سفارش"
        )
        var bestScore = -1
        var bestDigits: String? = null
        for (index in start + 1 until end) {
            val line = lines[index]
            val previous = lines.getOrNull(index - 1) ?: ""
            val next = lines.getOrNull(index + 1) ?: ""
            val nearUnit = listOf("تومان", "تومن", "توان", "توم", "توا", "ریال")
                .any { line.contains(it) }
            val nearAmountLabel = line.contains("مبلغ") ||
                previous.contains("مبلغ") || next.contains("مبلغ")
            if (!nearUnit && !nearAmountLabel) continue
            // موجودی، مانده و کارمزد مبلغ رسید نیستند، حتی اگر برچسبشان خط قبل باشد.
            if (excluded.any { line.contains(it) }) continue
            // بزرگ‌ترین خوشهٔ جداکننده‌دار خط مبلغ است، نه اولین عدد خط.
            val token = Regex("[0-9۰-۹,٬،]+").findAll(line)
                .map { it.value }
                .filter { candidate ->
                    candidate.any { it == ',' || it == '٬' || it == '،' }
                }
                .maxByOrNull { candidate ->
                    candidate.count { it.isDigit() || it in '۰'..'۹' }
                } ?: continue
            val groups = normalizeDigits(token).split(',', '٬', '،')
            if (groups.size !in 2..4) continue
            val reversed = groups.reversed()
            if (reversed.first().isEmpty() || reversed.first() == "0" ||
                reversed.first().length > 3) continue
            val rawParts = mutableListOf<String>()
            val roundedParts = mutableListOf<String>()
            var valid = true
            for ((position, group) in reversed.withIndex()) {
                if (position == 0) {
                    rawParts.add(group)
                    roundedParts.add(
                        if (group.length == 3 && group.endsWith("5")) {
                            group.dropLast(1) + "0"
                        } else group
                    )
                } else if (group in listOf("", "0", "5", "00", "000")) {
                    rawParts.add("000")
                    roundedParts.add("000")
                } else if (group.length <= 3) {
                    val padded = group.padStart(3, '0')
                    rawParts.add(padded)
                    // فقط گروه سه‌رقمیِ تمام‌شده به پنج مبهم است؛
                    // گروه کوتاه مثل «۲۵» پنج واقعی دارد و نباید صفر شود.
                    roundedParts.add(
                        if (group.length == 3 && padded.endsWith("5")) {
                            padded.dropLast(1) + "0"
                        } else padded
                    )
                } else {
                    valid = false
                    break
                }
            }
            if (!valid) continue
            val rawDigits = rawParts.joinToString("").trimStart('0')
            val roundedDigits = roundedParts.joinToString("").trimStart('0')
            if (rawDigits.length !in 4..12) continue
            // اگر خواندن دیگری مبلغِ با پنج واقعی را تأیید کند، همان برنده است؛
            // وگرنه خواندن موتور فارسی از صفر پایانی به شکل پنج گرفته می‌شود.
            val digits = if (rawDigits != roundedDigits &&
                amountCorroborated(rawDigits, lines, start, end) &&
                !amountCorroborated(roundedDigits, lines, start, end)
            ) rawDigits else roundedDigits
            // عددِ بعد از برچسب موجودی/مانده/کارمزد اولویت کمی دارد،
            // ولی اگر تنها نامزد باشد هنوز می‌تواند مبلغ واقعی باشد.
            val score = (if (nearAmountLabel) 2 else 0) +
                (if (nearUnit) 1 else 0) -
                (if (listOf("موجودی", "مانده", "کارمزد")
                        .any { previous.contains(it) }) 3 else 0)
            if (score > bestScore) {
                bestScore = score
                bestDigits = digits
            }
        }
        return bestDigits
    }

    // رسید بانکی و چت از متن فارسی فهمیده می‌شود.
    fun analyzePersian(rawText: String, sourceApp: String, headerText: String = ""): List<Found> {
        val rawLines = rawText.lines()
            .map { normalizePersianLetters(it.replace(Regex("[\u200e\u200f\u202a-\u202e]"), "")).trim() }
            .filter { it.length >= 2 }
        // خط‌های قبل از این نشانه از موتور فارسی‌اند و در رأی‌گیری مبلغ وزن بیشتری دارند؛
        // وگرنه سه خواندن Tesseract با یک مبلغ غلطِ تکراری، مبلغ درست موتور فارسی را می‌برند.
        val paddleStart = rawLines.indexOfFirst { it == "[[موتور فارسی]]" }
        val paddleEnd = rawLines.indexOfFirst { it == "[[/موتور فارسی]]" }
        val lines = rawLines.filter {
            it != "[[موتور فارسی]]" && it != "[[/موتور فارسی]]"
        }
        if (lines.isEmpty()) return emptyList()
        val whole = lines.joinToString(" ")
        val results = mutableListOf<Found>()

        val receiptWords = listOf(
            "رسید", "مبلغ", "انتقال", "واریز", "برداشت", "تراکنش",
            "موجودی", "تومان", "ریال", "بانک", "پیگیری", "مرجع",
            "خرید", "پرداخت", "حساب", "مانده", "فروشگاه"
        )
        val receiptScore = receiptWords.count { whole.contains(it) }
        val chatApps = listOf("تلگرام", "واتساپ", "اینستاگرام", "پیامک")
        // نشانهٔ چت: عضو/آنلاین/مشترک، یا چند ساعت پیام، یا جداکنندهٔ «امروز» با ساعت پیام.
        // اسکرین‌شات از داخل مرورگر اسم برنامه ندارد، پس خود صفحه باید چت بودنش را بگوید.
        val timeLines = lines.count { line ->
            Regex("^\\D{0,3}\\d{1,2}[:：]\\d{2}\\D{0,3}$")
                .matches(normalizeDigits(line))
        }
        val chatUi = listOf("آنلاین", "عضو", "subscribers", "Broadcast", "پیام...", "پیام…", "typing", "Translate to")
            .any { whole.contains(it, ignoreCase = true) } ||
            timeLines >= 2 || (whole.contains("امروز") && timeLines >= 1)
        // چت خصوصی بدون «آنلاین/عضو» هم شناخته می‌شود: اسم کوتاه بالای صفحه،
        // چند پیام فارسی و ساعت پیام. این نشانه در تصمیم رسید دخالت نمی‌کند.
        val chatFallback = lines.any { line ->
            line.count { it in '\u0600'..'\u06FF' } >= 3 && line.length in 2..18 &&
                normalizeDigits(line).count { it.isDigit() } < 2 &&
                !line.contains("نمونه‌های") && !line.contains("بانک")
        } && lines.count { line ->
            line.length >= 12 && line.count { it in '\u0600'..'\u06FF' } >= 8
        } >= 2 && lines.any { line ->
            Regex("\\d{1,2}[:：]\\d{2}|^[0-9۰-۹]{4}$")
                .containsMatchIn(normalizeDigits(line.trim()))
        }
        // «رسید» داخل پیام چت معمولاً فعل است («به صفحه کد رسید»)، نه رسید بانکی؛
        // پس در فضای چت فقط وقتی نشانهٔ محکم است که کنار کلمه‌های خود رسید آمده باشد.
        // بیرون چت، همان کلمه به‌تنهایی هم رسید حساب می‌شود.
        val chatContext = sourceApp in chatApps || chatUi
        val receiptTitle = lines.any { line ->
            Regex("رسید(?![یمن])").containsMatchIn(line) &&
                listOf("بانکی", "پرداخت", "انتقال", "واریز", "خرید", "تراکنش")
                    .any { line.contains(it) }
        }
        val hardReceipt = receiptTitle ||
            (!chatContext && Regex("رسید(?![یمن])").containsMatchIn(whole)) ||
            (whole.contains("کارت به کارت") &&
                (!chatContext || whole.contains("مبلغ") ||
                    whole.contains("تومان") || whole.contains("ریال"))) ||
            whole.contains("مبلغ انتقال") ||
            (whole.contains("بانک") && (whole.contains("تومان") || whole.contains("ریال"))) ||
            (whole.contains("تومان") && (whole.contains("حسابت") || whole.contains("پول اومد"))) ||
            (whole.contains("فروشگاه") &&
                (whole.contains("مبلغ") || whole.contains("تومان") ||
                    (!chatContext && whole.contains("پرداخت"))))
        // چتی که فقط چند کلمه بانکی دارد رسید نیست؛ رسید واقعی نشانه محکم دارد.
        val strongReceipt = hardReceipt ||
            (whole.contains("تراکنش") && whole.contains("مبلغ")) ||
            (whole.contains("پیگیری") && whole.contains("مبلغ")) ||
            ((whole.contains("تومان") || whole.contains("ریال")) &&
                listOf("حساب", "پرداخت", "خرید", "واریز", "برداشت", "مانده", "فروشگاه")
                    .any { whole.contains(it) })
        val isReceipt = (receiptScore >= 4 || strongReceipt) &&
            !(chatUi && !hardReceipt) &&
            (sourceApp !in chatApps || hardReceipt)
        if (isReceipt) {
            val amountLines = lines.withIndex()
                .map { (index, line) -> index to fixAmountOcr(line) }
                .filter { (_, line) ->
                    !line.contains("پیگیری") && !line.contains("مرجع") &&
                        !line.contains("موجودی") && !line.contains("تاریخ") &&
                        !line.contains("سند") && !line.contains("مانده") &&
                        !line.contains("رمز") && !line.contains("رهگیری") &&
                        !line.contains("کارمزد") &&
                        !line.contains("**")
                }
            val amount = reconstructPaddleAmount(rawLines, paddleStart, paddleEnd)
                ?: amountLines
                .filter { (_, line) -> line.contains("مبلغ") }
                .flatMap { (index, line) ->
                    Regex("[0-9۰-۹][0-9۰-۹,٬،.\\s]{4,}[0-9۰-۹]").findAll(line).map { index to it.value }
                }
                .filter { (_, candidate) ->
                        val digitCount = candidate.count { ch -> ch.isDigit() || ch in '۰'..'۹' }
                        // مبلغ یا جداکننده دارد یا کوتاه است؛ رشتهٔ بلند بی‌جداکننده کد رهگیری است.
                        digitCount in 5..12 &&
                            (candidate.any { it == ',' || it == '٬' || it == '،' } || digitCount <= 8)
                    }
                .groupBy { (_, candidate) -> normalizeDigits(candidate).filter { it.isDigit() } }.values.maxWithOrNull(compareBy({ group: List<Pair<Int, String>> -> group.fold(0) { acc, pair -> acc + if (pair.first >= paddleStart && pair.first < paddleEnd - 1) 4 else 1 } }, { group: List<Pair<Int, String>> -> group.first().second.count { it.isDigit() || it in '۰'..'۹' } }))?.first()?.second
                ?: amountLines
                    .filter { (_, line) -> line.contains("تومان") || line.contains("ریال") }
                    .flatMap { (index, line) ->
                        Regex("[0-9۰-۹][0-9۰-۹,٬،.\\s]{4,}[0-9۰-۹]").findAll(line).map { index to it.value }
                    }
                    .filter { (_, candidate) ->
                        val digitCount = candidate.count { ch -> ch.isDigit() || ch in '۰'..'۹' }
                        // مبلغ یا جداکننده دارد یا کوتاه است؛ رشتهٔ بلند بی‌جداکننده کد رهگیری است.
                        digitCount in 5..12 &&
                            (candidate.any { it == ',' || it == '٬' || it == '،' } || digitCount <= 8)
                    }
                .groupBy { (_, candidate) -> normalizeDigits(candidate).filter { it.isDigit() } }.values.maxWithOrNull(compareBy({ group: List<Pair<Int, String>> -> group.fold(0) { acc, pair -> acc + if (pair.first >= paddleStart && pair.first < paddleEnd - 1) 4 else 1 } }, { group: List<Pair<Int, String>> -> group.first().second.count { it.isDigit() || it in '۰'..'۹' } }))?.first()?.second
                // اگر مبلغ فارسی خوانده نشد، مبلغ انگلیسیِ تمیز و کاملِ همان رسید
                // (مثل 2,750,000) گرفته می‌شود؛ خوشهٔ حرف‌دار حدس زده نمی‌شود.
                ?: amountLines
                    .flatMap { (_, line) ->
                        Regex("(?<![0-9A-Za-z])[0-9]{1,3}(?:,[0-9]{3})+(?![0-9])")
                            .findAll(line).map { it.value }
                    }
                    .firstOrNull { it.filter { ch -> ch.isDigit() }.length in 5..10 }
            // بانک رسید همان است که زودتر (بالای رسید) آمده؛
            // اسم بانک رسید بعدی که پایین صفحه نصفه دیده می‌شود نباید برنده شود.
            val bank = (bankNames.values + shabaBankNames.values)
                .distinct()
                .mapNotNull { name ->
                    val idx = lines.indexOfFirst { it.contains(name) }
                    if (idx >= 0) name to idx else null
                }
                .minWithOrNull(compareBy({ it.second }, { -it.first.length }))
                ?.first
                ?: (bankNames.values + shabaBankNames.values)
                    .distinct()
                    .mapNotNull { name ->
                        val bare = name.removePrefix("بانک ")
                        val idx = if (bare.length >= 3) {
                            lines.indexOfFirst { it.contains(bare) }
                        } else -1
                        if (idx >= 0) name to idx else null
                    }
                    .minWithOrNull(compareBy({ it.second }, { -it.first.length }))
                    ?.first
                ?: ""
            val unit = if (whole.contains("ریال") && !whole.contains("تومان")) "ریال" else "تومان"
            val receiptId = lines
                .filter { it.contains("پیگیری") || it.contains("مرجع") }
                .flatMap { line ->
                    Regex("[0-9۰-۹]{5,}").findAll(line).map { it.value }
                }
                .firstOrNull() ?: ""
            val amountDigits = amount?.filter { it.isDigit() || it in '۰'..'۹' }
                ?.map { ch ->
                    when (ch) {
                        in '۰'..'۹' -> '0' + (ch - '۰')
                        else -> ch
                    }
                }?.joinToString("")?.trimStart('0')
            val amountPretty = amountDigits?.takeIf { it.isNotEmpty() }?.let { digits ->
                digits.reversed().chunked(3).joinToString("٬").reversed()
                    .map { ch -> if (ch.isDigit()) '۰' + (ch - '0') else ch }
                    .joinToString("")
            }
            val display = listOfNotNull(
                amountPretty?.let { "$it $unit" },
                bank.takeIf { it.isNotEmpty() }
            ).joinToString(" · ").ifEmpty { "رسید بانکی" }
            results.add(
                Found(
                    kind = "رسید بانکی",
                    value = "receipt:" + receiptId + display.filter { it.isDigit() || it in '۰'..'۹' } + bank,
                    display = display,
                    detail = bank
                )
            )
        }

        if ((sourceApp in chatApps || chatUi || chatFallback) && !isReceipt) {
            val headerLines = headerText.lines()
                .map { normalizePersianLetters(it.replace(Regex("[\u200e\u200f\u202a-\u202e]"), "")).trim() }
                .filter { it.isNotEmpty() }
            // اول اسم از بالای صفحه؛ اگر خوانده نشد، خط قبل از «عضو/آنلاین/subscribers» اسم چت است،
            // نه اولین خط خراب ساعت و وضعیت گوشی.
            var nameLine: String? = null
            val statusIndex = lines.indexOfFirst { line ->
                line.contains("عضو") || line.contains("آنلاین") ||
                    line.contains("subscribers", ignoreCase = true)
            }
            if (headerLines.isEmpty() && statusIndex > 0) {
                for (index in statusIndex - 1 downTo 0) {
                    val candidate = lines[index]
                    if (candidate.length >= 2 &&
                        !Regex("\\d{1,2}[:：]\\d{2}").containsMatchIn(normalizeDigits(candidate)) &&
                        !candidate.contains("نمونه‌های تست")) {
                        val previous = lines.getOrNull(index - 1)
                        nameLine = if (Regex("^[A-Za-z ]{2,15}$").matches(candidate) &&
                            previous != null && Regex("^[A-Za-z ]{2,15}$").matches(previous)) {
                            previous.trim() + " | " + candidate.trim()
                        } else {
                            candidate
                        }
                        break
                    }
                }
            }
            if (nameLine == null && headerLines.isEmpty()) {
                nameLine = lines.firstOrNull { line ->
                    line.count { it in '\u0600'..'\u06FF' } >= 3 &&
                        line.length in 2..18 &&
                        normalizeDigits(line).count { it.isDigit() } < 2 &&
                        !line.contains("نمونه‌های تست") && !line.contains("بستن") &&
                        !line.contains("قبلی") && !line.contains("بعدی") &&
                        !line.contains("حالا اسکرین") && !line.contains("امروز") &&
                        !line.contains("پیام")
                }
            }
            if (nameLine == null) {
                // اولین خط بالای صفحه همیشه اسم نیست؛ خط تمیزتر و تکراری‌تر برنده می‌شود،
                // تا خواندن خرابِ ساعت و آیکون‌ها جای اسم چت را نگیرد.
                nameLine = headerLines.filter { line ->
                line.any { it in '\u0600'..'\u06FF' || it.isLetter() } &&
                    line.length in 2..40 &&
                    !line.contains("پیام") &&

                    !line.contains("Pinned", ignoreCase = true) &&
                    !line.contains("Translate", ignoreCase = true) &&
                    !line.contains("members", ignoreCase = true) &&
                    !line.contains("subscribers", ignoreCase = true) &&
                    !line.contains("Broadcast", ignoreCase = true) &&
                    !line.contains("last seen", ignoreCase = true) &&
                    !line.contains("http", ignoreCase = true) &&
                    !line.contains("Forwarded", ignoreCase = true) &&
                    !line.contains("December", ignoreCase = true) &&
                    !line.contains("October", ignoreCase = true) &&
                    !line.contains("November", ignoreCase = true) &&
                    !line.contains("January", ignoreCase = true) &&
                    !line.contains("February", ignoreCase = true) &&
                    !line.contains("t.me", ignoreCase = true) &&
                    !line.contains("CLAIM", ignoreCase = true) &&
                    !line.contains("Updating", ignoreCase = true) &&
                    !line.contains("typing", ignoreCase = true) &&
                    !line.contains("Connecting", ignoreCase = true) &&
                    !line.contains("Message", ignoreCase = true) &&
                    !Regex("\\d{1,2}[:：]\\d{2}").containsMatchIn(normalizeDigits(line)) &&
                    normalizeDigits(line).count { it.isDigit() } < 2
                }.maxByOrNull { line ->
                    var score = line.count { it.isLetter() } * 2 - line.length
                    if (normalizeDigits(line).any { it.isDigit() }) score -= 6
                    if (line.contains("،") || line.contains(",")) score -= 4
                    if (line.length in 2..25) score += 3
                    if (headerLines.any { other ->
                            other !== line &&
                                other.commonPrefixWith(line, ignoreCase = true).length >= 4
                        }) score += 6
                    score
                }
            }
            val cleanName = nameLine
                ?.replace(Regex("^[A-Z]{1,3}\\s+(?=[\u0600-\u06FF])"), "")
                ?.replace(Regex("(?<=[\u0600-\u06FF])\\s+[A-Z]{1,3}$"), "")
                ?.replace(Regex("(?i)\\bonline\\b"), "")
                ?.replace(Regex("\\s[1I|]\\s"), " | ")
                ?.replace(Regex("[\\s_\\-–—]+[0-9۰-۹]+$"), "")
                ?.replace(Regex("(?<=[A-Za-z])[0-9]+$"), "")
                ?.replace(Regex("^(.{4,}?)[oO]{2,}$"), "\$1")
                ?.replace(Regex("[\\s_\\-–—|]+$"), "")
                ?.trim { it.isWhitespace() || !it.isLetterOrDigit() }
            if (cleanName != null && cleanName.length >= 2) {
                // آخرین پیام فقط وقتی می‌آید که تمیز خوانده شده باشد؛
                // متن خراب ثبت نمی‌شود و فقط اسم چت می‌ماند.
                // پیام کوتاه فارسیِ پایین صفحه هم آخرین پیام است؛ وگرنه متن ریپلای
                // بالای آن اشتباهی به جای آخرین پیام ثبت می‌شود.
                val badWords = listOf(
                    "Message", "online", "Pinned", "last seen", "October",
                    "December", "Forwarded", "typing", "Connecting",
                    "Broadcast", "subscribers", "members",
                    "دوباره بزن تا ذخیره شود", "ثبت گزارش",
                    "نمونه‌های تست", "حالا اسکرین‌شات بگیر",
                    "Share to", "Muse has detected", "Translate", "تاخیر", "تأخیر",
                    "to English", "English to"
                )
                val uiLabels = setOf(
                    "رسید", "کارت", "چت", "رهگیری", "موبایل", "متفرقه", "همه",
                    "نگهبان", "روشن", "خاموش", "امروز", "دیروز", "آنلاین",
                    "عضو", "پیام", "آخرین شکارها", "منتظر اولین شکارم"
                )
                fun pickLast(candidates: List<String>, allowShort: Boolean): String? {
                    // ساعت پیام گاهی با رقم فارسی یا عربی به ته خط چسبیده؛
                    // مثل ساعت لاتین از ته خط پاک می‌شود تا داخل متن پیام ثبت نشود.
                    fun cleanedOf(line: String): String =
                        line.replace(Regex("^0[0-9۰-۹](?=[\u0600-\u06FF])"), "")
                            .replace(Regex("\\b\\d{1,2}:\\d{2}\\b"), "")
                            .replace(
                                Regex("[\\s✓✔]*[۰-۹٠-٩]{1,2}[:：][۰-۹٠-٩]{2}[\\s✓✔]*$"),
                                ""
                            )
                            .trim { it.isWhitespace() || it in ".|©\"“”" }

                    // خطی که تهش ساعت دارد، خط آخر حباب قبلی است؛
                    // جمع‌کردن پیام آخر نباید از آن رد شود و پیام قبلی را ببلعد.
                    fun endsWithTimestamp(line: String): Boolean =
                        Regex("[0-9۰-۹٠-٩]{1,2}[:：][0-9۰-۹٠-٩]{2}[\\s✓✔]*$")
                            .containsMatchIn(line.trim())

                    // جداکنندهٔ پیام‌های خوانده‌نشده با نیم‌فاصله یا فاصلهٔ معمولی؛
                    // هر دو شکل مرزند و خودشان جزو پیام آخر نیستند.
                    fun isUnreadDivider(cleaned: String): Boolean {
                        val compact = cleaned.replace(Regex("[\\s\\u200c]"), "")
                        val divider = "پیامهایخواندهنشده"
                        return compact == divider ||
                            (compact.length <= divider.length + 3 &&
                                (compact.startsWith(divider) ||
                                    compact.endsWith(divider)))
                    }

                    // پیام آخر کوتاهِ غیرفارسی، مثل ok یا ایموجی تنها؛
                    // فقط شکل‌های شناخته‌شده و ایموجیِ تنها گرفته می‌شود
                    // تا برچسب‌های صفحه اشتباهی پیام آخر نشوند.
                    fun isShortNonPersian(cleaned: String): Boolean {
                        val word = cleaned.trim { it in "!?." }.lowercase()
                        if (word in setOf(
                                "ok", "okay", "yes", "no", "hi", "hello",
                                "thanks", "thank you", "bye", "sorry"
                            )
                        ) return true
                        return cleaned.length in 1..16 &&
                            cleaned.none { it.isLetterOrDigit() } &&
                            cleaned.any { ch ->
                                ch.code in 0x1F000..0x1FAFF ||
                                    ch.code in setOf(
                                        0x2764, 0x2665, 0x2B50, 0x263A, 0x2639
                                    )
                            }
                    }

                    // خطی که با فعل تمام می‌شود جملهٔ کامل است؛ اگر خط آخر و
                    // خط بالای آن هر دو جملهٔ کامل باشند و خط آخر با واژهٔ
                    // ادامه شروع نشود، دو حباب جدا هستند، حتی اگر ساعت
                    // حباب قبلی خوانده نشده باشد. خط پیچیدهٔ یک حباب معمولاً
                    // وسط جمله تمام می‌شود یا خط بعدی‌اش با «رو/و/که» ادامه دارد.
                    fun endsCompleteClause(cleaned: String): Boolean {
                        val last = cleaned.split(Regex("\\s+"))
                            .map { it.trim { ch -> !ch.isLetter() }.replace("\u200c", "") }
                            .lastOrNull { it.isNotEmpty() } ?: return false
                        if (last in setOf(
                                "است", "هست", "نیست", "بود", "شد", "باشه",
                                "میشه", "نمیشه", "داره", "نداره", "دارم",
                                "ندارم", "داری", "نداری", "داریم", "دارید",
                                "دارند", "خودشه", "خودشم", "خودش", "تمومه",
                                "درسته", "غلطه", "خوبه", "بده", "نیس", "هس",
                                "میام", "میای", "میاد", "میرم", "میری", "میره",
                                "خوبم", "عالیم", "خستم", "گشنمه", "تشنمه",
                                "خوبی", "خوبین", "چطوری", "کجایی", "کجایین"
                            )
                        ) return true
                        if ((last.startsWith("می") || last.startsWith("نمی")) &&
                            last.length >= 5 &&
                            last !in setOf("میوه", "میدان", "میزان", "میلیون", "میان")
                        ) return true
                        if (last.length >= 4 &&
                            (last.endsWith("ته") || last.endsWith("ده") ||
                                last.endsWith("شه") || last.endsWith("یم") ||
                                last.endsWith("ید") || last.endsWith("ند"))
                        ) return true
                        return last.length >= 4 &&
                            (last.endsWith("خوام") || last.endsWith("تونم") ||
                                last.endsWith("دونم") || last.endsWith("کنم") ||
                                last.endsWith("رفتم") || last.endsWith("گفتم") ||
                                last.endsWith("دیدم") || last.endsWith("اومدم") ||
                                last.endsWith("خوابیدم") || last.endsWith("رسیدم"))
                    }

                    fun startsContinuation(cleaned: String): Boolean {
                        val first = cleaned.split(Regex("\\s+"))
                            .map { it.trim { ch -> !ch.isLetter() } }
                            .firstOrNull { it.isNotEmpty() } ?: return false
                        return first in setOf(
                            "رو", "را", "و", "که", "به", "از", "با", "برای",
                            "چون", "ولی", "اما", "یا", "تا", "هم", "اگر",
                            "وقتی", "بعدش", "بعد", "پس", "دیگه"
                        )
                    }

                    fun isTimeOnly(cleaned: String): Boolean =
                        Regex("^\\D{0,3}\\d{1,2}[:：]\\d{2}\\D{0,3}$")
                            .matches(normalizeDigits(cleaned))

                    fun isLongClean(cleaned: String): Boolean {
                        val letters = cleaned.count { it.isLetter() }
                        val nonSpace = cleaned.count { !it.isWhitespace() }
                        val persian = cleaned.count { it in '؀'..'ۿ' }
                        val latinWords = Regex("[A-Za-z]+").findAll(cleaned)
                            .map { it.value }.toList()
                        return cleaned.length >= 12 && letters >= 8 &&
                            nonSpace > 0 &&
                            letters.toFloat() / nonSpace >= 0.6f &&
                            !Regex("(.)\\1{4,}").containsMatchIn(cleaned) &&
                            badWords.none { cleaned.contains(it, ignoreCase = true) } &&
                            (persian >= 3 || latinWords.count { it.length >= 3 } >= 2)
                    }

                    // خط کوتاهِ ادامهٔ پیام هم جزو همان پیام است، مثل خط اول
                    // یک پیام چندخطی؛ برچسب‌های صفحه و متن خراب نیست.
                    fun isShortClean(cleaned: String): Boolean {
                        val letters = cleaned.count { it.isLetter() }
                        val nonSpace = cleaned.count { !it.isWhitespace() }
                        val persian = cleaned.count { it in '؀'..'ۿ' }
                        return cleaned.length in 3..11 && persian >= 3 &&
                            letters >= 3 && nonSpace > 0 &&
                            letters.toFloat() / nonSpace >= 0.85f &&
                            normalizeDigits(cleaned).none { it.isDigit() } &&
                            cleaned !in uiLabels && !cleaned.contains("پیام") &&
                            !Regex("(.)\\1{4,}").containsMatchIn(cleaned) &&
                            badWords.none { cleaned.contains(it, ignoreCase = true) }
                    }

                    // اسم فرستنده بالای حباب پیام است، نه خود پیام؛ با دیدنش
                    // جمع‌کردن خط‌های پیام تمام می‌شود تا پیام قبلی قاطی نشود.
                    // خط کوتاهی که واژهٔ رایج پیام دارد اسم نیست، خود پیام است.
                    fun isSenderLike(cleaned: String): Boolean {
                        if (cleaned.isEmpty() || isTimeOnly(cleaned)) return false
                        if (badWords.any { cleaned.contains(it, ignoreCase = true) }) {
                            return false
                        }
                        val words = cleaned.split(Regex("\\s+"))
                            .map { it.trim { ch -> !ch.isLetterOrDigit() } }
                            .filter { it.isNotEmpty() }
                        val persian = cleaned.count { it in '؀'..'ۿ' }
                        if (persian == 0) {
                            val englishMessageWords = setOf(
                                "hello", "thanks", "please", "see", "you", "tomorrow",
                                "today", "good", "morning", "night", "yes", "no", "ok"
                            )
                            return words.size in 1..4 && cleaned.length <= 35 &&
                                words.none { it.lowercase() in englishMessageWords }
                        }
                        val isGroupChat = whole.contains("members", ignoreCase = true) ||
                            whole.contains("عضو") ||
                            whole.contains("subscribers", ignoreCase = true)
                        return words.size <= 3 && cleaned.length <= 25 &&
                            persian >= 3 &&
                            ((words.size == 1 && isGroupChat) ||
                                words.none { it in commonPersianWords }) &&
                            !cleaned.contains('؟') && !cleaned.contains('!') &&
                            !cleaned.contains('،')
                    }

                    // کادر نوشتن پیام مرز پایین چت است؛ اسم فرستنده یا متن
                    // نیمه‌پیدای زیر آن جزو پیام آخر نیست. خود پیام واقعی
                    // که فقط واژهٔ Message داخلش باشد مرز حساب نمی‌شود.
                    fun isInputPlaceholder(cleaned: String): Boolean {
                        val normalized = cleaned.lowercase()
                            .replace(Regex("\\s+"), " ")
                            .trim { !it.isLetterOrDigit() && it !in ".…" }
                        if (normalized in setOf(
                                "message", "type a message", "write a message",
                                "send a message", "type message",
                                "پیام", "پیام بنویسید", "پیام خود را بنویسید",
                                "متن پیام", "بنویسید"
                            )
                        ) return true
                        if (Regex("^(message|پیام|بنویسید)(\\.|…)+$")
                                .matches(normalized)
                        ) return true
                        val words = normalized.split(Regex("\\s+"))
                            .map { it.trim { ch -> !ch.isLetterOrDigit() } }
                            .filter { it.isNotEmpty() }
                        val messageWords = setOf(
                            "from", "to", "you", "me", "please", "thanks",
                            "hello", "today", "tomorrow", "pinned",
                            "forwarded", "translate", "broadcast"
                        )
                        return "message" in words && words.size <= 4 &&
                            normalized.length <= 35 &&
                            words.none { it in messageWords }
                    }

                    val inputIndex = candidates.indices.lastOrNull { index ->
                        index >= candidates.size / 3 &&
                            isInputPlaceholder(cleanedOf(candidates[index])) &&
                            (index + 1 until candidates.size).none { belowIndex ->
                                val below = cleanedOf(candidates[belowIndex])
                                below.count { it in '؀'..'ۿ' } >= 8 &&
                                    isLongClean(below)
                            }
                    } ?: candidates.size

                    // واکنش زیر حباب پیام و بالای ساعت آن می‌آید؛ ایموجی
                    // تنها در این جای صفحه واکنش است، نه آخرین پیام. اگر
                    // بین پیام قبلی و ایموجی ساعت باشد، ایموجی پیام تازه است.
                    fun isReactionLine(index: Int): Boolean {
                        val hasTimeBelow =
                            (index + 1 until minOf(inputIndex, index + 4)).any {
                                isTimeOnly(cleanedOf(candidates[it])) ||
                                    endsWithTimestamp(candidates[it])
                            }
                        if (!hasTimeBelow) return false
                        for (aboveIndex in index - 1 downTo maxOf(0, index - 4)) {
                            val aboveRaw = candidates[aboveIndex]
                            val above = cleanedOf(aboveRaw)
                            if (isTimeOnly(aboveRaw) ||
                                endsWithTimestamp(aboveRaw)
                            ) return false
                            if (above.isEmpty()) continue
                            if ((isLongClean(above) || isShortClean(above)) &&
                                !isSenderLike(above)
                            ) return true
                        }
                        return false
                    }

                    // در گروه، اسم تنها درست بعد از ساعت حباب قبلی و ته
                    // صفحه اسم فرستندهٔ بعدی است، نه متن پیام آخر.
                    fun isBottomSenderName(index: Int, cleaned: String): Boolean {
                        if (index < inputIndex - 3 || !isSenderLike(cleaned)) {
                            return false
                        }
                        val isGroupChat = whole.contains("members", ignoreCase = true) ||
                            whole.contains("عضو") ||
                            whole.contains("subscribers", ignoreCase = true)
                        if (!isGroupChat) return false
                        val previousIndex = (index - 1 downTo 0).firstOrNull {
                            candidates[it].isNotBlank()
                        } ?: return false
                        if (!isTimeOnly(candidates[previousIndex]) &&
                            !endsWithTimestamp(candidates[previousIndex])
                        ) return false
                        return (index + 1 until inputIndex).none {
                            val below = cleanedOf(candidates[it])
                            isLongClean(below) || isShortClean(below)
                        }
                    }

                    // متن ریپلای تکرار پیام قبلی همان صفحه است، ولی خواندن
                    // دو بار یک متن دقیقاً یکی نمی‌شود و سه‌نقطه‌اش هم گاهی
                    // اول خط می‌افتد یا گم می‌شود. پس تکرار با شباهت ترتیبی
                    // واژه‌ها سنجیده می‌شود: بیشتر واژه‌های این خط، به همان
                    // ترتیب، داخل یک پیام قبلی (یک خط یا دو خط پشت سر هم)
                    // آمده باشد. پیام تازه‌ای که فقط چند واژهٔ رایج مشترک
                    // دارد چنین شباهتی ندارد.
                    fun fuzzyDuplicated(index: Int, cleaned: String): Boolean {
                        fun wordsOf(text: String): List<String> =
                            text.replace("\u200c", "")
                                .split(Regex("\\s+"))
                                .map { word ->
                                    word.trim { ch -> !ch.isLetterOrDigit() }
                                        .lowercase()
                                }
                                .filter { it.isNotEmpty() }
                        val words = wordsOf(cleaned)
                        if (words.size < 4) return false
                        val earlier = candidates
                            .subList(0, maxOf(0, index - 1))
                            .map { wordsOf(cleanedOf(it)) }
                            .filter { it.isNotEmpty() }
                        val sequences = earlier +
                            earlier.zipWithNext { first, second -> first + second }
                        for (sequence in sequences) {
                            // بلندترین زیرترتیب مشترک واژه‌ها بین این خط و
                            // پیام قبلی؛ ترتیب واژه‌ها باید حفظ شده باشد.
                            val table = Array(words.size + 1) {
                                IntArray(sequence.size + 1)
                            }
                            for (i in 1..words.size) {
                                for (j in 1..sequence.size) {
                                    table[i][j] = if (words[i - 1] == sequence[j - 1]) {
                                        table[i - 1][j - 1] + 1
                                    } else {
                                        maxOf(table[i - 1][j], table[i][j - 1])
                                    }
                                }
                            }
                            val matched = table[words.size][sequence.size]
                            if (matched >= 4 &&
                                matched.toFloat() / words.size >= 0.55f
                            ) return true
                        }
                        return false
                    }

                    // متن ریپلای زیر اسم صاحبش می‌آید و جزو پیام آخر نیست:
                    // یا بالای اسمش اسم فرستندهٔ پیام هست، یا اسمش همان اسم
                    // چت است، یا متنش جای دیگری از صفحه تکرار شده، یا با
                    // سه‌نقطه بریده شده است.
                    fun isQuoteText(index: Int, cleaned: String): Boolean {
                        val above = candidates.getOrNull(index - 1)
                            ?.let { cleanedOf(it) } ?: return false
                        val aboveWords = above.split(Regex("\\s+"))
                            .filter { it.isNotEmpty() }
                        val shortNameAbove = aboveWords.size <= 3 &&
                            above.length <= 25 && !isTimeOnly(above) &&
                            badWords.none { above.contains(it, ignoreCase = true) }
                        if (shortNameAbove) {
                            val aboveAbove = candidates.getOrNull(index - 2)
                                ?.let { cleanedOf(it) }.orEmpty()
                            val nameOverlap = above.split(Regex("\\s+"))
                                .filter { it.length >= 3 }
                                .any { cleanName.contains(it) }
                            val duplicated = candidates
                                .subList(0, maxOf(0, index - 1))
                                .any { cleanedOf(it) == cleaned } ||
                                fuzzyDuplicated(index, cleaned)
                            // سه‌نقطهٔ بریده‌شدن متن ریپلای در خواندن راست‌به‌چپ
                            // گاهی اول خط می‌افتد، نه آخرش؛ هر جایش باشد نشانه است.
                            if (isSenderLike(aboveAbove) || nameOverlap ||
                                duplicated || cleaned.contains("...") ||
                                cleaned.contains("…")
                            ) return true
                        }
                        // ریپلای گاهی دو یا سه خط می‌شود؛ خط دومش زیر اسم صاحبش
                        // نیست و قبلاً داخل پیام آخر نشت می‌کرد. این‌جا اسم صاحب
                        // ریپلای دو یا سه خط بالاتر هم چک می‌شود، ولی با نگهبان:
                        // خط اول ریپلای باید آن‌قدر بلند باشد که پیچیده باشد و
                        // این خط یا کوتاه باشد، یا سه‌نقطه داشته باشد، یا جای
                        // دیگری تکرار شده باشد. وگرنه ممکن است خط اولِ خود پیام
                        // واقعی باشد و نباید خورده شود.
                        for (distance in 2..3) {
                            val ownerIndex = index - distance
                            if (ownerIndex < 0) break
                            val owner = cleanedOf(candidates[ownerIndex])
                            val ownerWords = owner.split(Regex("\\s+"))
                                .filter { it.isNotEmpty() }
                            if (ownerWords.size > 3 || owner.length > 25 ||
                                isTimeOnly(owner) ||
                                badWords.any {
                                    owner.contains(it, ignoreCase = true)
                                }
                            ) continue
                            if (owner != cleanName && !isSenderLike(owner)) continue
                            val between = (ownerIndex + 1 until index)
                                .map { cleanedOf(candidates[it]) }
                            if (between.isEmpty() || between.first().length < 22 ||
                                between.any {
                                    it.isEmpty() || isTimeOnly(it) ||
                                        isSenderLike(it) || it in uiLabels ||
                                        isUnreadDivider(it)
                                }
                            ) continue
                            val duplicated = (ownerIndex + 1..index).any { replyIndex ->
                                candidates.subList(0, ownerIndex).any {
                                    cleanedOf(it) == cleanedOf(candidates[replyIndex])
                                }
                            } || fuzzyDuplicated(index, cleaned) ||
                                fuzzyDuplicated(
                                    ownerIndex + 1, between.first()
                                )
                            if (!duplicated && cleaned.length > 20 &&
                                !cleaned.contains("...") &&
                                !cleaned.contains("…")
                            ) continue
                            val aboveOwner = candidates.getOrNull(ownerIndex - 1)
                                ?.let { cleanedOf(it) }.orEmpty()
                            // اسم فرستنده بالای اسم صاحب ریپلای نشانهٔ ریپلای است؛
                            // خط وضعیت گروه مثل «عضو» یا خط عدددار اسم فرستنده نیست.
                            val senderAboveOwner = isSenderLike(aboveOwner) &&
                                aboveOwner != owner &&
                                normalizeDigits(aboveOwner).none { it.isDigit() } &&
                                !aboveOwner.contains("عضو") &&
                                !aboveOwner.contains("آنلاین") &&
                                !aboveOwner.contains("subscribers", ignoreCase = true) &&
                                !aboveOwner.contains("members", ignoreCase = true)
                            val nameOverlap = ownerWords
                                .filter { it.length >= 3 }
                                .any { cleanName.contains(it) }
                            if (senderAboveOwner || nameOverlap || duplicated ||
                                cleaned.contains("...") ||
                                cleaned.contains("…")
                            ) return true
                        }
                        return false
                    }

                    for (index in inputIndex - 1 downTo 0) {
                        val line = candidates[index]
                        if (line == nameLine) continue
                        val cleaned = cleanedOf(line)
                        // اسم بالای ریپلای پیام کوتاه نیست؛ خط بلند بعدی آن را لو می‌دهد.
                        val next = candidates.getOrNull(index + 1).orEmpty()
                        val quoteName = next.length >= 12 &&
                            next.count { it in '؀'..'ۿ' } >= 8
                        if (isUnreadDivider(cleaned)) continue
                        if (isBottomSenderName(index, cleaned)) continue
                        val shortClean = allowShort &&
                            index >= inputIndex - 6 && !quoteName &&
                            isShortClean(cleaned)
                        // ok یا ایموجیِ ته صفحه خود پیام آخر است؛ وگرنه متن
                        // ریپلای بالای آن اشتباهی به جایش ثبت می‌شود.
                        // ریپلای به این پیام کوتاه چسبانده نمی‌شود.
                        // ولی ایموجیِ بین متن حباب و ساعتش واکنش است.
                        if (allowShort && index >= inputIndex - 6 &&
                            !quoteName && isShortNonPersian(cleaned)
                        ) {
                            if (isReactionLine(index)) continue
                            return cleaned
                        }
                        if (!isLongClean(cleaned) && !shortClean) continue

                        // پیام آخر ممکن است چند خط باشد؛ خط‌های تمیز بالای
                        // خط آخر هم جزو همان پیام‌اند تا وقتی به اسم
                        // فرستنده، ساعت پیام قبلی، متن ریپلای یا برچسب
                        // صفحه برسیم. این‌طوری کل پیام ثبت می‌شود، نه فقط
                        // خط آخرش، و پیام قبلی هم قاطی آن نمی‌شود.
                        val collected = mutableListOf(cleaned)
                        var aboveIndex = index - 1
                        while (aboveIndex >= 0 && collected.size < 6) {
                            val aboveRaw = candidates[aboveIndex]
                            if (aboveRaw == nameLine) break
                            val above = cleanedOf(aboveRaw)
                            if (above.isEmpty() || isTimeOnly(above)) break
                            // ساعت ته خط یعنی حباب قبلی تمام شده؛ از آن رد نمی‌شویم.
                            if (endsWithTimestamp(aboveRaw)) break
                            if (isUnreadDivider(above)) break
                            if (badWords.any {
                                    above.contains(it, ignoreCase = true)
                                }) break
                            if (above in uiLabels || above == cleanName) break
                            if (isSenderLike(above)) break
                            if (isQuoteText(aboveIndex, above)) break
                            // اسم صاحب ریپلای گاهی خوانده نمی‌شود یا به متن
                            // ریپلای می‌چسبد؛ خود متن ریپلای تکرار پیام قبلی
                            // است و نباید به پیام کوتاه زیرش بچسبد.
                            if (fuzzyDuplicated(aboveIndex, above)) break
                            if (!isLongClean(above) && !isShortClean(above)) break
                            // ساعت حباب قبلی گاهی خوانده نمی‌شود؛ دو جملهٔ کاملِ
                            // پشت سر هم دو پیام جدا هستند و نباید به هم بچسبند.
                            val topCollected = collected.first()
                            if (above.length <= 38 && topCollected.length <= 38 &&
                                endsCompleteClause(above) &&
                                endsCompleteClause(topCollected) &&
                                !startsContinuation(topCollected)
                            ) break
                            if (collected.contains(above)) break
                            collected.add(0, above)
                            aboveIndex--
                        }
                        return collected.joinToString(" ") {
                            fixShortMessageSpacing(it, lines)
                        }
                    }
                    return null
                }
                val paddleLines = if (paddleStart >= 0 && paddleEnd > paddleStart + 1) {
                    rawLines.subList(paddleStart + 1, paddleEnd)
                } else {
                    emptyList()
                }
                val lastMessage = pickLast(paddleLines, allowShort = true)
                    ?: pickLast(lines, allowShort = false) ?: ""
                results.add(
                    Found(
                        kind = "چت",
                        value = "chat:" + cleanName.lowercase().filter { it.isLetterOrDigit() },
                        display = if (lastMessage.isNotEmpty()) {
                            "آخرین پیام: " + lastMessage.take(140)
                        } else {
                            cleanName
                        },
                        detail = cleanName
                    )
                )
            }
        }
        return results
    }
}
