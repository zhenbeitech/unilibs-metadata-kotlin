package tech.zhenbei.unilibs.metadata.attribute.core.service

import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeCategory
import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeSource
import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeValueType
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeApplicationUpsertReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeCreateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeMappingCreateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributePermissionUpsertReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributeAccessResp
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeApplication
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeMapping
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributePermission
import tech.zhenbei.unilibs.metadata.attribute.core.repository.MetadataAttributeDefinitionRepository

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.mockito.Mockito

@ExtendWith(MockitoExtension::class)
class DefaultMetadataAttributeDefinitionServiceTest {
    @Mock
    private lateinit var repository: MetadataAttributeDefinitionRepository

    private lateinit var service: DefaultMetadataAttributeDefinitionService

    @BeforeEach
    fun setUp() {
        service = DefaultMetadataAttributeDefinitionService(repository)
    }

    @Test
    fun policyIsPreservedAcrossCreateAndRead() {
        val policy = "{\"encrypted\":true}"
        Mockito.`when`(repository.listAttributes(7L)).thenReturn(listOf())
        service.createAttribute(7L, MetadataAttributeCreateReq("secret", "Secret", MetadataAttributeCategory.EXTENSION,
                MetadataAttributeValueType.TEXT, MetadataAttributeSource.CUSTOM, 0, policy))
        val captured = ArgumentCaptor.forClass(MetadataAttributeDefinition::class.java)
        Mockito.verify(repository).insertField(captured.capture() ?: MetadataAttributeDefinition())
        assertThat(captured.value.metadataJson).isEqualTo(policy)
        val field = captured.value
        field.uuid = "field"
        Mockito.`when`(repository.findField(7L, "field")).thenReturn(java.util.Optional.of(field))
        assertThat(service.getAttribute(7L, "field").metadataJson).isEqualTo(policy)
    }

    @Test
    fun createFieldPersistsSharedDefinitionWithoutApplyingIt() {
        Mockito.`when`(repository.listAttributes(7L)).thenReturn(listOf())
        Mockito.doAnswer { invocation ->
            val field = invocation.getArgument<MetadataAttributeDefinition>(0)
            field.id = 11L
            field.uuid = "field-uuid"
            null
        }.`when`(repository).insertField(Mockito.any<MetadataAttributeDefinition>() ?: MetadataAttributeDefinition())

        val uuid = service.createAttribute(7L, MetadataAttributeCreateReq(
            "member_level", "会员等级", MetadataAttributeCategory.EXTENSION,
            MetadataAttributeValueType.SELECT, MetadataAttributeSource.CUSTOM, null, "{}"))

        assertThat(uuid).isEqualTo("field-uuid")
        val captor = ArgumentCaptor.forClass(MetadataAttributeDefinition::class.java)
        Mockito.verify(repository).insertField(captor.capture() ?: MetadataAttributeDefinition())
        assertThat(captor.value.valueType).isEqualTo("select")
        Mockito.verify(repository, Mockito.never()).insertApplication(Mockito.any<MetadataAttributeApplication>() ?: MetadataAttributeApplication())
    }

    @Test
    fun upsertApplicationStoresDomainAndSceneConfiguration() {
        val field = field(11L, "field-uuid", "text")
        Mockito.`when`(repository.lockField(7L, "field-uuid")).thenReturn(java.util.Optional.of(field))

        service.upsertApplication(7L, "field-uuid", "content", "form",
            MetadataAttributeApplicationUpsertReq("sidebar", true, true, true, false, 3))

        val captor = ArgumentCaptor.forClass(MetadataAttributeApplication::class.java)
        Mockito.verify(repository).insertApplication(captor.capture() ?: MetadataAttributeApplication())
        assertThat(captor.value.objectType).isEqualTo("content")
        assertThat(captor.value.scene).isEqualTo("form")
        assertThat(captor.value.displayArea).isEqualTo("sidebar")
        assertThat(captor.value.required).isTrue()
    }

    @Test
    fun mappingRejectsDifferentValueTypes() {
        Mockito.`when`(repository.lockField(7L, "source")).thenReturn(java.util.Optional.of(field(1L, "source", "text")))
        Mockito.`when`(repository.lockField(7L, "target")).thenReturn(java.util.Optional.of(field(2L, "target", "number")))

        assertThatThrownBy { service.createMapping(7L, MetadataAttributeMappingCreateReq(
            "content", "form", "source",
            "customer", "detail", "target", "form_submitted", true)) }
                .hasMessageContaining("相同值类型")
    }

