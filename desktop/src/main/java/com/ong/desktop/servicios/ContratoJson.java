package com.ong.desktop.servicios;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.time.*;
import java.time.format.DateTimeParseException;

public final class ContratoJson {
    private ContratoJson() {}
    public static ObjectMapper crear() {
        JavaTimeModule fechas = new JavaTimeModule();
        fechas.addDeserializer(LocalDateTime.class, new JsonDeserializer<LocalDateTime>() {
            @Override public LocalDateTime deserialize(JsonParser p, DeserializationContext c) throws IOException {
                String valor = p.getValueAsString();
                if (valor == null) return (LocalDateTime)c.handleUnexpectedToken(LocalDateTime.class,p);
                try {
                    valor = valor.trim();
                    if (valor.length() == 10) return LocalDate.parse(valor).atStartOfDay();
                    return LocalDateTime.parse(valor.replace(' ', 'T'));
                } catch (DateTimeParseException ex) {
                    return (LocalDateTime)c.handleWeirdStringValue(LocalDateTime.class, valor, "Fecha u hora no válida");
                }
            }
        });
        fechas.addDeserializer(LocalDate.class, new JsonDeserializer<LocalDate>() {
            @Override public LocalDate deserialize(JsonParser p, DeserializationContext c) throws IOException {
                String valor = p.getValueAsString();
                if (valor == null) return (LocalDate)c.handleUnexpectedToken(LocalDate.class,p);
                try {
                    valor = valor.trim();
                    return valor.length() == 10 ? LocalDate.parse(valor) : LocalDateTime.parse(valor.replace(' ', 'T')).toLocalDate();
                } catch (DateTimeParseException ex) {
                    return (LocalDate)c.handleWeirdStringValue(LocalDate.class, valor, "Fecha no válida");
                }
            }
        });
        return new ObjectMapper().registerModule(fechas).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }
}
