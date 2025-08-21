package dev.lexa.client

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

@Serializable
data class LoginRequest(val email: String, val password: String, val hwid: String)

@Serializable
data class LoginResponse(val success: Boolean, val message: String, val challenge: String? = null, val signature: String? = null)

fun verifySignature(challenge: String, email: String, signature: String, publicKeyStr: String): Boolean {
    val keyBytes = Base64.getDecoder().decode(
        publicKeyStr
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("-----BEGIN RSA PUBLIC KEY-----", "")
            .replace("-----END RSA PUBLIC KEY-----", "")
            .replace("\\s".toRegex(), "")
    )
    val spec = X509EncodedKeySpec(keyBytes)
    val keyFactory = KeyFactory.getInstance("RSA")
    val pubKey: PublicKey = keyFactory.generatePublic(spec)

    val sig = Signature.getInstance("SHA256withRSA")
    sig.initVerify(pubKey)
    sig.update("$challenge:$email".toByteArray())
    return sig.verify(Base64.getDecoder().decode(signature))
}

fun postJson(urlStr: String, jsonBody: String): String {
    val url = URL(urlStr)
    val conn = url.openConnection() as HttpURLConnection
    conn.requestMethod = "POST"
    conn.doOutput = true
    conn.setRequestProperty("Content-Type", "application/json")

    OutputStreamWriter(conn.outputStream).use { it.write(jsonBody) }
    return conn.inputStream.bufferedReader().readText()
}

fun getUserSID(): String {
    return try {
        val process = Runtime.getRuntime().exec("wmic useraccount where name='${System.getProperty("user.name")}' get sid")
        val reader = BufferedReader(InputStreamReader(process.inputStream))
        reader.readLine()
        reader.readLine()
        val hwid = reader.readLine()
        return hwid

    } catch (e: Exception) {
        e.printStackTrace()
        return "undefined"
    }
}

fun main() {
    val email = "testuser@gmail.com"
    val password = "123"
    val hwid = getUserSID()
    println("Your hwid: $hwid")

    // Send login request
    val loginReq = Json.encodeToString(LoginRequest.serializer(), LoginRequest(email, password, hwid))
    val loginRespStr = postJson("http://localhost:3999/login", loginReq)
    val loginResp = Json.decodeFromString(LoginResponse.serializer(), loginRespStr)

    if (!loginResp.success) return

    val publicKeyPem = """
        PASTE YOUR PUBLIC KEY HERE
    """.trimIndent()

    // Verify server signature
    val valid = verifySignature(
        challenge = loginResp.challenge!!,
        email = email,
        signature = loginResp.signature!!,
        publicKeyStr = publicKeyPem
    )

    if (valid) {
        println("Login successful and verified!")
    } else {
        println("Login failed: invalid signature")
    }
}