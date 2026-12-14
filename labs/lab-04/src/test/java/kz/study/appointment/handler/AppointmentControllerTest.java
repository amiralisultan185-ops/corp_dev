package kz.study.appointment.handler;

import kz.study.appointment.config.Application;
import kz.study.appointment.domain.Appointment;
import kz.study.appointment.domain.AppointmentId;
import kz.study.appointment.domain.AppointmentNotFound;
import kz.study.appointment.domain.AppointmentStatus;
import kz.study.appointment.domain.DuplicateAppointment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AppointmentController.class)
@ContextConfiguration(classes = Application.class)
class AppointmentControllerTest {
    private static final String PATH = "/api/v1/appointments";
    private static final AppointmentId ID = AppointmentId.parse("be5df96a-5793-460e-9a6c-b8300ed57112");
    private static final String KEY = "APT-1042";
    private static final String TITLE = "First visit";
    private static final String JSON = """
            {"businessKey":"APT-1042","title":"First visit"}
            """;

    @Autowired private MockMvc mvc;
    @MockitoBean private AppointmentService service;

    @Test
    void createsAppointmentWithLocationAndInitialStatus() throws Exception {
        String title = "x".repeat(120);
        when(service.register(any(AppointmentId.class), eq(KEY), eq(title)))
                .thenReturn(new Appointment(ID, KEY, new AppointmentStatus.Requested(), title));

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"businessKey":"APT-1042","title":"%s"}
                                """.formatted(title)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", PATH + "/" + ID.value()))
                .andExpect(jsonPath("$", aMapWithSize(4)))
                .andExpect(jsonPath("$.id").value(ID.value().toString()))
                .andExpect(jsonPath("$.businessKey").value(KEY))
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.title").value(title));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejectsBlankTitleBeforeCallingService(String title) throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .header("X-Correlation-Id", "lab-04-check")
                        .content("""
                                {"businessKey":"APT-1042","title":"%s"}
                                """.formatted(title)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("title must not be blank"))
                .andExpect(jsonPath("$.correlationId").value("lab-04-check"));

        verifyNoInteractions(service);
    }

    @Test
    void rejectsBlankBusinessKey() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"businessKey":"","title":"First visit"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("businessKey must not be blank"));

        verifyNoInteractions(service);
    }

    @Test
    void rejectsTitleLongerThan120() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"businessKey":"APT-1042","title":"%s"}
                                """.formatted("x".repeat(121))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("title size must be between 0 and 120"));

        verifyNoInteractions(service);
    }

    @Test
    void readsAppointmentById() throws Exception {
        when(service.get(ID)).thenReturn(new Appointment(ID, KEY, new AppointmentStatus.Confirmed(), TITLE));

        mvc.perform(get(PATH + "/{id}", ID.value()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.value().toString()))
                .andExpect(jsonPath("$.businessKey").value(KEY))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.title").value(TITLE));
    }

    @Test
    void returnsNotFoundForMissingUuid() throws Exception {
        when(service.get(ID)).thenThrow(new AppointmentNotFound(ID));

        mvc.perform(get(PATH + "/{id}", ID.value()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @ParameterizedTest
    @ValueSource(strings = {KEY, "1-1-1-1-1"})
    void rejectsNonUuidPath(String id) throws Exception {
        mvc.perform(get(PATH + "/{id}", id))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("id must be a UUID"));

        verifyNoInteractions(service);
    }

    @Test
    void returnsConflictForDuplicateBusinessKey() throws Exception {
        when(service.register(any(AppointmentId.class), eq(KEY), eq(TITLE)))
                .thenThrow(new DuplicateAppointment(KEY, null));

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.code").value("DUPLICATE"));
    }

    @Test
    void rejectsMalformedJsonAndGeneratesCorrelationId() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .header("X-Correlation-Id", " ")
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("body must be JSON"))
                .andExpect(jsonPath("$.correlationId", matchesPattern(
                        "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")));

        verifyNoInteractions(service);
    }

    @Test
    void rejectsUnsupportedContentType() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.TEXT_PLAIN).content(JSON))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED"));

        verifyNoInteractions(service);
    }

    @Test
    void hidesUnexpectedExceptionDetails() throws Exception {
        when(service.get(ID)).thenThrow(new IllegalStateException("internal details"));

        mvc.perform(get(PATH + "/{id}", ID.value())
                        .header("X-Correlation-Id", "lab-04-unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.code").value("INTERNAL"))
                .andExpect(jsonPath("$.message").value("unexpected error"))
                .andExpect(jsonPath("$.correlationId").value("lab-04-unexpected"));
    }
}
