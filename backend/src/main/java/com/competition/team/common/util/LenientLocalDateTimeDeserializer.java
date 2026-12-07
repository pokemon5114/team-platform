package com.competition.team.common.util;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 宽容的 LocalDateTime 反序列化器:
 * 同时兼容 "yyyy-MM-dd HH:mm:ss" 与 ISO-8601 "yyyy-MM-dd'T'HH:mm:ss"
 */
public class LenientLocalDateTimeDeserializer extends JsonDeserializer<LocalDateTime> {

    private static final DateTimeFormatter SPACE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Override
    public Class<?> handledType() {
        return LocalDateTime.class;
    }

    @Override
    public LocalDateTime deserialize(JsonParser p, DeserializationContext ctx) throws IOException {
        String text = p.getText();
        if (text == null || text.isBlank()) {
            return null;
        }
        String value = text.trim();
        try {
            if (value.length() > 10 && (value.charAt(10) == 'T' || value.charAt(10) == 't')) {
                return LocalDateTime.parse(value, ISO);
            }
            if (value.length() == 10) {
                return LocalDateTime.parse(value + "T00:00:00", ISO);
            }
            return LocalDateTime.parse(value, SPACE);
        } catch (Exception e) {
            throw new IOException("无法解析日期时间: " + value, e);
        }
    }
}
