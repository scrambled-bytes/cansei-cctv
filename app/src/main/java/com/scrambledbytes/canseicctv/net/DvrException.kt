package com.scrambledbytes.canseicctv.net

enum class DvrErrorKind {
    AUTH,
    UNREACHABLE,
    TIMEOUT,
    NOT_SUPPORTED,
    HTTP,
    PARSE,
    SEARCH,
    CONFIG,
    UNKNOWN,
}

class DvrException(
    message: String,
    val kind: DvrErrorKind = DvrErrorKind.UNKNOWN,
    val httpCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)
