package kz.study.appointment.handler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import kz.study.appointment.domain.LegalService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class LegalCatalogController {
    private final LegalCatalogService service;

    public LegalCatalogController(LegalCatalogService service) { this.service = service; }

    @Operation(summary = "Public catalog of fictional legal services; prices are demonstration values")
    @GetMapping("/api/v1/catalog")
    public List<LegalService> catalog() { return service.published(); }

    @Operation(summary = "All catalog services, including hidden entries (ADMIN only)")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/api/v1/admin/catalog")
    public List<LegalService> all() { return service.all(); }

    @Operation(summary = "Publish or hide a catalog service (ADMIN only)")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/api/v1/admin/catalog/{id}/publication")
    public LegalService publication(@PathVariable String id, @Valid @RequestBody PublicationRequest request) {
        return service.publish(id, request.published());
    }

    @Operation(summary = "Catalog and appointment counters (ADMIN only)")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/api/v1/admin/overview")
    public CatalogOverview overview() { return service.overview(); }

    public record PublicationRequest(@NotNull Boolean published) { }
}
