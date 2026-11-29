package com.healthconnect.laboratory.dto;

import java.math.BigDecimal;

public record TestPrice(Long testId, String testName, BigDecimal price) {}
