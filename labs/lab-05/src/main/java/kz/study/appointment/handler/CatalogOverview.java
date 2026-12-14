package kz.study.appointment.handler;

public record CatalogOverview(long services, long publishedServices, long appointments,
                              long requested, long confirmed, long rejected) { }
