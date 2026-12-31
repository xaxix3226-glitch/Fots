package com.example.domain.model

import com.squareup.moshi.JsonClass

/** Attribute values at the start of a season, to show what has gone up or down since. */
@JsonClass(generateAdapter = true)
data class AttributeBaseline(val season: Int, val values: Map<String, Double>)
