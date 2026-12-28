package com.financialplatform.shared;

/** El recurso no existe o es de otro tenant; la respuesta no distingue los casos. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
