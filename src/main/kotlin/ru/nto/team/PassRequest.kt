package ru.nto.team

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.LocalDateTime

@Entity
@Table(name = "pass_request")
class PassRequest(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne
    @JoinColumn(name = "host_id")
    var host: Staff,

    @Column(name = "full_name")
    var fullName: String,
    var phone: String,
    var organization: String?,
    var purpose: String,

    @Column(name = "valid_from")
    var validFrom: LocalDateTime,

    @Column(name = "valid_to")
    var validTo: LocalDateTime,

    @Enumerated(EnumType.STRING)
    var status: RequestStatus,
    var comment: String?,

    @Column(name = "created_at")
    var createdAt: LocalDateTime,

    @Column(name = "updated_at")
    var updatedAt: LocalDateTime,
)
