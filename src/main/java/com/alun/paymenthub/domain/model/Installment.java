package com.alun.paymenthub.domain.model;

import java.math.BigDecimal;

public record Installment(int number, BigDecimal amount) {
}
