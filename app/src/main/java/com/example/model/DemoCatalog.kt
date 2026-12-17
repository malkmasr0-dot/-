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
    DemoCatalogItem("demo-nike-air", "Nike Air Max — أبيض وأسود", "تصميم يومي مريح، نموذج عرض لتوضيح شكل الإعلان.", ClothingCategory.SNEAKERS, "42", ItemCondition.LIKE_NEW, "Nike", 1450, 2100),
    DemoCatalogItem("demo-adidas-run", "Adidas Runfalcon — رمادي", "كوتشي رياضي خفيف، نموذج عرض غير متاح للشراء.", ClothingCategory.MEN_SHOES, "43", ItemCondition.GOOD, "Adidas", 1100, 1650),
    DemoCatalogItem("demo-puma-women", "Puma Carina — أبيض", "ستايل كاجوال بسيط، نموذج عرض توضيحي.", ClothingCategory.WOMEN_SHOES, "38", ItemCondition.LIKE_NEW, "Puma", 1250, 1850),
    DemoCatalogItem("demo-newbalance", "New Balance 574 — كحلي", "سنيكرز كلاسيك، نموذج عرض لتجربة واجهة السوق.", ClothingCategory.SNEAKERS, "41", ItemCondition.GOOD, "New Balance", 1750, 2400),
    DemoCatalogItem("demo-women-dress", "فستان نسائي أنيق", "قطعة ملابس نسائية مستعملة بحالة ممتازة، نموذج عرض.", ClothingCategory.WOMENS_CLOTHING, "متوسط", ItemCondition.GOOD, "بدون ماركة", 650, 950),
    DemoCatalogItem("demo-women-blouse", "بلوزة نسائية", "بلوزة نسائية مستعملة بحالة جيدة، نموذج عرض غير قابل للطلب.", ClothingCategory.WOMENS_CLOTHING, "متوسط", ItemCondition.LIKE_NEW, "بدون ماركة", 550, 800),
    DemoCatalogItem("demo-sneakers", "سنيكرز مستعمل", "حذاء مستعمل نظيف، نموذج عرض توضيحي.", ClothingCategory.SNEAKERS, "42", ItemCondition.GOOD, "بدون ماركة", 720, 1050),
    DemoCatalogItem("demo-women-shoes", "حذاء حريمي", "حذاء حريمي مستعمل بحالة جيدة، نموذج عرض فقط.", ClothingCategory.WOMEN_SHOES, "38", ItemCondition.FAIR, "بدون ماركة", 480, 700)
)
