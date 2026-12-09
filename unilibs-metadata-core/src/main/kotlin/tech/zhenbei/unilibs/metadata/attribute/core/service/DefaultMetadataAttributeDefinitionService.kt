package tech.zhenbei.unilibs.metadata.attribute.core.service

import tech.zhenbei.unilibs.metadata.attribute.core.repository.MetadataAttributeDefinitionRepository
import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork

/**
 * Reference implementation for explicitly non-persistent fixtures. Hosts subclass the abstract template.
 */
class DefaultMetadataAttributeDefinitionService(
    repository: MetadataAttributeDefinitionRepository,
    transactions: MetadataUnitOfWork
) : AbstractMetadataAttributeDefinitionService(repository, transactions) {
    constructor(repository: MetadataAttributeDefinitionRepository) : this(repository, MetadataUnitOfWork.inMemory())
}
