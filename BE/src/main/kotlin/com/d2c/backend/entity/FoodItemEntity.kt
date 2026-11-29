package com.d2c.backend.entity

import jakarta.persistence.*

@Entity
@Table(name = "food_items")
class FoodItemEntity(
    @Id
    @Column(length = 50)
    val id: String,

    @Column(nullable = false, length = 50)
    var category: String,

    @Column(nullable = false, length = 150)
    var name: String,

    @Column(nullable = false, length = 1000)
    var description: String,

    @Column(nullable = false)
    var basePrice: Int,

    @Column(length = 255)
    var imageUrl: String? = null,

    @Column(nullable = false)
    var isAvailable: Boolean = true,

    // Quan hệ 1-n với FoodOption: xóa/cập nhật món sẽ tự đồng bộ các option con
    @OneToMany(
        mappedBy = "foodItem",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY
    )
    val options: MutableList<FoodOptionEntity> = mutableListOf()
) {
    fun addOption(option: FoodOptionEntity) {
        options.add(option)
    }
}

