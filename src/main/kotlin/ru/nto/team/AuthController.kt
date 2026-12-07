package ru.nto.team

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class AuthController(private val staffRepository: StaffRepository) {
    @GetMapping("/{code}/auth")
    fun getAuth(@PathVariable code: String): ResponseEntity<Map<String, Any?>> {
        if (!code.matches(Regex("^[A-Za-z0-9]{4}$"))) {
            return ResponseEntity.status(400).body(mapOf("error" to "Invalid code format"))
        }
        val staff = staffRepository.findByCode(code)
        if (staff == null) {
            return ResponseEntity.status(401).body(mapOf("error" to "Unauthorized"))
        }
        return ResponseEntity.ok(mapOf("name" to staff.fullName))
    }
}