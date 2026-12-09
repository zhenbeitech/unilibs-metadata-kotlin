package tech.zhenbei.unilibs.metadata.taxonomy.core.service

import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyEventPort
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyRelationRepository

/**
 * Explicit non-persistent reference implementation.
 */
class DefaultMetadataTaxonomyRelationService(
    repository: MetadataTaxonomyRelationRepository,
    events: MetadataTaxonomyEventPort
) : AbstractMetadataTaxonomyRelationService(repository, events, MetadataUnitOfWork.inMemory())
