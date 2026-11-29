package com.d2c.backend.entity

import jakarta.persistence.*

@Entity
@Table(name = "users") // Dùng "users" vì "user" là từ khóa SQL của H2
class UserEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(nullable = false, unique = true, length = 50)
    val username: String,

    @Column(nullable = false)
    var passwordHash: String,

    @Column(nullable = false, length = 100)
    var fullName: String,

    @Column(nullable = false, length = 20)
    var phone: String = "",

    @Column(nullable = false, length = 255)
    var address: String = "",

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var role: UserRole = UserRole.USER
)

