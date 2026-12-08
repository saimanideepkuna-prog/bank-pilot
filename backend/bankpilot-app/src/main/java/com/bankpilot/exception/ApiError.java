package com.bankpilot.exception;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "Error")
public record ApiError(String code, String message) {
}
