package tech.zhenbei.unilibs.metadata.taxonomy.core.repository

import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyRelationEntity

import java.util.Optional
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * In-memory relation repository used until database persistence is wired (tests / local fallback).
 */
class InMemoryMetadataTaxonomyRelationRepository : MetadataTaxonomyRelationRepository {
    private val relations: MutableMap<Long, MetadataTaxonomyRelationEntity> = ConcurrentHashMap()
    private val sequence = AtomicLong(1L)

    override fun lockScope(enterpriseId: Long?) {
        MetadataTaxonomyRelationScope.enterprise(enterpriseId)
    }

    /**
     * Single-threaded reference store; no database transaction semantics.
     */
    override fun lockObject(enterpriseId: Long?, objectType: String?, objectId: Long?) {
        MetadataTaxonomyRelationScope.`object`(enterpriseId, objectType, objectId)
    }

    override fun save(relation: MetadataTaxonomyRelationEntity): MetadataTaxonomyRelationEntity {
        MetadataTaxonomyRelationScope.`object`(relation.enterpriseId, relation.objectType, relation.objectId)
        MetadataTaxonomyRelationScope.term(relation.enterpriseId, relation.termId)
        if (relation.id == null) {
            relation.id = sequence.getAndIncrement()
        }
        if (relation.uuid == null) {
            relation.uuid = UUID.randomUUID().toString()
        }
        relations[relation.id!!] = relation
        return relation
    }

    override fun update(relation: MetadataTaxonomyRelationEntity) {
        MetadataTaxonomyRelationScope.`object`(relation.enterpriseId, relation.objectType, relation.objectId)
        if (relation.id == null) throw IllegalArgumentException("Missing relation identity")
        relations[relation.id!!] = relation
    }

    override fun findActive(enterpriseId: Long?, objectType: String?, objectId: Long?, termId: Long?): Optional<MetadataTaxonomyRelationEntity> {
        MetadataTaxonomyRelationScope.`object`(enterpriseId, objectType, objectId)
        MetadataTaxonomyRelationScope.term(enterpriseId, termId)
        return Optional.ofNullable(relations.values.stream()
            .filter { relation -> enterpriseId == null || enterpriseId == relation.enterpriseId }
            .filter { relation -> objectType == null || objectType == relation.objectType }
            .filter { relation -> objectId == null || objectId == relation.objectId }
            .filter { relation -> termId == null || termId == relation.termId }
            .filter { relation -> relation.unboundAt == null }
            .findFirst().orElse(null))
    }

    override fun listActiveByObject(enterpriseId: Long?, objectType: String?, objectId: Long?): List<MetadataTaxonomyRelationEntity> {
        MetadataTaxonomyRelationScope.`object`(enterpriseId, objectType, objectId)
        return relations.values.stream()
            .filter { relation -> enterpriseId == null || enterpriseId == relation.enterpriseId }
            .filter { relation -> objectType == null || objectType == relation.objectType }
            .filter { relation -> objectId == null || objectId == relation.objectId }
            .filter { relation -> relation.unboundAt == null }
            .toList()
    }

    override fun listActiveByTerm(enterpriseId: Long?, termId: Long?): List<MetadataTaxonomyRelationEntity> {
        MetadataTaxonomyRelationScope.term(enterpriseId, termId)
        if (termId == null) {
            return listOf()
        }
        return relations.values.stream()
            .filter { relation -> enterpriseId == null || enterpriseId == relation.enterpriseId }
            .filter { relation -> termId == relation.termId }
            .filter { relation -> relation.unboundAt == null }
            .toList()
    }

    override fun listActiveByTerms(enterpriseId: Long?, termIds: Collection<Long>?): List<MetadataTaxonomyRelationEntity> {
        MetadataTaxonomyRelationScope.enterprise(enterpriseId)
        if (termIds == null || termIds.isEmpty()) {
            return listOf()
        }
        return relations.values.stream()
            .filter { relation -> enterpriseId == null || enterpriseId == relation.enterpriseId }
            .filter { relation -> termIds.contains(relation.termId!!) }
            .filter { relation -> relation.unboundAt == null }
            .toList()
    }

    override fun listActiveObjectIdsByTerms(enterpriseId: Long?, objectType: String?, termIds: Collection<Long>?): List<Long> {
        MetadataTaxonomyRelationScope.enterprise(enterpriseId)
        if (objectType == null || objectType.isBlank())
            throw IllegalArgumentException("Missing relation object type")
        if (termIds == null || termIds.isEmpty()) {
            return listOf()
        }
        return relations.values.stream()
            .filter { relation -> enterpriseId == null || enterpriseId == relation.enterpriseId }
            .filter { relation -> objectType == null || objectType == relation.objectType }
            .filter { relation -> termIds.contains(relation.termId!!) }
            .filter { relation -> relation.unboundAt == null }
            .map { relation -> relation.objectId!! }
            .distinct()
            .toList()
    }

    override fun existsActiveByTerm(termId: Long?): Boolean {
        if (termId == null) {
            return false
        }
        return relations.values.stream()
            .filter { relation -> relation.unboundAt == null }
            .anyMatch { relation -> termId == relation.termId }
    }

    /**
     * 不过滤 unbound_at：任一行（含已撤标的历史行）指向该词条即真。
     */
    override fun existsByTerm(termId: Long?): Boolean {
        if (termId == null) {
            return false
        }
        return relations.values.stream()
            .anyMatch { relation -> termId == relation.termId }
    }
}
