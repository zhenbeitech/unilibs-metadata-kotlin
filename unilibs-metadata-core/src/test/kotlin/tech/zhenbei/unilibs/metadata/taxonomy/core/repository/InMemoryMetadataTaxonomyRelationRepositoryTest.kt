package tech.zhenbei.unilibs.metadata.taxonomy.core.repository

import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyRelationEntity

import org.junit.jupiter.api.Test

import java.time.LocalDateTime

import org.assertj.core.api.Assertions.assertThat

class InMemoryMetadataTaxonomyRelationRepositoryTest {

    @Test
    fun unbindHidesRowFromActiveQueries() {
        val repository = InMemoryMetadataTaxonomyRelationRepository()
        val bound = repository.save(
                relation(7L, "customer", 100L, 200L, "sync"))
        bound.unboundAt = LocalDateTime.now()
        repository.update(bound)

        assertThat(repository.listActiveByObject(7L, "customer", 100L)).isEmpty()
        assertThat(repository.findActive(7L, "customer", 100L, 200L)).isEmpty()
        assertThat(repository.existsActiveByTerm(200L)).isFalse()
    }

    @Test
    fun existsByTermCountsUnboundHistoryRows() {
        val repository = InMemoryMetadataTaxonomyRelationRepository()

        // 无任何绑定行：existsByTerm 与 existsActiveByTerm 同为假
        assertThat(repository.existsByTerm(200L)).isFalse()

        // 活跃行：两者皆真
        val bound = repository.save(
                relation(7L, "customer", 100L, 200L, "sync"))
        assertThat(repository.existsActiveByTerm(200L)).isTrue()
        assertThat(repository.existsByTerm(200L)).isTrue()

        // 解绑留史：活跃面消失，历史面仍在（不过滤 unbound_at——deleteTerm 历史守卫语义）
        bound.unboundAt = LocalDateTime.now()
        repository.update(bound)
        assertThat(repository.existsActiveByTerm(200L)).isFalse()
        assertThat(repository.existsByTerm(200L)).isTrue()
    }

    @Test
    fun listActiveObjectIdsByTermsFiltersObjectType() {
        val repository = InMemoryMetadataTaxonomyRelationRepository()
        repository.save(relation(7L, "customer", 100L, 200L, "sync"))
        repository.save(relation(7L, "groupchat", 300L, 200L, "sync"))

        assertThat(repository.listActiveObjectIdsByTerms(7L, "customer", listOf(200L)))
                .containsExactly(100L)
    }

    companion object {
        private fun relation(enterpriseId: Long?, objectType: String?,
                            objectId: Long?, termId: Long?, source: String?): MetadataTaxonomyRelationEntity {
            val entity = MetadataTaxonomyRelationEntity()
            entity.enterpriseId = enterpriseId
            entity.objectType = objectType
            entity.objectId = objectId
            entity.termId = termId
            entity.source = source
            entity.boundAt = LocalDateTime.now()
            return entity
        }
    }
}
