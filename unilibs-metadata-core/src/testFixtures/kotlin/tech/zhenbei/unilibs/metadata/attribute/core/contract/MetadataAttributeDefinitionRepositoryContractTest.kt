package tech.zhenbei.unilibs.metadata.attribute.core.contract

import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeApplication
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeOption
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributePermission
import tech.zhenbei.unilibs.metadata.attribute.core.repository.MetadataAttributeDefinitionRepository

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

import org.assertj.core.api.Assertions.assertThat

/**
 * 属性定义仓储行为契约（TCK，2026-10-18 职责收口）：软删查询纪律（deletedAt 过滤）、
 * insert 回填（id/uuid，引擎依赖 uuid 直接返回调用方）、场景应用四键定位、权限三键定位。
 * 各宿主持久化实现（MyBatis / jOOQ 等）各自以子类套用。
 */
abstract class MetadataAttributeDefinitionRepositoryContractTest {

    protected abstract fun createRepository(): MetadataAttributeDefinitionRepository

    @JvmField
    protected val repository: MetadataAttributeDefinitionRepository = createRepository()

    private fun field(enterpriseId: Long?, fieldKey: String?): MetadataAttributeDefinition {
        val field = MetadataAttributeDefinition()
        field.enterpriseId = enterpriseId
        field.fieldKey = fieldKey
        field.displayName = fieldKey
        field.category = "extension"
        field.valueType = "text"
        field.source = "custom"
        field.sequence = 0
        return field
    }

    @Test
    @DisplayName("insertField 回填 id/uuid；findField 活行可查、软删后不命中")
    fun insertBackfillAndSoftDelete() {
        val saved = field(1L, "vip_level")
        repository.insertField(saved)
        assertThat(saved.id).isNotNull()
        assertThat(saved.uuid).isNotBlank()
        assertThat(repository.findField(1L, saved.uuid)).isPresent()

        repository.softDeleteField(saved.id)
        assertThat(repository.findField(1L, saved.uuid)).isEmpty()
        assertThat(repository.listAttributes(1L)).isEmpty()
    }

    @Test
    @DisplayName("findField 企业隔离；updateAttribute 只补丁非空列")
    fun updatePatchesOnlyNonNull() {
        val saved = field(1L, "vip_level")
        repository.insertField(saved)
        assertThat(repository.findField(2L, saved.uuid)).isEmpty()

        val patch = MetadataAttributeDefinition()
        patch.id = saved.id
        patch.displayName = "VIP 等级"
        repository.updateAttribute(patch)
        val reloaded = repository.findField(1L, saved.uuid).orElseThrow()
        assertThat(reloaded.displayName).isEqualTo("VIP 等级")
        assertThat(reloaded.fieldKey).isEqualTo("vip_level")
    }

    @Test
    @DisplayName("选项随字段软删；findOption 不命中已删行")
    fun optionLifecycle() {
        val saved = field(1L, "color")
        repository.insertField(saved)
        val option = MetadataAttributeOption()
        option.enterpriseId = 1L
        option.fieldId = saved.id
        option.optionLabel = "红"
        option.optionValue = "red"
        option.sequence = 0
        repository.insertOption(option)
        assertThat(option.uuid).isNotBlank()
        assertThat(repository.listOptions(saved.id)).hasSize(1)
        assertThat(repository.findOption(1L, option.uuid)).isPresent()

        repository.softDeleteOption(option.id)
        assertThat(repository.findOption(1L, option.uuid)).isEmpty()
        assertThat(repository.listOptions(saved.id)).isEmpty()
    }

    @Test
    @DisplayName("场景应用四键定位（enterprise+field+objectType+scene）；软删后不命中")
    fun applicationSemantics() {
        val saved = field(1L, "vip_level")
        repository.insertField(saved)
        val application = MetadataAttributeApplication()
        application.enterpriseId = 1L
        application.fieldId = saved.id
        application.objectType = "customer"
        application.scene = "detail"
        application.displayArea = "main"
        application.visible = true
        application.editable = true
        application.required = false
        application.filterable = false
        application.sequence = 0
        repository.insertApplication(application)

        assertThat(repository.findApplication(1L, saved.id, "customer", "detail")).isPresent()
        assertThat(repository.findApplication(1L, saved.id, "customer", "list")).isEmpty()
        repository.softDeleteApplication(application.id)
        assertThat(repository.findApplication(1L, saved.id, "customer", "detail")).isEmpty()
    }

    @Test
    @DisplayName("权限三键定位（enterprise+field+objectType+role）；按对象类型列表；按字段硬删")
    fun permissionSemantics() {
        val saved = field(1L, "phone")
        repository.insertField(saved)
        val permission = MetadataAttributePermission()
        permission.enterpriseId = 1L
        permission.fieldId = saved.id
        permission.objectType = "customer"
        permission.roleId = 7L
        permission.visible = true
        permission.editable = false
        repository.insertPermission(permission)
        assertThat(permission.uuid).isNotBlank()

        assertThat(repository.findPermission(1L, saved.id, "customer", 7L)).isPresent()
        assertThat(repository.listPermissions(1L, "customer", null)).hasSize(1)
        assertThat(repository.listPermissions(1L, "lead", null)).isEmpty()

        repository.deletePermissionsByField(1L, saved.id)
        assertThat(repository.findPermission(1L, saved.id, "customer", 7L)).isEmpty()
    }
}
