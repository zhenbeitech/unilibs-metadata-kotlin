package tech.zhenbei.unilibs.metadata.attribute.api.domain.enums

import org.junit.jupiter.api.Test

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class MetadataAttributeValueTypeTest {
    @Test
    fun preservesAllCanonicalValueTypes() {
        for (code in java.util.List.of("text", "number", "boolean", "date", "datetime", "enum", "identity_ref", "select", "multiselect")) {
            assertThat(MetadataAttributeValueType.fromCode(code)!!.getCode()).isEqualTo(code)
            assertThat(MetadataAttributeValueType.fromCodeOrName(code)!!.getCode()).isEqualTo(code)
        }
        assertThatThrownBy { MetadataAttributeValueType.fromCode("profile") }.isInstanceOf(IllegalArgumentException::class.java)
    }
}
