package com.alun.paymenthub.infrastructure.adapter.in.web;

import com.alun.paymenthub.domain.model.Tenant;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Allows case-insensitive X-Tenant-Id header values (e.g. "alura" or "ALURA").
 */
@Component
public class TenantHeaderConverter implements Converter<String, Tenant> {

    @Override
    public Tenant convert(String source) {
        return Tenant.valueOf(source.trim().toUpperCase(Locale.ROOT));
    }
}
