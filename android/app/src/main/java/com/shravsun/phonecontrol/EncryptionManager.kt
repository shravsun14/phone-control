package com.shravsun.phonecontrol

import android.util.Base64
import android.util.Log
import com.iwebpp.crypto.TweetNaclFast
import java.security.SecureRandom

/**
 * Handles end-to-end encryption using X25519 key exchange and
 * XSalsa20-Poly1305 authenticated encryption (NaCl box).
 *
 * Uses the pure-Java TweetNaCl port (iwebpp/tweetnacl-java).
 */
class EncryptionManager {

    private val tag = "EncryptionManager"

    private val keyPair: TweetNaclFast.Box.KeyPair = TweetNaclFast.Box.keyPair()
    private var sharedBox: TweetNaclFast.Box? = null

    /** Our X25519 public key (32 bytes). Share with the remote peer. */
    val publicKey: ByteArray get() = keyPair.publicKey

    /** Call once the remote peer's public key is received (from handshake). */
    fun setRemotePublicKey(remotePubKey: ByteArray) {
        sharedBox = TweetNaclFast.Box(remotePubKey, keyPair.secretKey)
        Log.i(tag, "Shared secret established")
    }

    /**
     * Encrypt a plaintext string.
     * @return Base64-encoded "<nonce(24)><ciphertext>" or null on failure.
     */
    fun encrypt(plaintext: String): String? {
        val box = sharedBox ?: run {
            Log.w(tag, "encrypt() called before key exchange")
            return null
        }
        return try {
            val nonce = generateNonce()
            val cipher = box.box(plaintext.toByteArray(Charsets.UTF_8), nonce)
                ?: return null
            val combined = nonce + cipher
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(tag, "Encryption failed", e)
            null
        }
    }

    /**
     * Decrypt a Base64-encoded "<nonce(24)><ciphertext>" string.
     * @return plaintext or null on failure / authentication error.
     */
    fun decrypt(encoded: String): String? {
        val box = sharedBox ?: run {
            Log.w(tag, "decrypt() called before key exchange")
            return null
        }
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= NONCE_SIZE) return null
            val nonce = combined.copyOfRange(0, NONCE_SIZE)
            val cipher = combined.copyOfRange(NONCE_SIZE, combined.size)
            val plain = box.open(cipher, nonce) ?: return null
            String(plain, Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(tag, "Decryption failed", e)
            null
        }
    }

    private fun generateNonce(): ByteArray {
        return ByteArray(NONCE_SIZE).also { SecureRandom().nextBytes(it) }
    }

    companion object {
        private const val NONCE_SIZE = TweetNaclFast.Box.nonceLength  // 24 bytes
    }
}
