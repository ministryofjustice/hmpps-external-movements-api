package uk.gov.justice.digital.hmpps.externalmovementsapi.tap.service.replication

import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.occurrence.TemporaryAbsenceOccurrence
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.occurrence.TemporaryAbsenceOccurrenceRepository
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.occurrence.occurrenceMatchesPrisonCode
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.occurrence.occurrenceOverlapsDateRange
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.occurrence.occurrencePersonIdentifierIn
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.occurrence.occurrenceStatusCodeIn
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.referencedata.OccurrenceStatus.Code.COMPLETED
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.referencedata.OccurrenceStatus.Code.EXPIRED
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.referencedata.OccurrenceStatus.Code.IN_PROGRESS
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.referencedata.OccurrenceStatus.Code.OVERDUE
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.referencedata.OccurrenceStatus.Code.SCHEDULED
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.model.replication.IdResponse
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.model.replication.IdSearchRequest
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.model.replication.IdSearchResponse

@Service
class FindIds(private val repository: TemporaryAbsenceOccurrenceRepository) {
  fun matching(request: IdSearchRequest): IdSearchResponse {
    val ids = repository.findIds(request.asSpecification()).map { IdResponse(it) }
    return IdSearchResponse(ids)
  }

  private fun IdSearchRequest.asSpecification(): Specification<TemporaryAbsenceOccurrence> = listOfNotNull(
    occurrenceOverlapsDateRange(start, end),
    occurrenceStatusCodeIn(setOf(SCHEDULED, IN_PROGRESS, OVERDUE, COMPLETED, EXPIRED)),
    personIdentifier?.let { occurrencePersonIdentifierIn(linkedSetOf(personIdentifier)) },
    prisonCode?.let { occurrenceMatchesPrisonCode(prisonCode) },
  ).reduce(Specification<TemporaryAbsenceOccurrence>::and)
}
