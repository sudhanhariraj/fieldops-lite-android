package com.harid.fieldopslite.core.common

/** Pure Kotlin outcome wrapper separating expected failures from normal control flow. */
sealed interface AppOutcome<out T, out E> {
    data class Success<out T>(val value: T) : AppOutcome<T, Nothing>

    data class Failure<out E>(val error: E) : AppOutcome<Nothing, E>
}
