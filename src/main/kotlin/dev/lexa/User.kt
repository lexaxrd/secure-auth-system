package dev.lexa

import org.litote.kmongo.Id
import org.litote.kmongo.newId


data class User(
    val _id: Id<User> = newId(),
    val email: String,
    val password: String,
    val hwid: String
)