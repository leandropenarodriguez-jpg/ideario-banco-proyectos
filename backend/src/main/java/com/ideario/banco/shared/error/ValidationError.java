package com.ideario.banco.shared.error;

public record ValidationError(String field, String message) {
}
