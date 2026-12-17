package java.security.cert

import at.asitplus.signum.indispensable.asn1.Asn1EncapsulatingOctetString
import at.asitplus.signum.indispensable.asn1.Asn1Primitive
import at.asitplus.signum.indispensable.asn1.Asn1Sequence
import at.asitplus.signum.indispensable.asn1.Asn1String
import at.asitplus.signum.indispensable.pki.RelativeDistinguishedName
import at.asitplus.signum.indispensable.pki.SubjectAltNameImplicitTags
import at.asitplus.signum.indispensable.pki.X509Certificate as ParsedCertificate
import java.io.ByteArrayInputStream
import java.util.Date
import kotlin.io.encoding.Base64

class CertificateFactory private constructor() {
    fun generateCertificate(input: ByteArrayInputStream): X509Certificate {
        val bytes = input.readAllBytes()
        val text = bytes.decodeToString()
        val der = if (text.trimStart().startsWith(BEGIN_CERTIFICATE)) {
            val content = text.substringAfter(BEGIN_CERTIFICATE).substringBefore(END_CERTIFICATE)
            Base64.decode(content.filterNot(Char::isWhitespace))
        } else {
            bytes
        }
        return X509Certificate(der, ParsedCertificate.decodeFromDer(der))
    }

    companion object {
        private const val BEGIN_CERTIFICATE = "-----BEGIN CERTIFICATE-----"
        private const val END_CERTIFICATE = "-----END CERTIFICATE-----"

        fun getInstance(type: String): CertificateFactory {
            require(type == "X.509" || type == "X509") { "Unsupported certificate type: $type" }
            return CertificateFactory()
        }
    }
}

class X509Certificate internal constructor(private val der: ByteArray, private val parsed: ParsedCertificate) {
    private val certificate get() = parsed.tbsCertificate
    val encoded: ByteArray get() = der.copyOf()
    val notBefore: Date get() = Date(certificate.validFrom.instant.toEpochMilliseconds())
    val notAfter: Date get() = Date(certificate.validUntil.instant.toEpochMilliseconds())
    val subjectX500Principal: X500Principal get() = X500Principal(certificate.subjectName)
    val issuerX500Principal: X500Principal get() = X500Principal(certificate.issuerName)
    val publicKey: PublicKey get() = PublicKey(certificate.rawPublicKey.derEncoded)

    val subjectAlternativeNames: List<List<Any>>?
        get() {
            val names = certificate.extensions?.firstOrNull { it.oid.toString() == "2.5.29.17" }?.value
                as? Asn1EncapsulatingOctetString ?: return null
            val sequence = names.children.single() as Asn1Sequence
            return sequence.children.map { name ->
                val type = name.tag.tagValue.toInt()
                val value: Any = when (name.tag) {
                    SubjectAltNameImplicitTags.rfc822Name, SubjectAltNameImplicitTags.dNSName,
                    SubjectAltNameImplicitTags.uniformResourceIdentifier -> (name as Asn1Primitive).content.decodeToString()
                    else -> name.derEncoded
                }
                listOf(type, value)
            }
        }
}

class PublicKey internal constructor(private val der: ByteArray) {
    val encoded: ByteArray get() = der.copyOf()
}

class X500Principal internal constructor(private val name: List<RelativeDistinguishedName>) {
    override fun toString(): String = name.asReversed().joinToString(", ") { rdn ->
        rdn.attrsAndValues.joinToString(" + ") { attribute ->
            val oid = attribute.oid.toString()
            val key = names[oid] ?: "OID.$oid"
            val value = runCatching { Asn1String.decodeFromTlv(attribute.value as Asn1Primitive).value }.getOrNull()
            val display = when {
                value == null -> "#" + attribute.value.derEncoded.toHexString(HexFormat.UpperCase)
                value != value.trim() || value.any { it in ",=+<>#;\\" } ->
                    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
                else -> value
            }
            "$key=$display"
        }
    }

    private companion object {
        val names = mapOf(
            "2.5.4.3" to "CN", "2.5.4.6" to "C", "2.5.4.7" to "L",
            "2.5.4.8" to "ST", "2.5.4.9" to "STREET", "2.5.4.10" to "O", "2.5.4.11" to "OU",
            "0.9.2342.19200300.100.1.25" to "DC", "0.9.2342.19200300.100.1.1" to "UID",
        )
    }
}
