package ru.nto.team

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.Long


@Service
class RequestService(
    private val staffRepository: StaffRepository,
    private val passRepository: PassRepository,
    private val clock: Clock,
) {
    fun list(code: String, status: String?): List<RequestListDto> {
        if (!code.matches(Regex("^[A-Za-z0-9]{4}$"))) {
            throw ApiException(400, "Invalid code format")
        }
        val staff = staffRepository.findByCode(code)
        if (staff == null) {
            throw ApiException(401, "Unauthorized")
        }
        val parsedStatus = if (status != null) {
            try {
                RequestStatus.valueOf(status)
            } catch (e: IllegalArgumentException) {
                throw ApiException(400, "Invalid status")
            }
        } else {
            null
        }
        val requests = if (parsedStatus != null) {
            passRepository.findByHostAndStatusOrderByValidFrom(staff, parsedStatus)
        } else {
            passRepository.findByHostOrderByValidFrom(staff)
        }
        return requests.map {
            RequestListDto(
                id = it.id,
                fullName = it.fullName,
                validFrom = it.validFrom.format(RequestValidation.DATE_FORMATER),
                validTo = it.validTo.format(RequestValidation.DATE_FORMATER),
                status = it.status
            )
        }
    }
    fun details(code: String, id: Long): RequestDetailsDto {
        if (!code.matches(Regex("^[A-Za-z0-9]{4}$"))) {
            throw ApiException(400, "Invalid code format")
        }
        val staff = staffRepository.findByCode(code)
        if (staff == null) {
            throw ApiException(401, "Unauthorized")
        }
        val request = passRepository.findById(id).orElse(null)
        if (request == null || request.host.id != staff.id) {
            throw ApiException(404, "Request not found")
        }
        return RequestDetailsDto(
            id = request.id,
            fullName = request.fullName,
            phone = request.phone,
            organization = request.organization,
            purpose = request.purpose,
            validFrom = request.validFrom.format(RequestValidation.DATE_FORMATER),
            validTo = request.validTo.format(RequestValidation.DATE_FORMATER),
            status = request.status,
            comment = request.comment,
            createdAt = request.createdAt.format(RequestValidation.DATE_FORMATER),
            updatedAt = request.updatedAt.format(RequestValidation.DATE_FORMATER),
        )
    }

    @Transactional
    fun create(code: String, body: CreateRequestBody): RequestDetailsDto {
        if (!code.matches(Regex("^[A-Za-z0-9]{4}$"))) {
            throw ApiException(400, "Invalid code format")
        }
        val staff = staffRepository.findByCode(code)
        if (staff == null) {
            throw ApiException(401, "Unauthorized")
        }
        val errors = RequestValidation.validateCreateRequest(body).toMutableMap()
        val validFrom = body.validFrom?.trim()?.let { RequestValidation.parseDate(it) }
        val validTo = body.validTo?.trim()?.let { RequestValidation.parseDate(it) }
        if (body.validFrom != null && validFrom == null) {
            errors["validFrom"] = "Invalid format"
        }
        if (body.validTo != null && validTo == null) {
            errors["validTo"] = "Invalid format"
        }
        val now = LocalDateTime.now(clock)
        val truncated = now.truncatedTo(ChronoUnit.SECONDS)
        val minTime = if (now.nano > 0) truncated.plusSeconds(1) else truncated
        if (validFrom != null && validFrom.isBefore(minTime)) {
            errors["validFrom"] = "Invalid format"
        }
        if (errors.isNotEmpty()) {
            throw ValidationException(errors)
        }
        val normalizedPhone = RequestValidation.normalizePhone(body.phone!!)
        val duplicate = passRepository.findByHostAndPhoneAndValidFromAndValidToAndStatusIn(
            staff.id,
            listOf(RequestStatus.PENDING, RequestStatus.APPROVED),
            normalizedPhone,
            validFrom!!,
            validTo!!,
        )
        if (duplicate != null) {
            throw ApiException(409, "Duplicate request")
        }
        val js = PassRequest(
            host = staff,
            fullName = body.fullName!!.trim(),
            phone = normalizedPhone,
            organization = body.organization?.trim()?.ifEmpty { null },
            purpose = body.purpose!!.trim(),
            validFrom = validFrom!!,
            validTo = validTo!!,
            status = RequestStatus.PENDING,
            comment = null,
            createdAt = truncated,
            updatedAt = truncated,
        )
        val saved = passRepository.save(js)
        return RequestDetailsDto(
            id = saved.id,
            fullName = saved.fullName,
            phone = saved.phone,
            organization = saved.organization,
            purpose = saved.purpose,
            validFrom = saved.validFrom.format(RequestValidation.DATE_FORMATER),
            validTo = saved.validTo.format(RequestValidation.DATE_FORMATER),
            status = saved.status,
            comment = saved.comment,
            createdAt = saved.createdAt.format(RequestValidation.DATE_FORMATER),
            updatedAt = saved.updatedAt.format(RequestValidation.DATE_FORMATER),
        )
    }
    @Transactional
    fun cancel(code: String, id: Long): RequestDetailsDto {
        if (!code.matches(Regex("^[A-Za-z0-9]{4}$"))) {
            throw ApiException(400, "Invalid code format")
        }
        val staff = staffRepository.findByCode(code)
        if (staff == null) {
            throw ApiException(401, "Unauthorized")
        }
        val request = passRepository.findById(id).orElse(null)
        if (request == null || request.host.id != staff.id) {
            throw ApiException(404, "Request not found")
        }
        if (request.status != RequestStatus.PENDING) {
            throw ApiException(409, "Invalid status transition")
        }
        request.status = RequestStatus.CANCELLED
        request.updatedAt = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS)
        return RequestDetailsDto(
            id = request.id,
            fullName = request.fullName,
            phone = request.phone,
            organization = request.organization,
            purpose = request.purpose,
            validFrom = request.validFrom.format(RequestValidation.DATE_FORMATER),
            validTo = request.validTo.format(RequestValidation.DATE_FORMATER),
            status = request.status,
            comment = request.comment,
            createdAt = request.createdAt.format(RequestValidation.DATE_FORMATER),
            updatedAt = request.updatedAt.format(RequestValidation.DATE_FORMATER),
        )
    }
    @Transactional
    fun decide(id: Long, body: DecisionBody): RequestDetailsDto {
        val request = passRepository.findById(id).orElse(null)
        if (request == null) {
            throw ApiException(404, "Request not found")
        }
        val errors = mutableMapOf<String, String>()

        val trimmedStatus = body.status?.trim()
        val trimmedComment = body.comment?.trim()
        if (trimmedStatus != "APPROVED" && trimmedStatus != "REJECTED") {
            errors["status"] = "Invalid format"
        }
        if (trimmedStatus == "REJECTED") {
            if (trimmedComment.isNullOrEmpty()) {
                errors["comment"] = "Invalid format"
            } else if (trimmedComment.length > 500) {
                errors["comment"] = "Invalid format"
            }
        }
        if (errors.isNotEmpty()) {
            throw ValidationException(errors)
        }
        if (request.status != RequestStatus.PENDING) {
            throw ApiException(409, "Invalid status transition")
        }
        request.status = if (trimmedStatus == "APPROVED") RequestStatus.APPROVED else RequestStatus.REJECTED
        request.comment = if (trimmedStatus == "APPROVED") null else trimmedComment
        request.updatedAt = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS)
        return RequestDetailsDto(
            id = request.id,
            fullName = request.fullName,
            phone = request.phone,
            organization = request.organization,
            purpose = request.purpose,
            validFrom = request.validFrom.format(RequestValidation.DATE_FORMATER),
            validTo = request.validTo.format(RequestValidation.DATE_FORMATER),
            status = request.status,
            comment = request.comment,
            createdAt = request.createdAt.format(RequestValidation.DATE_FORMATER),
            updatedAt = request.updatedAt.format(RequestValidation.DATE_FORMATER),
        )
    }
}