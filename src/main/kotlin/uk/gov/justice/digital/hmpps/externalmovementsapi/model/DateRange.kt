package uk.gov.justice.digital.hmpps.externalmovementsapi.model

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit.DAYS
import kotlin.properties.Delegates
import kotlin.reflect.KClass

interface DateRange {
  val start: LocalDate
  val end: LocalDate
}

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [DaysBetweenValidator::class])
annotation class ValidDateRange(
  val daysBetween: Int,
  val message: String = "Invalid date range",
  val groups: Array<KClass<*>> = [],
  val payload: Array<KClass<out Any>> = [],
)

class DaysBetweenValidator : ConstraintValidator<ValidDateRange, StartAndEnd<*>> {
  private var daysBetween by Delegates.notNull<Int>()

  override fun initialize(constraintAnnotation: ValidDateRange) {
    daysBetween = constraintAnnotation.daysBetween
  }

  override fun isValid(request: StartAndEnd<*>, context: ConstraintValidatorContext): Boolean = with(request) {
    return start == null &&
      end == null ||
      !(start == null || end == null) &&
      when (start) {
        is LocalDate -> DAYS.between(start as LocalDate, end as LocalDate) <= daysBetween
        is LocalDateTime -> Duration.between(start, end).toDays() <= daysBetween
        else -> throw UnsupportedOperationException("${start!!::class.simpleName} is not supported by this validator")
      }
  }
}
