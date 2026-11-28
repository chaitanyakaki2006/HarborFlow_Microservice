package com.harborflow.gate.controller;

import com.harborflow.gate.model.GateLog;
import com.harborflow.gate.service.GateService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/gate")
@Validated
public class GateController {

    private final GateService gateService;

    public GateController(GateService gateService) {
        this.gateService = gateService;
    }

    @PostMapping("/entry")
    public ResponseEntity<GateLog> entry(
            @RequestHeader(value = "X-Auth-Role", required = false) String userRole,
            @RequestParam @NotBlank String vehicleNumber,
            @RequestParam @NotBlank String containerCode) {
        authorizeGateStaff(userRole);
        return ResponseEntity.ok(gateService.recordEntry(vehicleNumber, containerCode));
    }

    @PostMapping("/exit")
    public ResponseEntity<GateLog> exit(
            @RequestHeader(value = "X-Auth-Role", required = false) String userRole,
            @RequestParam @NotBlank String vehicleNumber,
            @RequestParam @NotBlank String containerCode) {
        authorizeGateStaff(userRole);
        return ResponseEntity.ok(gateService.recordExit(vehicleNumber, containerCode));
    }

    @GetMapping("/history/{containerCode}")
    public ResponseEntity<List<GateLog>> history(
            @RequestHeader(value = "X-Auth-Role", required = false) String userRole,
            @PathVariable @NotBlank String containerCode) {
        authorizeGateStaff(userRole);
        return ResponseEntity.ok(gateService.history(containerCode));
    }

    @PostMapping
    public ResponseEntity<GateLog> create(
            @RequestHeader(value = "X-Auth-Role", required = false) String userRole,
            @Valid @RequestBody GateLog log) {
        authorizeGateStaff(userRole);
        return ResponseEntity.status(HttpStatus.CREATED).body(gateService.create(log));
    }

    @GetMapping
    public ResponseEntity<List<GateLog>> getAll(
            @RequestHeader(value = "X-Auth-Role", required = false) String userRole) {
        authorizeGateStaff(userRole);
        return ResponseEntity.ok(gateService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<GateLog> getById(
            @RequestHeader(value = "X-Auth-Role", required = false) String userRole,
            @PathVariable Long id) {
        authorizeGateStaff(userRole);
        return ResponseEntity.ok(gateService.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<GateLog> update(
            @RequestHeader(value = "X-Auth-Role", required = false) String userRole,
            @PathVariable Long id,
            @Valid @RequestBody GateLog log) {
        authorizeGateStaff(userRole);
        return ResponseEntity.ok(gateService.update(id, log));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = "X-Auth-Role", required = false) String userRole,
            @PathVariable Long id) {
        authorizeGateStaff(userRole);
        gateService.delete(id);
        return ResponseEntity.noContent().build();
    }

    private void authorizeGateStaff(String userRole) {
        if (userRole == null || userRole.isBlank()) {
            throw new SecurityException("Missing authentication role");
        }
        if (!"GATE_STAFF".equalsIgnoreCase(userRole) && !"ADMIN".equalsIgnoreCase(userRole)) {
            throw new SecurityException("Access denied: gate operations require GATE_STAFF or ADMIN role");
        }
    }
}
