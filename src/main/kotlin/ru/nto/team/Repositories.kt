package ru.nto.team

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface StaffRepository : JpaRepository<Staff, Long> {
    fun findByCode(code: String): Staff?
}

interface PassRepository : JpaRepository<PassRequest, Long> {
    @Query("Select p from PassRequest p where p.host.id = :hostId and p.phone = :normalizedPhone AND p.status IN :statuses AND p.validFrom < :newTo AND p.validTo > :newFrom")
    fun findByHostAndPhoneAndValidFromAndValidToAndStatusIn(@Param("hostId") hostId : Long, @Param("statuses") statuses : List<RequestStatus>, @Param("normalizedPhone") normalizedPhone : String, @Param("newFrom") newFrom : LocalDateTime, @Param("newTo") newTo : LocalDateTime) : PassRequest?
    fun findByHostOrderByValidFromAsc(host: Staff): List<PassRequest>
    fun findByHostAndStatusOrderByValidFromAsc(host: Staff, status: RequestStatus): List<PassRequest>
}