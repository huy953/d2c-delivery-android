package com.d2c.backend.entity

import jakarta.persistence.*

@Entity
@Table(name = "food_options")
class FoodOptionEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "food_item_id", nullable = false)
    val foodItem: FoodItemEntity,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var optionType: OptionType,

    @Column(nullable = false, length = 20)
    var code: String, // VD: "s1", "t1"

    @Column(nullable = false, length = 100)
    var name: String,

    @Column(nullable = false)
    var extraPrice: Int
)

