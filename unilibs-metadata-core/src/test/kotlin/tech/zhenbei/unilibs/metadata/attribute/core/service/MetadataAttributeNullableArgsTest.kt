package tech.zhenbei.unilibs.metadata.attribute.core.service

import tech.zhenbei.unilibs.rest.problem.ProblemException
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeApplicationUpsertReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributePermissionUpsertReq
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeApplication
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.core.repository.MetadataAttributeDefinitionRepository

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.mockito.Mockito

/**
 * Java 宿主可空实参直传契约（listAttributes 放宽先例的族内守卫）：
 * 可空语义参数收到 null 必须走库内 400/宽容分支，而不是 Kotlin 入口参数检查 NPE。
 */
@ExtendWith(MockitoExtension::class)
class MetadataAttributeNullableArgsTest {
    @Mock
    private lateinit var repository: MetadataAttributeDefinitionRepository

    private lateinit var service: DefaultMetadataAttributeDefinitionService

    @BeforeEach
    fun setUp() {
        service = DefaultMetadataAttributeDefinitionService(repository)
    }

    @Test
    fun listPermissionsTreatsNullObjectTypeAsBadRequest() {
        assertThatThrownBy { service.listPermissions(7L, null, null) }
            .isInstanceOf(ProblemException::class.java)
            .hasMessage("objectType 不能为空")
    }

    @Test
    fun upsertPermissionTreatsNullObjectTypeAsBadRequest() {
        assertThatThrownBy {
            service.upsertPermission(7L, "field-uuid", null, 3L, MetadataAttributePermissionUpsertReq(true, true))
        }.isInstanceOf(ProblemException::class.java).hasMessage("objectType 不能为空")
    }

    @Test
    fun deletePermissionTreatsNullObjectTypeAsBadRequest() {
        assertThatThrownBy { service.deletePermission(7L, "field-uuid", null, 3L) }
            .isInstanceOf(ProblemException::class.java).hasMessage("objectType 不能为空")
    }

    @Test
    fun upsertApplicationTreatsNullObjectTypeAsBadRequest() {
        Mockito.`when`(repository.lockField(7L, "field-uuid")).thenReturn(java.util.Optional.of(field()))
        assertThatThrownBy {
            service.upsertApplication(7L, "field-uuid", null, "submit",
                MetadataAttributeApplicationUpsertReq(null, true, true, false, false, null))
        }.isInstanceOf(ProblemException::class.java).hasMessage("objectType 不能为空")
    }

    @Test
    fun deleteApplicationSkipsQuietlyForNullObjectType() {
        Mockito.`when`(repository.lockField(7L, "field-uuid")).thenReturn(java.util.Optional.of(field()))
        service.deleteApplication(7L, "field-uuid", null, "submit")
        Mockito.verify(repository, Mockito.never()).softDeleteApplication(Mockito.any())
    }

    @Test
    fun resolveAccessTreatsNullObjectTypeAsBadRequest() {
        assertThatThrownBy { service.resolveAccess(7L, "field-uuid", null, "submit", listOf(3L)) }
            .isInstanceOf(ProblemException::class.java).hasMessage("objectType 不能为空")
    }

    @Test
    fun resolveAccessTreatsNullSceneAsBadRequest() {
        Mockito.`when`(repository.findField(7L, "field-uuid")).thenReturn(java.util.Optional.of(field()))
        assertThatThrownBy { service.resolveAccess(7L, "field-uuid", "form", null, listOf(3L)) }
            .isInstanceOf(ProblemException::class.java).hasMessage("scene 不能为空")
    }

    @Test
    fun resolveAccessFallsBackToApplicationVisibilityWhenRoleIdsAbsent() {
        Mockito.`when`(repository.findField(7L, "field-uuid")).thenReturn(java.util.Optional.of(field()))
        Mockito.`when`(repository.listApplications(7L)).thenReturn(listOf(application(11L, true, true)))

        val access = service.resolveAccess(7L, "field-uuid", "FORM", "SUBMIT", null)

        assertThat(access.visible).isTrue
        assertThat(access.editable).isTrue
        Mockito.verify(repository, Mockito.never()).listPermissions(Mockito.any(), Mockito.any(), Mockito.any())
    }

    @Test
    fun mapValuesReturnsEmptyResultForNullSourceValues() {
        assertThat(service.mapValues(7L, null, null, null, null, null)).isEmpty()
    }

    private fun field(): MetadataAttributeDefinition {
        val field = MetadataAttributeDefinition()
        field.id = 11L
        field.uuid = "field-uuid"
        field.enterpriseId = 7L
        field.fieldKey = "field-uuid"
        field.displayName = "field-uuid"
        field.category = "extension"
        field.valueType = "text"
        field.source = "custom"
        field.sequence = 0
        return field
    }

    private fun application(fieldId: Long, visible: Boolean, editable: Boolean): MetadataAttributeApplication {
        val application = MetadataAttributeApplication()
        application.enterpriseId = 7L
        application.fieldId = fieldId
        application.objectType = "form"
        application.scene = "submit"
        application.visible = visible
        application.editable = editable
        return application
    }
}
