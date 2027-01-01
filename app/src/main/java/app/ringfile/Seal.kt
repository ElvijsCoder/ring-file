package app.ringfile

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

// The backup file: everything packed, compressed, then locked with your password. Plain Java, so it is unit tested.

/** Saved settings by file name, and photos and covers by file name. */
class Backup(val prefs: Map<String, Map<String, Any>>, val files: Map<String, ByteArray>)

private val Magic = "RINGFILE1".toByteArray()

/** Only the files the app itself makes, so a backup can't write anywhere else. */
fun safeFileName(name: String) = Regex("(photo|cover)-[0-9]+\\.jpg").matches(name)

private fun DataOutputStream.bytes(b: ByteArray) {
    writeInt(b.size)
    write(b)
}
private fun DataOutputStream.text(s: String) = bytes(s.toByteArray())
private fun DataInputStream.bytes(): ByteArray {
    val n = readInt()
    require(n >= 0 && n <= available()) { "damaged" }
    return ByteArray(n).also { readFully(it) }
}
private fun DataInputStream.text() = String(bytes())

private fun pack(backup: Backup): ByteArray {
    val out = ByteArrayOutputStream()
    DataOutputStream(GZIPOutputStream(out)).use { d ->
        d.writeInt(backup.prefs.size)
        backup.prefs.forEach { (name, values) ->
            d.text(name)
            d.writeInt(values.size)
            values.forEach { (key, value) ->
                d.text(key)
                when (value) {
                    is String -> { d.writeByte(0); d.text(value) }
                    is Int -> { d.writeByte(1); d.writeInt(value) }
                    is Boolean -> { d.writeByte(2); d.writeBoolean(value) }
                    is Float -> { d.writeByte(3); d.writeFloat(value) }
                    is Long -> { d.writeByte(4); d.writeLong(value) }
                    is Set<*> -> { d.writeByte(5); d.writeInt(value.size); value.forEach { d.text(it as String) } }
                    else -> error("unknown setting type")
                }
            }
        }
        d.writeInt(backup.files.size)
        backup.files.forEach { (name, data) ->
            d.text(name)
            d.bytes(data)
        }
    }
    return out.toByteArray()
}

private fun unpack(data: ByteArray): Backup {
    val plain = GZIPInputStream(ByteArrayInputStream(data)).readBytes()
    val d = DataInputStream(ByteArrayInputStream(plain))
    val prefs = (0 until d.readInt()).associate {
        d.text() to (0 until d.readInt()).associate {
            val key = d.text()
            val value: Any = when (d.readByte().toInt()) {
                0 -> d.text()
                1 -> d.readInt()
                2 -> d.readBoolean()
                3 -> d.readFloat()
                4 -> d.readLong()
                5 -> (0 until d.readInt()).map { d.text() }.toSet()
                else -> error("damaged")
            }
            key to value
        }
    }
    val files = (0 until d.readInt()).associate { d.text() to d.bytes() }
    require(files.keys.all(::safeFileName)) { "unexpected file" }
    return Backup(prefs, files)
}

private fun key(password: CharArray, salt: ByteArray) = SecretKeySpec(
    SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password, salt, 310_000, 256)).encoded, "AES",
)

private fun cipher(mode: Int, password: CharArray, salt: ByteArray, iv: ByteArray) =
    Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, key(password, salt), GCMParameterSpec(128, iv)) }

fun seal(password: String, backup: Backup): ByteArray {
    val random = SecureRandom()
    val salt = ByteArray(16).also(random::nextBytes)
    val iv = ByteArray(12).also(random::nextBytes)
    return Magic + salt + iv + cipher(Cipher.ENCRYPT_MODE, password.toCharArray(), salt, iv).doFinal(pack(backup))
}

/** Null for a wrong password, a damaged file or something that isn't a backup. */
fun unseal(password: String, data: ByteArray): Backup? = runCatching {
    val head = Magic.size
    require(data.size > head + 28 && data.copyOfRange(0, head).contentEquals(Magic))
    val salt = data.copyOfRange(head, head + 16)
    val iv = data.copyOfRange(head + 16, head + 28)
    unpack(cipher(Cipher.DECRYPT_MODE, password.toCharArray(), salt, iv).doFinal(data.copyOfRange(head + 28, data.size)))
}.getOrNull()
