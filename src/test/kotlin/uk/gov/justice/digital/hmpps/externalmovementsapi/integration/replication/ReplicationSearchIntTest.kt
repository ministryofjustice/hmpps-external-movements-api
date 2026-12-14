package uk.gov.justice.digital.hmpps.externalmovementsapi.integration.replication

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import uk.gov.justice.digital.hmpps.externalmovementsapi.access.Roles
import uk.gov.justice.digital.hmpps.externalmovementsapi.integration.DataGenerator.prisonCode
import uk.gov.justice.digital.hmpps.externalmovementsapi.integration.IntegrationTest
import uk.gov.justice.digital.hmpps.externalmovementsapi.integration.config.TempAbsenceAuthorisationOperations
import uk.gov.justice.digital.hmpps.externalmovementsapi.integration.config.TempAbsenceAuthorisationOperations.Companion.temporaryAbsenceAuthorisation
import uk.gov.justice.digital.hmpps.externalmovementsapi.integration.config.TempAbsenceOccurrenceOperations
import uk.gov.justice.digital.hmpps.externalmovementsapi.integration.config.TempAbsenceOccurrenceOperations.Companion.temporaryAbsenceOccurrence
import uk.gov.justice.digital.hmpps.externalmovementsapi.integration.prisonersearch.Prisoner
import uk.gov.justice.digital.hmpps.externalmovementsapi.integration.prisonregister.Prison
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.model.replication.IdSearchRequest
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.model.replication.IdSearchResponse
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ReplicationSearchIntTest(
  @Autowired taa: TempAbsenceAuthorisationOperations,
  @Autowired tao: TempAbsenceOccurrenceOperations,
) : IntegrationTest(),
  TempAbsenceAuthorisationOperations by taa,
  TempAbsenceOccurrenceOperations by tao {

  @Test
  fun `401 unauthorised without a valid token`() {
    webTestClient
      .get()
      .uri(URL_TO_TEST)
      .exchange()
      .expectStatus()
      .isUnauthorized
  }

  @ParameterizedTest
  @ValueSource(strings = [Roles.EXTERNAL_MOVEMENTS_UI, Roles.NOMIS_SYNC, Roles.SCHEDULE_CLASHES_RO, Roles.EXTERNAL_MOVEMENTS_RO, Roles.EXTERNAL_MOVEMENTS_RW])
  fun `403 forbidden without correct role`(role: String) {
    searchAppearances(searchRequest(), role).expectStatus().isForbidden
  }

  @Test
  fun `400 bad request if end is before start`() {
    (val status, val developerMessage) = searchAppearances(
      searchRequest(
        start = LocalDate.now().plusDays(1),
        end = LocalDate.now().minusDays(1),
      ),
    ).errorResponse(HttpStatus.BAD_REQUEST)
    assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST.value())
    assertThat(developerMessage).isEqualTo("Validation failure: End must be after start.")
  }

  @Test
  fun `400 bad request if prison code does not match pattern`() {
    (val status, val developerMessage) = searchAppearances(searchRequest(prisonCode = "unknown")).errorResponse(HttpStatus.BAD_REQUEST)
    assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST.value())
    assertThat(developerMessage).isEqualTo("Validation failure: Prison code should match `${Prison.PATTERN}`.")
  }

  @Test
  fun `400 bad request if person identifier does not match pattern`() {
    (val status, val developerMessage) = searchAppearances(searchRequest(personIdentifier = "unknown"))
      .errorResponse(HttpStatus.BAD_REQUEST)
    assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST.value())
    assertThat(developerMessage).isEqualTo("Validation failure: Person identifier should match `${Prisoner.PATTERN}`.")
  }

  @Test
  fun `200 ok - returns empty when no appearances match`() {
    val request = searchRequest(start = LocalDate.now().minusDays(90), end = LocalDate.now().minusDays(60))
    val res = searchAppearances(request).successResponse<IdSearchResponse>()
    assertThat(res.content).isEmpty()
  }

  @Test
  fun `can find ids for date range`() {
    val start = LocalDate.now().plusDays(60)
    val end = start.plusDays(6)
    val appearances = (0..8).map {
      val startDateTime = LocalDateTime.of(start.minusDays(1).plusDays(it.toLong()), LocalTime.of(10, 0))
      val auth = givenTemporaryAbsenceAuthorisation(temporaryAbsenceAuthorisation())
      givenTemporaryAbsenceOccurrence(temporaryAbsenceOccurrence(auth, start = startDateTime, end = startDateTime.plusHours(4)))
    }
    val request = searchRequest(start = start, end = end)
    val res = searchAppearances(request).successResponse<IdSearchResponse>()
    assertThat(res.content).hasSize(7)
    assertThat(res.content.map { it.id }).containsExactlyElementsOf(appearances.subList(1, 8).map { it.id })
  }

  @Test
  fun `can find ids by person identifier`() {
    val personToFind = givenPersonSummary(personSummary())
    val authToFind = givenTemporaryAbsenceAuthorisation(temporaryAbsenceAuthorisation(personIdentifier = personToFind.identifier))
    val toFind = givenTemporaryAbsenceOccurrence(temporaryAbsenceOccurrence(authToFind))
    val personNotFound = givenPersonSummary(personSummary())
    val authNotFound = givenTemporaryAbsenceAuthorisation(temporaryAbsenceAuthorisation(personIdentifier = personNotFound.identifier))
    givenTemporaryAbsenceOccurrence(temporaryAbsenceOccurrence(authNotFound))

    val res =
      searchAppearances(searchRequest(personIdentifier = personToFind.identifier)).successResponse<IdSearchResponse>()
    assertThat(res.content).hasSize(1)
    assertThat(res.content.single().id).isEqualTo(toFind.id)
  }

  @Test
  fun `can find ids by prisonCode`() {
    val prisonCode = prisonCode()
    val otherPrisonCode = prisonCode()
    val authToFind = givenTemporaryAbsenceAuthorisation(temporaryAbsenceAuthorisation(prisonCode = prisonCode))
    val toFind = givenTemporaryAbsenceOccurrence(temporaryAbsenceOccurrence(authToFind))
    val authNotFound = givenTemporaryAbsenceAuthorisation(temporaryAbsenceAuthorisation(prisonCode = otherPrisonCode))
    givenTemporaryAbsenceOccurrence(temporaryAbsenceOccurrence(authNotFound))

    val res = searchAppearances(searchRequest(prisonCode = prisonCode)).successResponse<IdSearchResponse>()
    assertThat(res.content).hasSize(1)
    assertThat(res.content.single().id).isEqualTo(toFind.id)
  }

  private fun searchRequest(
    start: LocalDate = LocalDate.now().minusDays(5),
    end: LocalDate = LocalDate.now().plusDays(10),
    prisonCode: String? = null,
    personIdentifier: String? = null,
  ) = IdSearchRequest(start, end, prisonCode, personIdentifier)

  private fun searchAppearances(
    request: IdSearchRequest,
    role: String? = Roles.SCHEDULE_REPLICATION_RO,
  ) = webTestClient
    .get()
    .uri { builder ->
      builder.path(URL_TO_TEST)
        .queryParam("start", request.start)
        .queryParam("end", request.end)

      request.prisonCode?.also { builder.queryParam("prisonCode", it) }
      request.personIdentifier?.also { builder.queryParam("personIdentifier", it) }

      builder.build()
    }
    .headers(setAuthorisation(username = DEFAULT_USERNAME, roles = listOfNotNull(role)))
    .exchange()

  companion object {
    const val URL_TO_TEST = "/schedule-replication/temporary-absence-ids"
  }
}
