package tech.zhenbei.unilibs.metadata.taxonomy.core.service

import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyOwnerPort
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyPolicy
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyRelationRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyTermRepository

/**
 * Explicit in-memory reference. Persistent hosts extend AbstractMetadataTaxonomyService.
 */
class DefaultMetadataTaxonomyService(
    repository: MetadataTaxonomyTermRepository,
    policies: List<MetadataTaxonomyPolicy>,
    owner: MetadataTaxonomyOwnerPort?,
    relations: MetadataTaxonomyRelationRepository?
) : AbstractMetadataTaxonomyService(repository, java.util.List.copyOf(policies), owner, relations, MetadataUnitOfWork.inMemory()) {
    constructor(repository: MetadataTaxonomyTermRepository, policies: List<MetadataTaxonomyPolicy>,
                owner: MetadataTaxonomyOwnerPort?) : this(repository, policies, owner, null)

    constructor(repository: MetadataTaxonomyTermRepository, policies: List<MetadataTaxonomyPolicy>) : this(repository, policies, null)
}
