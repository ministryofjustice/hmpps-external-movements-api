package uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain

import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceContext
import org.springframework.data.jpa.domain.Specification
import org.springframework.transaction.annotation.Transactional
import uk.gov.justice.digital.hmpps.externalmovementsapi.tap.domain.occurrence.TemporaryAbsenceOccurrence
import java.util.UUID

interface FindOccurrenceIdsRepository {
  fun findIds(spec: Specification<TemporaryAbsenceOccurrence>): List<UUID>
}

@Transactional(readOnly = true)
class FindOccurrenceIdsRepositoryImpl : FindOccurrenceIdsRepository {
  @PersistenceContext
  internal lateinit var entityManager: EntityManager

  override fun findIds(spec: Specification<TemporaryAbsenceOccurrence>): List<UUID> {
    val cb = entityManager.criteriaBuilder
    val query = cb.createQuery(UUID::class.java)
    val root = query.from(TemporaryAbsenceOccurrence::class.java)
    query.select(root.get(TemporaryAbsenceOccurrence::id.name))
      .where(spec.toPredicate(root, query, cb))
    return entityManager.createQuery(query).resultList
  }
}
