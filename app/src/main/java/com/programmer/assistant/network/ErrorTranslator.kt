package com.programmer.assistant.network

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Translates HTTP status codes and network exceptions into clear Arabic messages.
 */
object ErrorTranslator {

    fun fromHttpStatus(code: Int, rawBody: String = "", contextLabel: String = "الخدمة"): String {
        val bodyLower = rawBody.lowercase()
        return when (code) {
            400 -> {
                if ("api_key_invalid" in bodyLower || "api key" in bodyLower) {
                    "مفتاح $contextLabel غير صحيح أو غير صالح."
                } else {
                    "طلب غير صالح إلى $contextLabel (400)."
                }
            }
            401 -> "مفتاح $contextLabel غير صحيح أو منتهي الصلاحية (401)."
            403 -> {
                if ("quota" in bodyLower || "rate" in bodyLower || "limit" in bodyLower) {
                    "تم استنفاد الحد المسموح به في $contextLabel (403)."
                } else {
                    "لا يملك المفتاح صلاحية الوصول إلى $contextLabel (403)."
                }
            }
            404 -> "المسار أو النموذج المطلوب غير موجود في $contextLabel (404)."
            422 -> "البيانات المرسلة غير مقبولة من $contextLabel (422)."
            429 -> "تم استنفاد الحد المسموح به للطلبات في $contextLabel (429)."
            in 500..599 -> "خطأ مؤقت في خادم $contextLabel ($code)، حاول لاحقاً."
            else -> "حدث خطأ غير متوقع من $contextLabel (رمز $code)."
        }
    }

    fun fromException(throwable: Throwable, contextLabel: String = "الخدمة"): String {
        return when (throwable) {
            is UnknownHostException -> "تعذر الاتصال بالإنترنت، تأكد من اتصال الشبكة."
            is ConnectException -> "فشل الاتصال بخادم $contextLabel، تحقق من الإنترنت."
            is SocketTimeoutException -> "انتهت مهلة الاتصال بـ $contextLabel، حاول مرة أخرى."
            is SSLException -> "خطأ في الاتصال الآمن (SSL) مع $contextLabel."
            is IOException -> "انقطع الاتصال أثناء التواصل مع $contextLabel."
            else -> "حدث خطأ غير متوقع أثناء الاتصال بـ $contextLabel."
        }
    }
}
