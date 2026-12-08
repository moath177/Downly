package com.downly.app.engine

data class MappedError(val message: String, val hint: String)

object SmartErrorMapper {
    fun map(raw: String?): MappedError {
        val text = (raw ?: "").lowercase()
        return when {
            "sign in" in text || "login required" in text || "private video" in text ||
                "age" in text || "cookies" in text || "confirm your age" in text ->
                MappedError("الفيديو خاص أو يتطلب تسجيل دخول/تحقق عمر. قم بتفعيل أو تحديث ملف cookies.txt من الإعدادات.", "cookies")

            "geo" in text || "not available in your country" in text || "blocked in your country" in text ->
                MappedError("المحتوى محجوب جغرافياً في منطقتك. جرّب تفعيل Proxy من الإعدادات.", "proxy")

            "429" in text || "too many requests" in text || "rate limit" in text ->
                MappedError("تم تقييد الطلبات مؤقتاً (429). انتظر قليلاً أو أضف Cookies / Proxy.", "cookies")

            "timed out" in text || "unable to resolve" in text || "network is unreachable" in text ||
                "connection reset" in text || "failed to establish" in text ->
                MappedError("انقطع الاتصال بالإنترنت أو انتهت مهلة الشبكة. تحقق من الاتصال وأعد المحاولة.", "retry")

            "no space left" in text || "enospc" in text ->
                MappedError("مساحة التخزين ممتلئة. وفّر مساحة كافية على الجهاز ثم أعد المحاولة.", "none")

            "video unavailable" in text || "has been removed" in text || "not found" in text || "404" in text ->
                MappedError("الفيديو محذوف أو غير متاح حالياً.", "none")

            "unsupported url" in text ->
                MappedError("هذا الرابط غير مدعوم أو غير صالح. تأكد من نسخ الرابط بالكامل.", "none")

            "extractor" in text || "signature" in text || "nsig" in text ->
                MappedError("تغيّر هيكل المنصة. يُنصح بتحديث محرك yt-dlp من شاشة الإعدادات.", "engine")

            else ->
                MappedError("تعذّر إتمام التحميل: ${raw?.lines()?.lastOrNull()?.take(120) ?: "خطأ غير معروف"}", "retry")
        }
    }
}
