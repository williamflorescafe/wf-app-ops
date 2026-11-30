package com.example.wfappops.orders.model

internal data class ClosureReadiness(
    val orderId: String,
    val version: Long,
    val canClose: Boolean,
    val blockers: List<String>
)
