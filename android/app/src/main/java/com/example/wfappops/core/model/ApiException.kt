package com.example.wfappops.core.model

import java.io.IOException

/** Transport failure shared by features, independent of Android and the HTTP client. */
internal class ApiException(
    val status: Int? = null,
    val serverMessage: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    val code: String? = null
) : IOException()