    @Test
    fun upsertPermissionNormalizesEditableWhenFieldIsHidden() {
        val field = field(11L, "field-uuid", "text")
        val application = MetadataAttributeApplication()
        application.fieldId = 11L
        application.objectType = "lead"
        Mockito.`when`(repository.lockField(7L, "field-uuid")).thenReturn(java.util.Optional.of(field))
        Mockito.`when`(repository.listApplications(7L)).thenReturn(listOf(application))
        Mockito.`when`(repository.findPermission(7L, 11L, "lead", 21L)).thenReturn(java.util.Optional.empty())

        service.upsertPermission(7L, "field-uuid", "lead", 21L,
            MetadataAttributePermissionUpsertReq(false, true))

        val captor = ArgumentCaptor.forClass(MetadataAttributePermission::class.java)
        Mockito.verify(repository).insertPermission(captor.capture() ?: MetadataAttributePermission())
        assertThat(captor.value.visible).isFalse()
        assertThat(captor.value.editable).isFalse()
    }

    @Test
    fun resolveAccessUsesRoleUnionButNeverExceedsSceneEditability() {
        val field = field(11L, "field-uuid", "text")
        val application = MetadataAttributeApplication()
        application.fieldId = 11L
        application.visible = true
        application.editable = false
        val hidden = permission(11L, 21L, false, false)
        val editor = permission(11L, 22L, true, true)
        Mockito.`when`(repository.findField(7L, "field-uuid")).thenReturn(java.util.Optional.of(field))
        application.objectType = "customer"
        application.scene = "detail"
        Mockito.`when`(repository.listApplications(7L)).thenReturn(listOf(application))
        Mockito.`when`(repository.listPermissions(7L, "customer", null)).thenReturn(listOf(hidden, editor))

        val access: MetadataAttributeAccessResp = service.resolveAccess(7L, "field-uuid", "customer",
            "detail", listOf(21L, 22L))

        assertThat(access.visible).isTrue()
        assertThat(access.editable).isFalse()
    }

    @Test
    fun resolveAccessRoleWithoutOverrideInheritsSceneAndParticipatesInUnion() {
        val field = field(11L, "field-uuid", "text")
        val application = MetadataAttributeApplication()
        application.fieldId = 11L
        application.visible = true
        application.editable = true
        val hidden = permission(11L, 21L, false, false)
        Mockito.`when`(repository.findField(7L, "field-uuid")).thenReturn(java.util.Optional.of(field))
        application.objectType = "customer"
        application.scene = "detail"
        Mockito.`when`(repository.listApplications(7L)).thenReturn(listOf(application))
        Mockito.`when`(repository.listPermissions(7L, "customer", null)).thenReturn(listOf(hidden))

        val access: MetadataAttributeAccessResp = service.resolveAccess(7L, "field-uuid", "customer",
            "detail", listOf(21L, 22L))

        assertThat(access.visible).isTrue()
        assertThat(access.editable).isTrue()
    }

    @Test
    fun mapValuesUsesEnabledMappingsAndPublicFieldUuids() {
        val source = field(1L, "source", "text")
        val target = field(2L, "target", "text")
        val mapping = MetadataAttributeMapping()
        mapping.sourceObjectType = "content"
        mapping.sourceScene = "form"
        mapping.sourceFieldId = 1L
        mapping.targetObjectType = "customer"
        mapping.targetScene = "detail"
        mapping.targetFieldId = 2L
        mapping.triggerEvent = "form_submitted"
        mapping.enabled = true
        Mockito.`when`(repository.listAttributes(7L)).thenReturn(listOf(source, target))
        Mockito.`when`(repository.listMappings(7L)).thenReturn(listOf(mapping))

        val result = service.mapValues(7L, "content",
            "form", "form_submitted", mapOf("source" to "VIP"), "customer")

        assertThat(result).containsEntry("target", "VIP")
    }

    companion object {
        private fun field(id: Long?, uuid: String?, valueType: String?): MetadataAttributeDefinition {
            val field = MetadataAttributeDefinition()
            field.id = id
            field.uuid = uuid
            field.enterpriseId = 7L
            field.fieldKey = uuid
            field.displayName = uuid
            field.category = "extension"
            field.valueType = valueType
            field.source = "custom"
            field.sequence = 0
            return field
        }

        private fun permission(fieldId: Long?, roleId: Long?,
                               visible: Boolean?, editable: Boolean?): MetadataAttributePermission {
            val permission = MetadataAttributePermission()
            permission.fieldId = fieldId
            permission.roleId = roleId
            permission.visible = visible
            permission.editable = editable
            return permission
        }
    }
}
