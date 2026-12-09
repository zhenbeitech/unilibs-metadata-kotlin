package tech.zhenbei.unilibs.metadata.taxonomy.core.contract

import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.InMemoryMetadataTaxonomyRelationRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyRelationRepository

/**
 * InMemory 实现套用绑定关系仓储契约。
 */
class InMemoryMetadataTaxonomyRelationRepositoryContractTest : MetadataTaxonomyRelationRepositoryContractTest() {

    override fun createRepository(): MetadataTaxonomyRelationRepository {
        return InMemoryMetadataTaxonomyRelationRepository()
    }
}
