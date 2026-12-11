package ru.nto.team

import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle


public object RequestValidation{
    public val DATE_FORMATER = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss").withResolverStyle(ResolverStyle.STRICT)

    fun normalizePhone(phone: String): String {
        return phone.replace(Regex("[^\\d+]"), "")
    }

    fun parseDate(dateStr: String): LocalDateTime? {
        return try {
            LocalDateTime.parse(dateStr, DATE_FORMATER)
        } catch (e: DateTimeParseException){
            null
        }
    }

    fun validateCreateRequest(body: CreateRequestBody) : Map<String, String> {
        val errors = mutableMapOf<String, String>()
        val bf = body.fullName?.trim()
        val bp = body.phone?.trim()
        val bo = body.organization?.trim()
        val bpu = body.purpose?.trim()
        val bvf = body.validFrom?.trim()
        val bvt = body.validTo?.trim()
        val bvf1 = if (bvf.isNullOrBlank()) null else parseDate(bvf)
        val bvt1 = if (bvt.isNullOrBlank()) null else parseDate(bvt)
        if (bvf.isNullOrBlank()) {
            errors["validFrom"] = "Недопустимый формат"
        } else if (bvf1 == null) {
            errors["validFrom"] = "Недопустимый формат даты"
        }
        if (bvt.isNullOrBlank()) {
            errors["validTo"] = "Недопустимый формат"
        } else if (bvt1 == null) {
            errors["validTo"] = "Недопустимый формат даты"
        } else if (bvf1 != null && !bvt1.isAfter(bvf1)) {
            errors["validTo"] = "validTo должен быть позже validFrom"
        } else if (bvf1 != null && bvt1.toLocalDate() != bvf1.toLocalDate()) {
            errors["validTo"] = "validTo должен быть в тот же день, что и validFrom"
        }
        if((bf?.length ?: 0) < 5 || (bf?.length ?: 0) > 150){
            errors["fullName"] = "Недопустимый формат"
        }
        if (bp == null || !bp.matches(Regex("^\\+7\\d{10}$"))) {
            errors["phone"] = "Недопустимый формат"
        }
        if((bo?.length ?: 0) > 150){
            errors["organization"] = "Недопустимый формат"
        }
        if(5 > (bpu?.length ?: 0) || (bpu?.length ?: 0) > 200) {
            errors["purpose"] = "Недопустимый формат"
        }
        return errors
    }
}
