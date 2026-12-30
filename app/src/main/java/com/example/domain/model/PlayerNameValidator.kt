package com.example.domain.model

sealed interface NameValidationResult {
  data class Valid(val trimmedName: String) : NameValidationResult
  data object TooShort : NameValidationResult
  data object TooLong : NameValidationResult
  data object InvalidCharacters : NameValidationResult
  data object MissingLetter : NameValidationResult
}

object PlayerNameValidator {
  const val MIN_LENGTH: Int = 2
  const val MAX_LENGTH: Int = 30
  const val MIN_PART_LENGTH: Int = 1
  const val MAX_PART_LENGTH: Int = 20

  fun validate(raw: String): NameValidationResult =
    validateBounds(raw, MIN_LENGTH, MAX_LENGTH)

  fun validatePart(raw: String): NameValidationResult =
    validateBounds(raw, MIN_PART_LENGTH, MAX_PART_LENGTH)

  private fun validateBounds(raw: String, minLength: Int, maxLength: Int): NameValidationResult {
    val trimmed = raw.trim()
    if (trimmed.length < minLength) return NameValidationResult.TooShort
    if (trimmed.length > maxLength) return NameValidationResult.TooLong
    if (trimmed.any { !isAllowedCharacter(it) }) {
      return NameValidationResult.InvalidCharacters
    }
    if (trimmed.none { it.isLetter() }) {
      return NameValidationResult.MissingLetter
    }
    return NameValidationResult.Valid(trimmed)
  }

  private fun isAllowedCharacter(ch: Char): Boolean =
    ch.isLetter() || ch == ' ' || ch == '-' || ch == '\'' || ch == '\u2019'
}
