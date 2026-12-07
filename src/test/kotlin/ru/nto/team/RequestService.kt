package ru.nto.team

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentMatchers.any
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class RequestServiceTest {

    @Mock
    private lateinit var staffRepository: StaffRepository

    @Mock
    private lateinit var passRepository: PassRepository

    private lateinit var clock: Clock
    private lateinit var service: RequestService

    private val fixedTime = LocalDateTime.of(2026, 12, 8, 12, 0, 0)
    private val testStaff = Staff(id = 1, code = "1111", fullName = "Иванов Иван Иванович")

    // Корректные тестовые данные
    private val validBody = CreateRequestBody(
        fullName = "Петров Пётр Петрович",
        phone = "+79991112233",
        purpose = "Деловая встреча",
        validFrom = "2026-12-10T10:00:00",
        validTo = "2026-12-10T12:00:00"
    )

    @BeforeEach
    fun setUp() {
        clock = Clock.fixed(fixedTime.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
        service = RequestService(staffRepository, passRepository, clock)
    }

    // --- create ---

    @Test
    fun `create - успешное создание заявки`() {
        `when`(staffRepository.findByCode("1111")).thenReturn(testStaff)
        `when`(passRepository.findByHostAndPhoneAndValidFromAndValidToAndStatusIn(
            any(), any(), any(), any(), any()
        )).thenReturn(null)
        `when`(passRepository.save(any())).thenAnswer { it.arguments[0] }

        val result = service.create("1111", validBody)

        assertEquals(RequestStatus.PENDING, result.status)
        assertEquals("Петров Пётр Петрович", result.fullName)
        assertEquals("+79991112233", result.phone)
    }

    @Test
    fun `create - неверный формат кода`() {
        val ex = assertThrows<ApiException> { service.create("12", validBody) }
        assertEquals(400, ex.status)
    }

    @Test
    fun `create - неизвестный сотрудник`() {
        `when`(staffRepository.findByCode("9999")).thenReturn(null)
        val ex = assertThrows<ApiException> { service.create("9999", validBody) }
        assertEquals(401, ex.status)
    }

    @Test
    fun `create - дубликат заявки`() {
        `when`(staffRepository.findByCode("1111")).thenReturn(testStaff)
        `when`(passRepository.findByHostAndPhoneAndValidFromAndValidToAndStatusIn(
            any(), any(), any(), any(), any()
        )).thenReturn(PassRequest(
            host = testStaff, fullName = "Другой", phone = "+79991112233",
            organization = null, purpose = "Другая",
            validFrom = fixedTime, validTo = fixedTime,
            status = RequestStatus.PENDING, comment = null,
            createdAt = fixedTime, updatedAt = fixedTime
        ))

        val ex = assertThrows<ApiException> { service.create("1111", validBody) }
        assertEquals(409, ex.status)
        assertEquals("Duplicate request", ex.message)
    }

    @Test
    fun `create - невалидный телефон`() {
        val body = validBody.copy(phone = "+7999")
        `when`(staffRepository.findByCode("1111")).thenReturn(testStaff)

        val ex = assertThrows<ValidationException> { service.create("1111", body) }
        assertTrue(ex.errors.containsKey("phone"))
    }

    @Test
    fun `create - невалидное имя`() {
        val body = validBody.copy(fullName = "Иван")
        `when`(staffRepository.findByCode("1111")).thenReturn(testStaff)

        val ex = assertThrows<ValidationException> { service.create("1111", body) }
        assertTrue(ex.errors.containsKey("fullName"))
    }

    @Test
    fun `create - невалидная цель`() {
        val body = validBody.copy(purpose = "Вст")
        `when`(staffRepository.findByCode("1111")).thenReturn(testStaff)

        val ex = assertThrows<ValidationException> { service.create("1111", body) }
        assertTrue(ex.errors.containsKey("purpose"))
    }

    @Test
    fun `create - невалидные даты`() {
        val body = validBody.copy(validFrom = "2026-12-10T12:00:00", validTo = "2026-12-10T10:00:00")
        `when`(staffRepository.findByCode("1111")).thenReturn(testStaff)

        val ex = assertThrows<ValidationException> { service.create("1111", body) }
        assertTrue(ex.errors.containsKey("validTo"))
    }

    @Test
    fun `create - null поля не вызывают NPE`() {
        val body = CreateRequestBody(
            fullName = null,
            phone = null,
            purpose = null,
            validFrom = null,
            validTo = null
        )
        `when`(staffRepository.findByCode("1111")).thenReturn(testStaff)

        // Должен бросить ValidationException, а не NPE
        val ex = assertThrows<ValidationException> { service.create("1111", body) }
        assertTrue(ex.errors.isNotEmpty())
    }

    // --- cancel ---

    @Test
    fun `cancel - успешная отмена`() {
        `when`(staffRepository.findByCode("1111")).thenReturn(testStaff)
        val request = PassRequest(
            id = 1, host = testStaff, status = RequestStatus.PENDING,
            fullName = "Тестов", phone = "+79991112233", organization = null,
            purpose = "Встреча", validFrom = fixedTime, validTo = fixedTime,
            createdAt = fixedTime, updatedAt = fixedTime, comment = null
        )
        `when`(passRepository.findById(1)).thenReturn(Optional.of(request))

        val result = service.cancel("1111", 1)
        assertEquals(RequestStatus.CANCELLED, result.status)
    }

    @Test
    fun `cancel - запрещенный переход`() {
        `when`(staffRepository.findByCode("1111")).thenReturn(testStaff)
        val request = PassRequest(
            id = 1, host = testStaff, status = RequestStatus.CANCELLED,
            fullName = "Тестов", phone = "+79991112233", organization = null,
            purpose = "Встреча", validFrom = fixedTime, validTo = fixedTime,
            createdAt = fixedTime, updatedAt = fixedTime, comment = null
        )
        `when`(passRepository.findById(1)).thenReturn(Optional.of(request))

        val ex = assertThrows<ApiException> { service.cancel("1111", 1) }
        assertEquals(409, ex.status)
    }

    // --- decide ---

    @Test
    fun `decide - успешное одобрение`() {
        val request = PassRequest(
            id = 1, host = testStaff, status = RequestStatus.PENDING,
            fullName = "Тестов", phone = "+79991112233", organization = null,
            purpose = "Встреча", validFrom = fixedTime, validTo = fixedTime,
            createdAt = fixedTime, updatedAt = fixedTime, comment = null
        )
        `when`(passRepository.findById(1)).thenReturn(Optional.of(request))

        val body = DecisionBody(status = "APPROVED", comment = "Ок")
        val result = service.decide(1, body)

        assertEquals(RequestStatus.APPROVED, result.status)
        assertNull(result.comment)
    }

    @Test
    fun `decide - отклонение без комментария`() {
        val request = PassRequest(
            id = 1, host = testStaff, status = RequestStatus.PENDING,
            fullName = "Тестов", phone = "+79991112233", organization = null,
            purpose = "Встреча", validFrom = fixedTime, validTo = fixedTime,
            createdAt = fixedTime, updatedAt = fixedTime, comment = null
        )
        `when`(passRepository.findById(1)).thenReturn(Optional.of(request))

        val body = DecisionBody(status = "REJECTED", comment = null)
        val ex = assertThrows<ValidationException> { service.decide(1, body) }
        assertTrue(ex.errors.containsKey("comment"))
    }
}