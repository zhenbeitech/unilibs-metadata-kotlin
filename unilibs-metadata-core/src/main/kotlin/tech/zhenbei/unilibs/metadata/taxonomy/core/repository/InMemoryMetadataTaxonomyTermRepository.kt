package tech.zhenbei.unilibs.metadata.taxonomy.core.repository

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy
import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyTerm

import java.util.Optional
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * In-memory term repository used until database persistence is wired (tests / local fallback).
 */
class InMemoryMetadataTaxonomyTermRepository : MetadataTaxonomyTermRepository {
    private val terms: MutableMap<Long, MetadataTaxonomyTerm> = ConcurrentHashMap()
    private val sequence = AtomicLong(1L)

    /**
     * Single-threaded reference store; no database transaction semantics.
     */
    override fun lockTree(enterpriseId: Long?, taxonomy: MetadataTaxonomy?) {
    }

    override fun save(term: MetadataTaxonomyTerm): MetadataTaxonomyTerm {
        if (term.id == null) {
            term.id = sequence.getAndIncrement()
        }
        if (term.uuid == null) {
            term.uuid = UUID.randomUUID().toString()
        }
        terms[term.id!!] = term
        return term
    }

    override fun update(term: MetadataTaxonomyTerm) {
        terms[term.id!!] = term
    }

    override fun deleteById(termId: Long?) {
        terms.remove(termId)
    }

    override fun findById(termId: Long?): Optional<MetadataTaxonomyTerm> {
        return Optional.ofNullable(terms[termId])
    }

    override fun findByUuid(enterpriseId: Long?, uuid: String?): Optional<MetadataTaxonomyTerm> {
        if (uuid == null || uuid.isBlank()) {
            return Optional.empty()
        }
        return Optional.ofNullable(terms.values.stream()
            .filter { term -> uuid == term.uuid }
            .filter { term -> enterpriseId == null || enterpriseId == term.enterpriseId }
            .findFirst().orElse(null))
    }

    override fun findByIds(termIds: Collection<Long>?): List<MetadataTaxonomyTerm> {
        if (termIds == null || termIds.isEmpty()) {
            return listOf()
        }
        return termIds
            .map { terms[it] }
            .filterNotNull()
    }

    override fun existsByParentId(parentId: Long?): Boolean {
        if (parentId == null) {
            return false
        }
        return terms.values.any { term -> parentId == term.parentId }
    }

    override fun query(enterpriseId: Long?, criteria: MetadataTaxonomyTermCriteria?): List<MetadataTaxonomyTerm> {
        if (criteria == null) {
            return terms.values.stream()
                .filter { term -> enterpriseId == null || enterpriseId == term.enterpriseId }
                .toList()
        }
        val q = if (criteria.q == null || criteria.q.isBlank()) null else criteria.q.lowercase()
        return terms.values.stream()
            .filter { term -> enterpriseId == null || enterpriseId == term.enterpriseId }
            .filter { term -> criteria.taxonomy == null || criteria.taxonomy == term.taxonomy }
            .filter { term -> criteria.category == null || criteria.category == term.category }
            .filter { term -> criteria.scope == null || criteria.scope == term.scope }
            .filter { term -> criteria.ownerIdentityUuid == null || criteria.ownerIdentityUuid == term.ownerIdentityUuid }
            .filter { term -> criteria.parentId == null || criteria.parentId == term.parentId }
            .filter { term -> val name = term.name; q == null || (name != null && name.lowercase().contains(q!!)) }
            .toList()
    }
}
