package com.snapcopy.app.brain

// مغز تشخیص اسنپ‌کپی: از متن خوانده‌شدهٔ اسکرین‌شات، شماره کارت، شبا و موبایل را پیدا می‌کند.
object TextBrain {

    data class Found(
        val kind: String,
        val value: String,
        val display: String,
        val detail: String
    )

    // فهرست کامل پیش‌شمارهٔ کارت بانک‌ها و مؤسسه‌های ایرانی.
    private val bankNames = mapOf(
        "502229" to "بانک پاسارگاد",
        "502806" to "بانک شهر",
        "502908" to "بانک توسعه تعاون",
        "502938" to "بانک دی",
        "504172" to "بانک رسالت",
        "504599" to "بانک قوامین",
        "504706" to "بانک شهر",
        "505785" to "بانک ایران زمین",
        "505801" to "مؤسسه اعتباری کوثر",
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
        "627381" to "بانک سپه",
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
        "639346" to "بانک سینا",
        "639347" to "بانک پاسارگاد",
        "639370" to "بانک مهر اقتصاد",
        "639599" to "بانک سپه",
        "639607" to "بانک سرمایه",
        "991975" to "بانک ملت"
    )

    fun analyze(rawText: String): Found? {
        val normalized = fixOcrConfusions(normalizeDigits(rawText))
        val compact = normalized.replace(Regex("(?<=\\d)[\\s\\-](?=\\d)"), "")

        findCard(normalized)?.let { return it }
        findShaba(compact)?.let { return it }
        findMobile(compact)?.let { return it }
        return null
    }

    private fun findCard(text: String): Found? {
        // عددها گاهی با فاصله، خط تیره یا نویسه‌های پنهان خوانده می‌شوند.
        // خط جدید جداکننده است تا دو شمارهٔ پشت سر هم به هم نچسبند.
        val regex = Regex("[0-9](?:[ \\-\\u200c\\u200e\\u200f\\ufeff]*[0-9]){12,}")
        val sequences = regex.findAll(text).map { match ->
            match.value.filter { it.isDigit() }
        }.toList()

        // اول رشته‌های دقیقاً شانزده‌رقمی بررسی می‌شوند.
        for (number in sequences) {
            if (number.length == 16 && isValidCard(number)) {
                return cardFound(number)
            }
        }

        // اگر مبلغ یا عدد دیگری در همان خط به کارت چسبیده باشد،
        // پنجره‌های شانزده‌رقمی با پیش‌شمارهٔ شناخته‌شدهٔ بانک بررسی می‌شوند.
        for (sequence in sequences) {
            if (sequence.length <= 16) continue
            for (start in 0..sequence.length - 16) {
                val number = sequence.substring(start, start + 16)
                if (bankNames.containsKey(number.substring(0, 6)) && isValidCard(number)) {
                    return cardFound(number)
                }
            }
        }
        return null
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

    private fun findShaba(text: String): Found? {
        // شبا گاهی با فاصله نوشته می‌شود و خواندن متن گاهی IR را 1R می‌خواند.
        val cleaned = text.replace(Regex("(?i)(IR|1R)[\\s\\-]"), "IR")
        val regex = Regex("(?i)(?:IR|1R)\\d{24}")
        val match = regex.find(cleaned) ?: return null
        val value = "IR" + match.value.substring(2)
        return Found(
            kind = "شماره شبا",
            value = value,
            display = value.chunked(4).joinToString(" "),
            detail = "حساب بانکی"
        )
    }

    private fun findMobile(text: String): Found? {
        // موبایل با ۰۹، با +98 یا با 0098 نوشته می‌شود؛ همه به شکل 09 درمی‌آیند.
        val regex = Regex("(?<!\\d)(?:\\+98|0098|98|0)?(9\\d{9})(?!\\d)")
        val match = regex.find(text) ?: return null
        val value = "0" + match.groupValues[1]
        return Found(
            kind = "شماره موبایل",
            value = value,
            display = value,
            detail = "تماس و پیام"
        )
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
}
