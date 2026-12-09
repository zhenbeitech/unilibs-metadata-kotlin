package tech.zhenbei.unilibs.metadata.taxonomy.core.repository

import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyRelationEntity

import java.util.Optional

interface MetadataTaxonomyRelationRepository {

    /**
     * Serialize all relation mutations of an enterprise until commit, including bulk-by-term commands.
     * Acquire before object locks. Implementations must also protect an empty scope.
     */
    fun lockScope(enterpriseId: Long?)

    /**
     * Serialize whole binding commands for an object until commit, including an empty bucket.
     */
    fun lockObject(enterpriseId: Long?, objectType: String?, objectId: Long?)

    fun save(relation: MetadataTaxonomyRelationEntity): MetadataTaxonomyRelationEntity

    fun update(relation: MetadataTaxonomyRelationEntity)

    fun findActive(enterpriseId: Long?, objectType: String?, objectId: Long?, termId: Long?): Optional<MetadataTaxonomyRelationEntity>

    fun listActiveByObject(enterpriseId: Long?, objectType: String?, objectId: Long?): List<MetadataTaxonomyRelationEntity>

    fun listActiveByTerm(enterpriseId: Long?, termId: Long?): List<MetadataTaxonomyRelationEntity>

    @JvmSuppressWildcards
    fun listActiveByTerms(enterpriseId: Long?, termIds: Collection<Long>?): List<MetadataTaxonomyRelationEntity>

    @JvmSuppressWildcards
    fun listActiveObjectIdsByTerms(enterpriseId: Long?, objectType: String?, termIds: Collection<Long>?): List<Long>

    fun existsActiveByTerm(termId: Long?): Boolean

    /**
     * 词条存在绑定行即真——**不过滤 unbound_at，含历史行**（撤标留史不删行）。
     * deleteTerm 历史守卫与对账回收预判用：有历史的词条物理删除必撞 relation 硬外键。
     */
    fun existsByTerm(termId: Long?): Boolean
}
