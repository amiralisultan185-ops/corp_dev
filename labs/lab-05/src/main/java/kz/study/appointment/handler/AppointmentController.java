package kz.study.appointment.handler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import kz.study.appointment.domain.AppointmentId;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequestMapping(path = AppointmentController.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class AppointmentController {
    static final String PATH = "/api/v1/appointments";
    private static final String ITEM_PATH = "/{id}";

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @Operation(summary = "Register an appointment")
    @ApiResponse(responseCode = "201", description = "Appointment created", useReturnTypeSchema = true,
            headers = @Header(name = "Location", description = "URI of the appointment",
                    schema = @Schema(type = "string", format = "uri-reference")))
    @ApiResponse(responseCode = "401", description = "Valid token required",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "400", description = "Invalid appointment request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Appointment business key already exists",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "415", description = "Content type must be application/json",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "500", description = "Unexpected error",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AppointmentResponse> create(@Valid @RequestBody CreateAppointmentRequest request,
                                                      Authentication authentication) {
        var id = AppointmentId.newId();
        var appointment = request.serviceId() == null
                ? service.request(id, request.businessKey(), request.title(), authentication.getName())
                : service.requestLegalService(id, request.businessKey(), request.serviceId(), authentication.getName());
        AppointmentResponse response = AppointmentResponse.from(appointment);
        var location = UriComponentsBuilder.fromPath(PATH + ITEM_PATH).buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Read an appointment by UUID")
    @ApiResponse(responseCode = "200", description = "Appointment found", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Valid token required",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "400", description = "Invalid appointment UUID",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Appointment was not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "500", description = "Unexpected error",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping(ITEM_PATH)
    public AppointmentResponse get(
            @Parameter(schema = @Schema(type = "string", format = "uuid"))
            @PathVariable("id") AppointmentId id, Authentication authentication
    ) {
        var appointment = service.getFor(id, authentication.getName(), staff(authentication));
        return appointment.status() instanceof kz.study.appointment.domain.AppointmentStatus.Rejected
                ? AppointmentResponse.rejected(appointment, service.rejectionReason(id)) : AppointmentResponse.from(appointment);
    }

    @Operation(summary = "Client's own appointments, or the employee's incoming request queue")
    @GetMapping
    public java.util.List<AppointmentSummary> list(Authentication authentication) {
        return service.listFor(authentication.getName(), staff(authentication));
    }

    private boolean staff(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(role ->
                role.getAuthority().equals("ROLE_STAFF") || role.getAuthority().equals("ROLE_ADMIN"));
    }

    @Operation(summary = "Reject a requested appointment with a reason (STAFF only)")
    @ApiResponse(responseCode = "200", description = "Rejected with reason")
    @ApiResponse(responseCode = "400", description = "Reason is required, maximum 500 characters")
    @ApiResponse(responseCode = "401", description = "Valid token required")
    @ApiResponse(responseCode = "403", description = "Staff role required")
    @ApiResponse(responseCode = "404", description = "Appointment not found")
    @ApiResponse(responseCode = "409", description = "Appointment is no longer requested")
    @PostMapping(path = ITEM_PATH + "/reject", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AppointmentResponse reject(@PathVariable("id") AppointmentId id,
                                      @Valid @RequestBody RejectAppointmentRequest request, Authentication authentication) {
        return AppointmentResponse.rejected(service.reject(id, request.reason(), authentication.getName()), request.reason().trim());
    }

    @Operation(summary = "Delete your own requested or rejected appointment (CLIENT only)")
    @ApiResponse(responseCode = "204", description = "Removed from active appointments")
    @ApiResponse(responseCode = "401", description = "Valid token required")
    @ApiResponse(responseCode = "403", description = "Client role required")
    @ApiResponse(responseCode = "404", description = "Appointment not found")
    @ApiResponse(responseCode = "409", description = "Confirmed or completed appointments cannot be deleted")
    @DeleteMapping(ITEM_PATH)
    public ResponseEntity<Void> delete(@PathVariable("id") AppointmentId id, Authentication authentication) {
        service.deleteOwn(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Confirm a REQUESTED appointment (STAFF only)",
            description = "Commits CONFIRMED before notifying. Notification failure preserves 200; repeated confirmation does not notify again.")
    @ApiResponse(responseCode = "200", description = "CONFIRMED, including a repeat or notification failure", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid UUID",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Valid token required",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = "Not allowed for your role",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Appointment not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Policy forbids this status change",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping(ITEM_PATH + "/confirm")
    public AppointmentResponse confirm(
            @Parameter(schema = @Schema(type = "string", format = "uuid"))
            @PathVariable("id") AppointmentId id, Authentication authentication) {
        return AppointmentResponse.from(service.confirm(id, authentication.getName()));
    }
}
