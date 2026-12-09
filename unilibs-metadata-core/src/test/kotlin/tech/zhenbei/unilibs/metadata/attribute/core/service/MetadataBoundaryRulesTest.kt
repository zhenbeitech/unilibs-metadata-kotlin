package tech.zhenbei.unilibs.metadata.attribute.core.service

import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeUpdateReq
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeApplication
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeOption
import tech.zhenbei.unilibs.metadata.attribute.core.repository.MetadataAttributeDefinitionRepository

import org.junit.jupiter.api.Test

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.mockito.ArgumentCaptor
import org.mockito.Mockito

class MetadataBoundaryRulesTest {
    companion object {
        private const val UUID = "00000000-0000-0000-0000-000000000011"

        private fun application(enterprise: Long?, id: Long?, visible: Boolean?): MetadataAttributeApplication {
            val app = MetadataAttributeApplication()
            app.id = id
            app.enterpriseId = enterprise
            app.fieldId = 11L
            app.objectType = "example"
            app.scene = "detail"
            app.visible = visible
            return app
        }
    }

    private val repository: MetadataAttributeDefinitionRepository = Mockito.mock(MetadataAttributeDefinitionRepository::class.java)
    private val service = DefaultMetadataAttributeDefinitionService(repository)

    private fun field(enterprise: Long?): MetadataAttributeDefinition {
        val field = MetadataAttributeDefinition()
        field.id = 11L
        field.uuid = UUID
        field.fieldKey = "level"
        field.valueType = "enum"
        field.enterpriseId = enterprise
        field.metadataJson = "{}"
        field.displayName = "Level"
        Mockito.`when`(repository.lockField(7L, UUID)).thenReturn(java.util.Optional.of(field))
        return field
    }

    @Test
    fun sharedDefinitionRulesDoNotDependOnPersistenceTechnology() {
        field(null)
        assertThatThrownBy { service.updateAttribute(7L, UUID, MetadataAttributeUpdateReq("Other", null, null)) }
                .hasMessageContaining("系统共享")
        assertThatThrownBy { service.deleteAttribute(7L, UUID) }.hasMessageContaining("系统共享")
        Mockito.verify(repository, Mockito.never()).updateAttribute(Mockito.any<MetadataAttributeDefinition>() ?: MetadataAttributeDefinition())
        Mockito.verify(repository, Mockito.never()).softDeleteField(Mockito.any())
    }

    @Test
    fun policyChangeWithExistingValuesRequiresRebuild() {
        field(7L)
        Mockito.`when`(repository.hasValues(UUID)).thenReturn(true)
        assertThatThrownBy { service.updateAttribute(7L, UUID,
            MetadataAttributeUpdateReq(null, null, "{\"multiple\":true}")) }
                .hasMessageContaining("受控重建")
        Mockito.verify(repository, Mockito.never()).updateAttribute(Mockito.any<MetadataAttributeDefinition>() ?: MetadataAttributeDefinition())
    }

    @Test
    fun referencedOptionCannotBeDeleted() {
        val field = field(7L)
        val option = MetadataAttributeOption()
        option.id = 21L
        option.fieldId = 11L
        Mockito.`when`(repository.findOption(7L, "option")).thenReturn(java.util.Optional.of(option))
        Mockito.`when`(repository.findField(7L, 11L)).thenReturn(java.util.Optional.of(field))
        Mockito.`when`(repository.optionHasValues(21L)).thenReturn(true)
        assertThatThrownBy { service.deleteOption(7L, "option") }.hasMessageContaining("仍被属性值引用")
        Mockito.verify(repository, Mockito.never()).softDeleteOption(Mockito.any())
    }

    @Test
    fun tenantOverrideWinsAndDeletingItRevealsSystemDefault() {
        val field = field(null)
        Mockito.`when`(repository.findField(7L, UUID)).thenReturn(java.util.Optional.of(field))
        val system = application(null, 1L, true)
        val tenant = application(7L, 2L, false)
        Mockito.`when`(repository.listApplications(7L)).thenReturn(listOf(tenant, system))
        assertThat(service.getAttribute(7L, UUID).applications).hasSize(1)
        assertThat(service.getAttribute(7L, UUID).applications.first().visible).isFalse()
        service.deleteApplication(7L, UUID, "example", "detail")
        Mockito.verify(repository).softDeleteApplication(2L)
        Mockito.`when`(repository.listApplications(7L)).thenReturn(listOf(system))
        assertThat(service.getAttribute(7L, UUID).applications.first().visible).isTrue()
    }

    @Test
    fun systemApplicationDefaultsCannotBeDeletedThroughTenantCommands() {
        assertThatThrownBy { service.deleteApplication(null, UUID, "example", "detail") }
                .hasMessageContaining("初始化种子")
        Mockito.verifyNoInteractions(repository)
    }

    @Test
    fun metadataMergePreservesStandardPolicyAndOtherHostExtensions() {
        val field = field(7L)
        field.valueType = "text"
        field.metadataJson = "{\"host\":{\"label\":\"keep\"},\"owners\":[\"crm\"],\"normalize\":\"trim\"}"
        service.mergeAttributeMetadata(7L, UUID, "{\"encrypted\":true,\"normalize\":\"document_upper_v1\",\"mask\":{\"mode\":\"head_tail\",\"keep_head\":2,\"keep_tail\":4}}")
        val captor = ArgumentCaptor.forClass(MetadataAttributeDefinition::class.java)
        Mockito.verify(repository).updateAttribute(captor.capture() ?: MetadataAttributeDefinition())
        assertThat(captor.value.metadataJson).contains("\"owners\":[\"crm\"]", "\"normalize\":\"document_upper_v1\"", "\"label\":\"keep\"")
    }

    @Test
    fun hostSearchExtensionCanChangeWithoutRewritingExistingValues() {
        val field = field(7L)
        Mockito.`when`(repository.hasValues(UUID)).thenReturn(true)
        service.mergeAttributeMetadata(7L, UUID, "{\"customer_search\":[\"exact\"]}")
        val captor = ArgumentCaptor.forClass(MetadataAttributeDefinition::class.java)
        Mockito.verify(repository).updateAttribute(captor.capture() ?: MetadataAttributeDefinition())
        assertThat(captor.value.uuid).isEqualTo(UUID)
        assertThat(captor.value.metadataJson).contains("customer_search")
    }

    @Test
    fun metadataMergeUsesTheSameExistingValueGuard() {
        field(7L)
        Mockito.`when`(repository.hasValues(UUID)).thenReturn(true)
        assertThatThrownBy { service.mergeAttributeMetadata(7L, UUID, "{\"multiple\":true}") }
                .hasMessageContaining("受控重建")
        Mockito.verify(repository, Mockito.never()).updateAttribute(Mockito.any<MetadataAttributeDefinition>() ?: MetadataAttributeDefinition())
    }
}
