package tech.zhenbei.unilibs.metadata.taxonomy.core.contract

import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.InMemoryMetadataTaxonomyTermRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyTermRepository

/**
 * InMemory 实现套用词条仓储契约。
 */
class InMemoryMetadataTaxonomyTermRepositoryContractTest : MetadataTaxonomyTermRepositoryContractTest() {

    override fun createRepository(): MetadataTaxonomyTermRepository {
        return InMemoryMetadataTaxonomyTermRepository()
    }
}
