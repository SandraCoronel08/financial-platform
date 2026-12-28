package com.financialplatform.fraud;

import java.math.BigDecimal;

/**
 * Actividad previa de la cuenta, sin contar la transacción evaluada.
 *
 * @param averageDebit  null si no hay débitos
 * @param recent        movimientos dentro de la ventana de velocidad
 * @param withCountry   movimientos que informan país
 * @param inSameCountry movimientos en el país de la transacción evaluada
 * @param nearLimit     movimientos del mismo sentido justo por debajo del límite, en su ventana
 */
record AccountActivity(long debits, BigDecimal averageDebit, long recent, long withCountry, long inSameCountry,
                       long nearLimit) {
}
