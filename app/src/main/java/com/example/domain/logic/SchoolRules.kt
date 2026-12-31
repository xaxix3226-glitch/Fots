package com.example.domain.logic

/** The school number can be held still while its rules are being reworked. The app turns this on. */
object SchoolRules {
  @Volatile var frozen: Boolean = false

  fun next(current: Int, proposed: Int): Int = if (frozen) current else proposed
}
