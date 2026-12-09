package tech.zhenbei.unilibs.metadata.attribute.core.value

import org.junit.jupiter.api.Test

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class AttributeValuePolicyTest {
    companion object {
        private const val UUID = "00000000-0000-0000-0000-000000000011"
    }

    @Test
    fun readsOneFlatValuePolicyAndLeavesCustomerSearchToTheConsumer() {
        val definition = AttributePolicyReader.read(UUID, "phone", "text", """
                {"owners":["iam","crm"],"multiple":true,"encrypted":true,
                 "normalize":"phone_e164_v2","max_length":32,
                 "mask":{"keep_head":3,"keep_tail":4},
                 "customer_search":["exact","last4"]}
                """)

        assertThat(definition.encrypted).isTrue()
        assertThat(definition.multiple).isTrue()
        assertThat(definition.owners).containsExactlyInAnyOrder("iam", "crm")
        assertThat(definition.normalize).isEqualTo("phone_e164_v2")
        assertThat(definition.keepHead).isEqualTo(3)
        assertThat(definition.keepTail).isEqualTo(4)
    }

    @Test
    fun rejectsRetiredPolicyWrappersRatherThanSilentlyDowngradingEncryption() {
        for (policy in arrayOf("{\"security\":{\"encrypt\":\"aes256_gcm\"}}",
                "{\"attribute\":{\"encrypted\":true}}")) {
            assertThatThrownBy { AttributePolicyReader.read(UUID, "secret", "text", policy) }
                    .isInstanceOf(IllegalArgumentException::class.java)
        }
    }
}
