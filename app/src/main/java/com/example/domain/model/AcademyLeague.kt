package com.example.domain.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AcademyLeague(
  val clubId: String,
  val season: Int,
  val table: List<LeagueTableEntry>,
)
