package com.example.data.model

data class Station(
    val code: String,
    val name: String,
    val index: Int
) {
    val displayLabel: String get() = "$code · $name"
}
