package ru.nto.team

import jakarta.persistence.Column
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import java.time.LocalDateTime

// TODO: implement the exact response DTOs from specification §5.5 (Long IDs, null fields, dates).
class ProfileDto(
    val name: String,
)
class RequestListDto(
    val id: Long,
    val fullName: String,
    val validFrom: String,
    val validTo: String,
    val status: RequestStatus
)
class RequestDetailsDto(
    val id: Long,
    val fullName: String,
    val phone: String,
    val organization: String?,
    val purpose: String,
    val validFrom: String,
    val validTo: String,
    val status: RequestStatus,
    val comment: String?,
    val createdAt: String,
    val updatedAt: String,
)
