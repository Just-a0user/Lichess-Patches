package app.noam.patches.chesscom.shared

import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.cert.CertificateFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/** Where Android keeps the certificates it trusts: Android 14 and later first, then older ones. */
private val ANDROID_CERTIFICATES = listOf("/apex/com.android.conscrypt/cacerts", "/system/etc/security/cacerts")

/**
 * TLS for the downloads made while patching. Morphe Manager's Java runtime on a phone can come without
 * any trusted certificates, and then every HTTPS request fails with "the trustAnchors parameter must be
 * non-empty". In that case the phone's own certificates are used; certificates are always checked.
 */
internal val patchingSocketFactory: SSLSocketFactory by lazy {
    val standard = SSLSocketFactory.getDefault() as SSLSocketFactory
    if (runtimeTrustsSomething()) standard else androidSocketFactory() ?: standard
}

private fun runtimeTrustsSomething() = try {
    trustManagers(null).trustManagers.filterIsInstance<X509TrustManager>().any { it.acceptedIssuers.isNotEmpty() }
} catch (e: GeneralSecurityException) {
    false
}

private fun trustManagers(store: KeyStore?) =
    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(store) }

/** Sockets that trust what Android trusts, or null when its certificates can't be read. */
private fun androidSocketFactory(): SSLSocketFactory? {
    val files = ANDROID_CERTIFICATES.firstNotNullOfOrNull { File(it).listFiles()?.takeIf { list -> list.isNotEmpty() } }
        ?: return null
    val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null) }
    val x509 = CertificateFactory.getInstance("X.509")
    for (file in files) {
        try {
            file.inputStream().use { store.setCertificateEntry(file.name, x509.generateCertificate(it)) }
        } catch (e: IOException) {
            // One unreadable certificate leaves the others.
        } catch (e: GeneralSecurityException) {
            // Likewise one the runtime can't parse.
        }
    }
    if (store.size() == 0) return null
    return SSLContext.getInstance("TLS").apply { init(null, trustManagers(store).trustManagers, null) }.socketFactory
}
