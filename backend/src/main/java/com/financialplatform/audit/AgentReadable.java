package com.financialplatform.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Permite que un token de solo lectura use este endpoint y define cómo se audita. Sin la anotación se rechaza.
 * El endpoint debe tener un único identificador en la ruta.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AgentReadable {

    String action();

    String entity();
}
