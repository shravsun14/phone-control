'use strict';
const nacl = require('tweetnacl');
const { encodeUTF8, decodeUTF8, encodeBase64, decodeBase64 } = require('tweetnacl-util');

/**
 * Generate an X25519 key pair for key exchange.
 * @returns {{ publicKey: Uint8Array, secretKey: Uint8Array }}
 */
function generateKeyPair() {
  return nacl.box.keyPair();
}

/**
 * Encrypt a plaintext string using NaCl box (X25519 + XSalsa20-Poly1305).
 *
 * @param {string} plaintext
 * @param {Uint8Array} theirPublicKey
 * @param {Uint8Array} mySecretKey
 * @returns {string} Base64-encoded "<nonce(24)><ciphertext>"
 */
function encryptMessage(plaintext, theirPublicKey, mySecretKey) {
  const nonce = nacl.randomBytes(nacl.box.nonceLength);
  const message = encodeUTF8(plaintext);
  const box = nacl.box(message, nonce, theirPublicKey, mySecretKey);

  const combined = new Uint8Array(nonce.length + box.length);
  combined.set(nonce);
  combined.set(box, nonce.length);
  return encodeBase64(combined);
}

/**
 * Decrypt a Base64-encoded "<nonce(24)><ciphertext>" string.
 *
 * @param {string} encoded
 * @param {Uint8Array} mySecretKey
 * @param {Uint8Array} theirPublicKey
 * @returns {string} plaintext
 * @throws {Error} if decryption fails
 */
function decryptMessage(encoded, mySecretKey, theirPublicKey) {
  const combined = decodeBase64(encoded);
  const nonce = combined.slice(0, nacl.box.nonceLength);
  const ciphertext = combined.slice(nacl.box.nonceLength);
  const plain = nacl.box.open(ciphertext, nonce, theirPublicKey, mySecretKey);
  if (!plain) throw new Error('Decryption failed: authentication tag mismatch');
  return new TextDecoder().decode(plain);
}

/**
 * Encrypt with a symmetric secret key (secretbox — XSalsa20-Poly1305).
 * Useful for encrypting data at rest (e.g. keylog storage).
 *
 * @param {string} plaintext
 * @param {Uint8Array} secretKey  32-byte key
 * @returns {string} Base64-encoded "<nonce(24)><ciphertext>"
 */
function encryptSymmetric(plaintext, secretKey) {
  const nonce = nacl.randomBytes(nacl.secretbox.nonceLength);
  const box = nacl.secretbox(encodeUTF8(plaintext), nonce, secretKey);
  const combined = new Uint8Array(nonce.length + box.length);
  combined.set(nonce);
  combined.set(box, nonce.length);
  return encodeBase64(combined);
}

/**
 * Decrypt a symmetric-encrypted blob.
 *
 * @param {string} encoded
 * @param {Uint8Array} secretKey
 * @returns {string} plaintext
 */
function decryptSymmetric(encoded, secretKey) {
  const combined = decodeBase64(encoded);
  const nonce = combined.slice(0, nacl.secretbox.nonceLength);
  const ciphertext = combined.slice(nacl.secretbox.nonceLength);
  const plain = nacl.secretbox.open(ciphertext, nonce, secretKey);
  if (!plain) throw new Error('Symmetric decryption failed');
  return new TextDecoder().decode(plain);
}

module.exports = { generateKeyPair, encryptMessage, decryptMessage, encryptSymmetric, decryptSymmetric };
