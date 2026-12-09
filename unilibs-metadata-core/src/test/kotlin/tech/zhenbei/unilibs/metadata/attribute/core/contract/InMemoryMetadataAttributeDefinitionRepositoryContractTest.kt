package tech.zhenbei.unilibs.metadata.attribute.core.contract

import tech.zhenbei.unilibs.metadata.attribute.core.repository.InMemoryMetadataAttributeDefinitionRepository
import tech.zhenbei.unilibs.metadata.attribute.core.repository.MetadataAttributeDefinitionRepository

/**
 * InMemory 供件套用属性定义仓储契约。
 */
class InMemoryMetadataAttributeDefinitionRepositoryContractTest : MetadataAttributeDefinitionRepositoryContractTest() {

    override fun createRepository(): MetadataAttributeDefinitionRepository {
        return InMemoryMetadataAttributeDefinitionRepository()
    }
}
