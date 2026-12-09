package tech.zhenbei.unilibs.metadata.attribute.core.value

import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeMask

import org.junit.jupiter.api.Test

import java.math.BigDecimal

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class AttributeStandardsTest {
    private fun definition(type: String?, policy: String?): AttributeDefinition {
        return AttributePolicyReader.read("00000000-0000-0000-0000-000000000011", "custom", type, policy, "example")
    }

    @Test
    fun arbitraryHostNamespaceAndTypedValuesShareNormalization() {
        val field = definition("number", "{}")
        assertThat(field.owners).containsExactly("example")
        assertThat(AttributeValues.normalize(field, BigDecimal("12.50")) as BigDecimal).isEqualByComparingTo("12.5")
        assertThatThrownBy { AttributeValues.normalize(field, "12.50") }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun fieldNamesDoNotChooseLibraryPolicy() {
        val phone = AttributePolicyReader.read("00000000-0000-0000-0000-000000000011", "phone", "text", "{}")
        assertThat(phone.normalize).isEqualTo("none")
        assertThat(phone.owners).containsExactly("default")
    }

    @Test
    fun standardMaskDoesNotRequireALegacySecurityEnvelope() {
        val field = definition("text", "{\"encrypted\":true,\"mask\":{\"mode\":\"last4\",\"keep_tail\":4}}")
        assertThat(field.masking().apply("ABCDE1234")).isEqualTo("*****1234")
    }

    @Test
    fun maskCountsUnicodeCharactersAndHidesShortValues() {
        val mask = AttributeMask(AttributeMask.Mode.HEAD_TAIL, 1, 1)
        assertThat(mask.apply("😀abc😀")).isEqualTo("😀***😀")
        assertThat(mask.apply("😀a")).isEqualTo("**")
    }
}
