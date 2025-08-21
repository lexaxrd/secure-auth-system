package dev.lexa

import com.mongodb.client.MongoCollection
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.UUID

@Serializable
data class LoginRequest(val email: String, val password: String, val hwid: String)

@Serializable
data class LoginResponse(val success: Boolean, val message: String, val challenge: String? = null, val signature: String? = null)

fun String.toSha256(): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(this.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }
}

fun loadPrivateKey(pem: String): PrivateKey {
    val cleaned = pem
        .replace("-----BEGIN PRIVATE KEY-----", "")
        .replace("-----END PRIVATE KEY-----", "")
        .replace("-----BEGIN RSA PRIVATE KEY-----", "")
        .replace("-----END RSA PRIVATE KEY-----", "")
        .replace("\\s".toRegex(), "")
    val keyBytes = Base64.getDecoder().decode(cleaned)
    val spec = PKCS8EncodedKeySpec(keyBytes)
    return KeyFactory.getInstance("RSA").generatePrivate(spec)
}


fun Application.authRoutes(users: MongoCollection<User>) {
    val privateKeyPem = """
        PASTE YOUR PRIVATE KEY HERE
    """.trimIndent()

    routing {
        // Receive login request and check credentials
        post("/login") {
            try {
                val req = call.receive<LoginRequest>()

                val user = users.find().firstOrNull { it.email == req.email }

                if (user == null) {
                    call.respond(LoginResponse(false, "Invalid credentials"))
                    return@post
                }


                if (user.password.trim() != req.password.toSha256().trim() || user.hwid.trim() != req.hwid.trim()) {
                    call.respond(LoginResponse(false, "Invalid credentials"))
                    return@post
                }

                // Generate a challenge (random string)
                val challenge = UUID.randomUUID().toString()
                val message = "$challenge:${user.email}"

                // Sign the challenge with server's private key
                val privateKey = loadPrivateKey(privateKeyPem)
                val signer = Signature.getInstance("SHA256withRSA")
                signer.initSign(privateKey)
                signer.update(message.toByteArray())
                val signature = Base64.getEncoder().encodeToString(signer.sign())
                
                // Send challenge + signature back to client
                call.respond(LoginResponse(true, "Login Successful", challenge, signature))
            } catch (e: Exception) {
                e.printStackTrace()
                call.respond(LoginResponse(false, "Server error: ${e.message}"))
            }
        }

    }
}