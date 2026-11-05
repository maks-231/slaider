package md.slaider.app.data.auth

import md.slaider.app.data.model.User
import md.slaider.app.data.remote.dto.UserDto

fun UserDto.toDomain() = User(id = id, name = name, email = email, phone = phone)
