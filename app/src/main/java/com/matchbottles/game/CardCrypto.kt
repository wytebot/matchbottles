package com.matchbottles.game

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Flutterwave v4 field encryption: AES-256-GCM with a 12-character nonce. */
object CardCrypto {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
    private val random = SecureRandom()

    fun nonce() = String(CharArray(12) { ALPHABET[random.nextInt(ALPHABET.length)] })

    fun encrypt(text: String, base64Key: String, nonce: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val key = SecretKeySpec(Base64.decode(base64Key, Base64.DEFAULT), "AES")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce.toByteArray()))
        return Base64.encodeToString(cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }
}
