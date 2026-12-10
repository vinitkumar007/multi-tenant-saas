package com.saas.tenant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/public/tenants")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;

    @PostMapping
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest req) {
        Tenant tenant = tenantService.createTenant(
                req.getName(), req.getSubdomain(), req.getOwnerEmail());

        RegisterResponse resp = new RegisterResponse();
        resp.setId(tenant.getId());
        resp.setName(tenant.getName());
        resp.setSubdomain(tenant.getSubdomain());
        resp.setStatus(tenant.getStatus().name());

        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    // -------------------- DTOs --------------------

    @Data
    public static class RegisterRequest {
        @NotBlank @Size(min = 2, max = 100)
        private String name;

        @NotBlank @Size(min = 3, max = 40)
        @Pattern(regexp = "[a-z0-9]+", message = "lowercase letters/numbers only")
        private String subdomain;

        @NotBlank @Email
        private String ownerEmail;
    }

    @Data
    public static class RegisterResponse {
        private UUID id;
        private String name;
        private String subdomain;
        private String status;
    }
}