package kz.study.appointment.handler;

import java.util.List;

public record MeResponse(String username, List<String> authorities) {
}
