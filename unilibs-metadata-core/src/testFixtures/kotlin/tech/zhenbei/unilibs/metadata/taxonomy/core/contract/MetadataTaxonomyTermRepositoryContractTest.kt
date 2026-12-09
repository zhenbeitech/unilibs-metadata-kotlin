package tech.zhenbei.unilibs.metadata.taxonomy.core.contract

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy
import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyTerm
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyTermCriteria
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyTermRepository

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

import org.assertj.core.api.Assertions.assertThat

/**
 * 词条仓储行为契约（TCK）：任何实现（InMemory / 宿主持久化实现）都必须通过同一套
 * 行为——企业隔离、软查询语义、树维度过滤。副本镜像管道与真库联验各自以子类套用
 * （实现方只需提供 [createRepository]）。
 */
abstract class MetadataTaxonomyTermRepositoryContractTest {

    protected abstract fun createRepository(): MetadataTaxonomyTermRepository

    @JvmField
    protected val repository: MetadataTaxonomyTermRepository = createRepository()

    @BeforeEach
    fun clean() {
        repository.query(1L, MetadataTaxonomyTermCriteria(null, null, null, null, null, null))
            .forEach { term -> repository.deleteById(term.id) }
        repository.query(2L, MetadataTaxonomyTermCriteria(null, null, null, null, null, null))
            .forEach { term -> repository.deleteById(term.id) }
    }

    private fun term(enterpriseId: Long?, taxonomy: MetadataTaxonomy?, name: String?,
                     category: String?, parentId: Long?): MetadataTaxonomyTerm {
        val term = MetadataTaxonomyTerm()
        term.enterpriseId = enterpriseId
        term.taxonomy = taxonomy
        term.name = name
        term.category = category
        term.parentId = parentId
        term.status = "ACTIVE"
        term.sort = 0
        return term
    }

    @Test
    @DisplayName("save 回填 id 与 uuid，findById/findByUuid 可查")
    fun saveBackfillsIdentity() {
        val saved = repository.save(term(1L, MetadataTaxonomy.TAG, "vip", null, null))
        assertThat(saved.id).isNotNull()
        assertThat(saved.uuid).isNotBlank()
        assertThat(repository.findById(saved.id)).isPresent()
        assertThat(repository.findByUuid(1L, saved.uuid)).isPresent()
    }

    @Test
    @DisplayName("findByUuid 企业隔离：他企业 uuid 查不到")
    fun findByUuidIsEnterpriseScoped() {
        val saved = repository.save(term(1L, MetadataTaxonomy.TAG, "vip", null, null))
        assertThat(repository.findByUuid(2L, saved.uuid)).isEmpty()
    }

    @Test
    @DisplayName("query 按 taxonomy/category 过滤，q 为 name contains")
    fun queryFilters() {
        repository.save(term(1L, MetadataTaxonomy.TAG, "vip客户", "tier", null))
        repository.save(term(1L, MetadataTaxonomy.fromCode("project"), "官网改版", null, null))

        assertThat(repository.query(1L, MetadataTaxonomyTermCriteria(MetadataTaxonomy.TAG, null, null, null, null, null)))
                .hasSize(1)
        assertThat(repository.query(1L, MetadataTaxonomyTermCriteria(MetadataTaxonomy.TAG, "tier", null, null, null, null)))
                .hasSize(1)
        assertThat(repository.query(1L, MetadataTaxonomyTermCriteria(null, null, null, null, null, "vip")))
                .hasSize(1)
        assertThat(repository.query(1L, MetadataTaxonomyTermCriteria(null, null, null, null, null, "不存在")))
                .isEmpty()
    }

    @Test
    @DisplayName("update 持久化变更；existsByParentId 反映父子关系")
    fun updateAndParentSemantics() {
        val parent = repository.save(term(1L, MetadataTaxonomy.TAG, "父", null, null))
        val child = repository.save(term(1L, MetadataTaxonomy.TAG, "子", null, parent.id))

        assertThat(repository.existsByParentId(parent.id)).isTrue()
        assertThat(repository.existsByParentId(child.id)).isFalse()

        child.name = "子改"
        repository.update(child)
        val reloaded = repository.findById(child.id)
        assertThat(reloaded).isPresent()
        assertThat(reloaded.orElseThrow().name).isEqualTo("子改")
    }

    @Test
    @DisplayName("findByIds 批查；deleteById 物理删除")
    fun findByIdsAndDelete() {
        val a = repository.save(term(1L, MetadataTaxonomy.TAG, "a", null, null))
        val b = repository.save(term(1L, MetadataTaxonomy.TAG, "b", null, null))
        val ids = listOf(a.id!!, b.id!!)
        assertThat(repository.findByIds(ids)).hasSize(2)
        repository.deleteById(a.id)
        assertThat(repository.findByIds(ids)).hasSize(1)
    }
}
