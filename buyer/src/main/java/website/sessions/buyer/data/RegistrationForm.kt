package website.sessions.buyer.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The six `RegistrationBlock` union members, as every web registration sheet
 * renders them, and the `formData` their answers become. The Kotlin twin of
 * `RegistrationBlocks.swift` in the iOS `SessionsVerticals` module.
 */
@Serializable internal data class RegistrationBlockWireDto(
    @SerialName("__typename") val typename: String? = null,
    val key: String? = null,
    val label: String? = null,
    val placeholder: String? = null,
    val helperText: String? = null,
    val inputType: String? = null,
    val required: Boolean? = null,
    val title: String? = null,
    val content: String? = null,
    val signatureRequired: Boolean? = null,
    val options: List<OptionDto>? = null,
    val prompt: String? = null,
    val descriptor: String? = null,
    val sectionTitle: String? = null,
    val subtitle: String? = null,
    val filters: List<FilterDto>? = null,
) {
    @Serializable internal data class OptionDto(val value: String, val label: String)
    @Serializable internal data class FilterDto(val kind: String, val values: List<String> = emptyList())
}

/** Who a registration is for, as block filters name it. */
enum class RegistrationType(val wire: String) { Individual("individual"), Team("team") }

data class FormBlock(
    /** Position in the activity's list — contracts carry no key. */
    val index: Int,
    val kind: Kind,
    val helperText: String?,
    private val registrationTypes: Set<String>?,
) {
    sealed interface Kind {
        data class Text(val key: String, val label: String, val placeholder: String?, val inputType: String, val required: Boolean) : Kind
        data class Select(val key: String, val label: String, val options: List<Pair<String, String>>, val required: Boolean) : Kind
        data class Contract(val title: String?, val content: String, val signatureRequired: Boolean) : Kind
        data class Acknowledgement(val key: String, val prompt: String, val label: String, val required: Boolean) : Kind
        data class EmailMarketing(val descriptor: String?) : Kind
        data class SectionHeader(val title: String, val subtitle: String?) : Kind
    }

    /**
     * Mirrors `blockAppliesToRegistration`: no `registrationType` clause
     * applies to everything, and a caller with no type in hand sees every block.
     */
    fun appliesTo(type: RegistrationType?): Boolean =
        type == null || registrationTypes == null || type.wire in registrationTypes
}

internal fun RegistrationBlockWireDto.toFormBlock(index: Int): FormBlock? {
    val types = filters?.firstOrNull { it.kind == "registrationType" }?.values?.toSet()
    val kind: FormBlock.Kind = when (typename) {
        "TextRegistrationBlock" -> FormBlock.Kind.Text(
            key = key ?: return null,
            label = label ?: return null,
            placeholder = placeholder,
            inputType = inputType ?: "text",
            required = required ?: false,
        )
        "SelectRegistrationBlock" -> FormBlock.Kind.Select(
            key = key ?: return null,
            label = label ?: return null,
            options = options.orEmpty().map { it.value to it.label },
            required = required ?: false,
        )
        "ContractRegistrationBlock" -> FormBlock.Kind.Contract(
            title = title,
            content = content ?: return null,
            signatureRequired = signatureRequired ?: false,
        )
        "AcknowledgementRegistrationBlock" -> FormBlock.Kind.Acknowledgement(
            key = key ?: return null,
            prompt = prompt ?: return null,
            label = label ?: return null,
            required = required ?: false,
        )
        "EmailMarketingRegistrationBlock" -> FormBlock.Kind.EmailMarketing(descriptor)
        "SectionHeaderRegistrationBlock" -> FormBlock.Kind.SectionHeader(sectionTitle ?: return null, subtitle)
        else -> return null
    }
    return FormBlock(index, kind, helperText, types)
}

/**
 * Immutable answers to a registration form. Keys match the web's
 * `RegistrationBlocksModel#formDataInput`: one entry per answered block
 * (acknowledgements as `"true"`), then `website.sessions.contract.accepted` when
 * any contract was agreed to and `website.sessions.contract.signature` with the
 * first drawn signature as a PNG data URL.
 */
data class RegistrationFormState(
    val blocks: List<FormBlock>,
    val registrationType: RegistrationType? = null,
    val answers: Map<String, String> = emptyMap(),
    val acceptedContracts: Set<Int> = emptySet(),
    val signatures: Map<Int, String> = emptyMap(),
    val emailMarketingConsent: Boolean = false,
) {
    val visibleBlocks: List<FormBlock> get() = blocks.filter { it.appliesTo(registrationType) }

    val hasEmailMarketingBlock: Boolean get() = visibleBlocks.any { it.kind is FormBlock.Kind.EmailMarketing }

    fun answer(key: String): String = answers[key].orEmpty()

    fun withAnswer(key: String, value: String) = copy(answers = answers + (key to value))

    fun withAcknowledged(key: String, acknowledged: Boolean) = withAnswer(key, if (acknowledged) "true" else "")

    fun withContractAccepted(index: Int, signature: String?) = copy(
        acceptedContracts = acceptedContracts + index,
        signatures = if (signature != null) signatures + (index to signature) else signatures,
    )

    val isComplete: Boolean
        get() = visibleBlocks.all { block ->
            when (val kind = block.kind) {
                is FormBlock.Kind.Text -> !kind.required || answer(kind.key).isNotBlank()
                is FormBlock.Kind.Select -> !kind.required || answer(kind.key).isNotBlank()
                is FormBlock.Kind.Acknowledgement -> !kind.required || answer(kind.key) == "true"
                is FormBlock.Kind.Contract ->
                    block.index in acceptedContracts && (!kind.signatureRequired || signatures[block.index] != null)
                is FormBlock.Kind.EmailMarketing, is FormBlock.Kind.SectionHeader -> true
            }
        }

    /** The `formData` to send, or null when nothing was captured. */
    fun formData(): List<Pair<String, String>>? {
        val visible = visibleBlocks
        val keys = visible.mapNotNull {
            when (val kind = it.kind) {
                is FormBlock.Kind.Text -> kind.key
                is FormBlock.Kind.Select -> kind.key
                is FormBlock.Kind.Acknowledgement -> kind.key
                else -> null
            }
        }.toSet()
        val entries = answers
            .filter { it.key in keys && it.value.isNotEmpty() }
            .map { it.key to it.value }
            .sortedBy { it.first }
            .toMutableList()
        val accepted = acceptedContracts.intersect(visible.map { it.index }.toSet())
        if (accepted.isNotEmpty()) entries += CONTRACT_ACCEPTED_KEY to "true"
        accepted.sorted().firstNotNullOfOrNull { signatures[it] }?.let { entries += CONTRACT_SIGNATURE_KEY to it }
        return entries.ifEmpty { null }
    }

    companion object {
        const val CONTRACT_ACCEPTED_KEY = "website.sessions.contract.accepted"
        const val CONTRACT_SIGNATURE_KEY = "website.sessions.contract.signature"
    }
}
