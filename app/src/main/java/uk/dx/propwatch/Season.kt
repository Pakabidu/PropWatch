package uk.dx.propwatch

import java.time.LocalDate

/** Seasonal touches on the set. Pure Kotlin, so it can be tested on a plain JVM. */
object Season {
    /** Christmas decorations go up on 1 December and come down on 1 February. */
    fun christmas(date: LocalDate = LocalDate.now()): Boolean = date.monthValue == 12 || date.monthValue == 1
}
