import nacl from 'tweetnacl';
import { encodeUTF8, decodeUTF8, encodeBase64, decodeBase64 } from 'tweetnacl-util';

/**
 * Client-side encryption service using NaCl box (X25519 + XSalsa20-Poly1305).
 * Mirrors the Android EncryptionManager and backend encryption.js logic.
 */
class EncryptionService {
  constructor() {
    this._keyPair = nacl.box.keyPair();
    this._remotePublicKey = null;
  }

  getPublicKeyB64() {
    return encodeBase64(this._keyPair.publicKey);
  }

  setRemotePublicKey(b64) {
    this._remotePublicKey = decodeBase64(b64);
  }

  /**
   * Encrypt plaintext. Returns Base64-encoded "<nonce><ciphertext>".
   * Returns null if key exchange has not completed.
   */
  encrypt(plaintext) {
    if (!this._remotePublicKey) return null;
    const nonce = nacl.randomBytes(nacl.box.nonceLength);
    const box = nacl.box(encodeUTF8(plaintext), nonce, this._remotePublicKey, this._keyPair.secretKey);
    const combined = new Uint8Array(nonce.length + box.length);
    combined.set(nonce);
    combined.set(box, nonce.length);
    return encodeBase64(combined);
  }

  /**
   * Decrypt a Base64-encoded "<nonce><ciphertext>" string.
   * @throws if decryption fails.
   */
  decrypt(encoded) {
    if (!this._remotePublicKey) throw new Error('Key exchange not completed');
    const combined = decodeBase64(encoded);
    const nonce = combined.slice(0, nacl.box.nonceLength);
    const ciphertext = combined.slice(nacl.box.nonceLength);
    const plain = nacl.box.open(ciphertext, nonce, this._remotePublicKey, this._keyPair.secretKey);
    if (!plain) throw new Error('Decryption failed');
    return new TextDecoder().decode(plain); // equiv. to tweetnacl-util decodeUTF8
  }
}

export const encryptionService = new EncryptionService();
