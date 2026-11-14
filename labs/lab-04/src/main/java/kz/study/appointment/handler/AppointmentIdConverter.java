package kz.study.appointment.handler;

import kz.study.appointment.domain.AppointmentId;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

@Component
class AppointmentIdConverter implements Converter<String, AppointmentId> {
    @Override
    public AppointmentId convert(String source) {
        return AppointmentId.parse(source);
    }
}
