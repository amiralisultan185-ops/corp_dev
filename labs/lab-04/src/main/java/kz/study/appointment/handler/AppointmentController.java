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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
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
    @ApiResponse(responseCode = "400", description = "Invalid appointment request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Appointment business key already exists",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "415", description = "Content type must be application/json",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "500", description = "Unexpected error",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AppointmentResponse> create(@Valid @RequestBody CreateAppointmentRequest request) {
        AppointmentResponse response = AppointmentResponse.from(
                service.register(AppointmentId.newId(), request.businessKey(), request.title()));
        var location = UriComponentsBuilder.fromPath(PATH + ITEM_PATH).buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Read an appointment by UUID")
    @ApiResponse(responseCode = "200", description = "Appointment found", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid appointment UUID",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Appointment was not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "500", description = "Unexpected error",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping(ITEM_PATH)
    public AppointmentResponse get(
            @Parameter(schema = @Schema(type = "string", format = "uuid"))
            @PathVariable("id") AppointmentId id
    ) {
        return AppointmentResponse.from(service.get(id));
    }
}
