package app.daylight

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.InvalidKeyException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The private repository credential is supplied locally, never at build time. */
internal object UpdateKey {
    private const val alias="daylight-release-access"
    private const val provider="AndroidKeyStore"
    private fun store()=KeyStore.getInstance(provider).apply { load(null) }

    fun seal(value:String):String {
        val key=store().getKey(alias,null) as? SecretKey ?: KeyGenerator.getInstance("AES",provider).run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key)
        require(cipher.iv.size==12)
        return Base64.encodeToString(cipher.iv+cipher.doFinal(value.toByteArray()),Base64.NO_WRAP)
    }

    fun open(value:String):String {
        val key=store().getKey(alias,null) ?: throw InvalidKeyException()
        val data=Base64.decode(value,Base64.NO_WRAP)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,data,0,12))
        return String(cipher.doFinal(data,12,data.size-12),Charsets.UTF_8)
    }

    fun clear()=store().deleteEntry(alias)
}
