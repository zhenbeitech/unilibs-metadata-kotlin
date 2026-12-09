package tech.zhenbei.unilibs.metadata.taxonomy.core.repository

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy
import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyTerm

import java.util.Optional

interface MetadataTaxonomyTermRepository {

    /**
     * Serialize tree mutations in this enterprise/namespace until commit.
     */
    fun lockTree(enterpriseId: Long?, taxonomy: MetadataTaxonomy?)

    fun save(term: MetadataTaxonomyTerm): MetadataTaxonomyTerm

    fun update(term: MetadataTaxonomyTerm)

    fun deleteById(termId: Long?)

    fun findById(termId: Long?): Optional<MetadataTaxonomyTerm>

    fun findByUuid(enterpriseId: Long?, uuid: String?): Optional<MetadataTaxonomyTerm>

    @JvmSuppressWildcards
    fun findByIds(termIds: Collection<Long>?): List<MetadataTaxonomyTerm>

    fun existsByParentId(parentId: Long?): Boolean

    fun query(enterpriseId: Long?, criteria: MetadataTaxonomyTermCriteria?): List<MetadataTaxonomyTerm>
}
