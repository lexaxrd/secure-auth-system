package dev.lexa

import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import kotlinx.serialization.json.Json
import org.litote.kmongo.KMongo
import org.litote.kmongo.getCollection


fun main() {
    embeddedServer(Netty, port = 3999) {
        install(ContentNegotiation) {
            json(Json { prettyPrint = true })
        }

        val client = KMongo.createClient("mongodb://localhost:27017")
        val db = client.getDatabase("test")
        val users = db.getCollection<User>("users")

        println("Server has been started.")

        authRoutes(users)
    }.start(wait = true)
}