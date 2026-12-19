package com.example.model

/** Curated preview items shown separately from real seller inventory. */
data class DemoCatalogItem(
    val id: String,
    val title: String,
    val description: String,
    val category: ClothingCategory,
    val size: String,
    val condition: ItemCondition,
    val brand: String,
    val priceEgp: Long,
    val originalPriceEgp: Long,
    val governorate: String = "أسيوط - المدينة"
)

val DEMO_CATALOG_ITEMS = listOf(
    DemoCatalogItem("demo-puma-women", "Puma Carina — أبيض", "ستايل كاجوال بسيط، نموذج عرض توضيحي.", ClothingCategory.WOMEN_SHOES, "38", ItemCondition.LIKE_NEW, "Puma", 1250, 1850),
    DemoCatalogItem("demo-women-dress", "فستان نسائي أنيق", "قطعة ملابس نسائية مستعملة بحالة ممتازة، نموذج عرض.", ClothingCategory.WOMENS_CLOTHING, "متوسط", ItemCondition.GOOD, "بدون ماركة", 650, 950),
    DemoCatalogItem("demo-women-blouse", "بلوزة نسائية", "بلوزة نسائية مستعملة بحالة جيدة، نموذج عرض غير قابل للطلب.", ClothingCategory.WOMENS_CLOTHING, "متوسط", ItemCondition.LIKE_NEW, "بدون ماركة", 550, 800),
    DemoCatalogItem("demo-women-shoes", "حذاء حريمي", "حذاء حريمي مستعمل بحالة جيدة، نموذج عرض فقط.", ClothingCategory.WOMEN_SHOES, "38", ItemCondition.FAIR, "بدون ماركة", 480, 700)
)
