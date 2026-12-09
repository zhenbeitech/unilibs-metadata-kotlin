package tech.zhenbei.unilibs.metadata.attribute.api.domain.enums

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue

/**
 * 库存小写 code（2026-08-31 枚举小写统一，metadata_attributes.value_type 写侧
 * 此前即 name 小写，无需迁移）。
 */
enum class MetadataAttributeValueType(@field:JsonValue private val code: String) {
    TEXT("text"),
    NUMBER("number"),
    DATE("date"),
    DATETIME("datetime"),
    BOOLEAN("boolean"),
    ENUM("enum"),
    IDENTITY_REF("identity_ref"),
    SELECT("select"),
    MULTISELECT("multiselect"),
    ;

    fun getCode(): String = code

    /**
     * 接口入参按小写 code 反序列化；未知值抛错 → Jackson 400。
     */
    companion object {
        @JsonCreator
        @JvmStatic
        fun fromCode(code: String?): MetadataAttributeValueType? {
            if (code == null) {
                return null
            }
            for (valueType in values()) {
                if (valueType.code == code) {
                    return valueType
                }
            }
            throw IllegalArgumentException("Unknown MetadataAttributeValueType code: $code")
        }

        /**
         * code 优先、枚举名兜底的宽解析（库读侧用：存量行大写枚举名兼容）；未知值抛 IAE。
         */
        @JvmStatic
        fun fromCodeOrName(value: String?): MetadataAttributeValueType? {
            if (value == null || value.isEmpty()) {
                return null
            }
            for (valueType in values()) {
                if (valueType.code == value) {
                    return valueType
                }
            }
            return valueOf(value)
        }
    }
}
