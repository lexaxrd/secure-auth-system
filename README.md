# Secure Authentication System

Hello! This is a secure authentication system. I implemented it in Kotlin, but if you understand the logic, you can implement a similar system in any programming language.

If you have Git installed on your computer, you can generate a key pair with these commands. Open Git Bash in your project folder.

## Generate Private Key
```bash
openssl genpkey -algorithm RSA -out private_key.pem -pkeyopt rsa_keygen_bits:2048
```

## Generate Public Key
```bash
openssl rsa -pubout -in private_key.pem -out public_key.pem
```

You can also generate an RSA key pair using this online tool: [RSA Key Generator](https://emn178.github.io/online-tools/rsa/key-generator/)
**Important:** Make sure to select PKCS#8 as the format and 2048 as the key size.

---

## How It Works

This system uses a private key and a public key.

- The server contains the private key. **Never share it.**
- The client (your application) contains the public key.
- Even if someone decompiles your app, they only see the public key and **cannot perform authentication without the private key**.

**Flow:**

1. The server has a private key.
2. The client has a public key.
3. The client sends a login request with email and password.
4. The server responds with a success message **and a signed challenge**.
5. The client verifies the signature using the public key.
6. Only if the signature is valid does the client complete the login process.

---

## Server Example (Kotlin + Ktor)
```kotlin
post("/login") {
    val req = call.receive<LoginRequest>()
    val user = users.find().firstOrNull { it.email == req.email }

    if (user == null || user.password != req.password.toSha256() || user.hwid != req.hwid) {
        call.respond(LoginResponse(false, "Invalid credentials"))
        return@post
    }

    val challenge = UUID.randomUUID().toString()
    val message = "$challenge:${user.email}"

    val privateKey = loadPrivateKey(privateKeyPem)
    val signer = Signature.getInstance("SHA256withRSA")
    signer.initSign(privateKey)
    signer.update(message.toByteArray())
    val signature = Base64.getEncoder().encodeToString(signer.sign())

    call.respond(LoginResponse(true, "Login Successful", challenge, signature))
}
```

> ✅ The private key **must never be shared**. The public key is only on the client side.

---

## Client Example (Kotlin)
```kotlin
val loginReq = LoginRequest(email, password, hwid)
val jsonBody = Json.encodeToString(LoginRequest.serializer(), loginReq)
val responseStr = postJson("http://yourserver/login", jsonBody)
val loginResp = Json.decodeFromString<LoginResponse>(responseStr)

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
```

> ⚠️ The client only logs in if the signature is valid. This prevents fake servers from bypassing authentication.

---

## Notes

- The `verifySignature()` function ensures the server response is **truly signed by your server**.
- Each `challenge` should be **unique per request** to prevent replay attacks.
- HWID validation is optional but increases security.
