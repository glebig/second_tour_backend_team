package ru.nto.team

import org.springframework.web.bind.annotation.*

// TODO: decision behavior. The admin-key check is already protected infrastructure.
@RestController
@RequestMapping("/api/admin/requests")
class AdminRequestController(private val service: RequestService) {
    @PatchMapping("/{id}")
    fun decide(@PathVariable id: Long, @RequestBody body: DecisionBody) = service.decide(id, body)
}