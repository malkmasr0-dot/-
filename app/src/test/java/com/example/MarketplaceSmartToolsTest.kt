package com.example

import com.example.model.ItemCondition
import com.example.model.Listing
import com.example.util.MarketplaceSmartTools
import org.junit.Assert.*
import org.junit.Test

class MarketplaceSmartToolsTest {
    @Test fun arabicSearchNormalizesLettersAndDiacritics() {
        assertEquals("شنطه رجالي", MarketplaceSmartTools.normalizeArabicText("شَنْطَة رِجَالِي"))
    }
    @Test fun searchExpandsLocalSynonyms() {
        assertTrue(MarketplaceSmartTools.expandSearchTerms("كوتشي").contains("سنيكرز"))
    }
    @Test fun searchMatchesListingBySynonym() {
        val listing = Listing(title = "سنيكرز رجالي", description = "حالة ممتازة")
        assertTrue(MarketplaceSmartTools.matchesListingSearch(listing, "كوتشي"))
    }
    @Test fun multiWordSearchRequiresEveryMeaningfulTerm() {
        val men'sShoes = Listing(title = "كوتشي رجالي رياضي")
        val men'sBag = Listing(title = "شنطة رجالي جلد")
        assertTrue(MarketplaceSmartTools.matchesListingSearch(men'sShoes, "كوتشي رجالي"))
        assertFalse(MarketplaceSmartTools.matchesListingSearch(men'sBag, "كوتشي رجالي"))
    }
    @Test fun searchKeepsSynonymsAsAlternativesForOneTerm() {
        val listing = Listing(title = "حذاء نسائي مريح")
        assertTrue(MarketplaceSmartTools.matchesListingSearch(listing, "كوتشي حريمي"))
    }
    @Test fun discountCalculationsAreSafe() {
        assertEquals(25, MarketplaceSmartTools.discountPercent(750, 1000))
        assertEquals(250L, MarketplaceSmartTools.savingsEgp(750, 1000))
        assertEquals(0, MarketplaceSmartTools.discountPercent(1000, 900))
    }
    @Test fun budgetRangeIsInclusive() {
        assertTrue(MarketplaceSmartTools.fitsBudget(500, 500, 700))
        assertFalse(MarketplaceSmartTools.fitsBudget(701, 500, 700))
    }
    @Test fun completenessAndMissingFieldsAreCalculated() {
        val listing = Listing(title = "شوز", priceEgp = 400)
        assertTrue(MarketplaceSmartTools.listingCompleteness(listing) < 50)
        assertTrue(MarketplaceSmartTools.missingListingDetails(listing).contains("صورة واضحة"))
    }
    @Test fun egyptianPhoneNumbersAreNormalizedAndValidated() {
        assertEquals("+201012345678", MarketplaceSmartTools.normalizeEgyptianPhone("01012345678"))
        assertTrue(MarketplaceSmartTools.isValidEgyptianMobile("٠١٠١٢٣٤٥٦٧٨"))
        assertFalse(MarketplaceSmartTools.isValidEgyptianMobile("011123"))
    }
    @Test fun arabicSizesBecomeWesternDigits() {
        assertEquals("42", MarketplaceSmartTools.normalizeSize("٤٢"))
    }
    @Test fun conditionGuidanceIsSpecific() {
        assertTrue(MarketplaceSmartTools.conditionGuidance(ItemCondition.FAIR).contains("افحص"))
    }
    @Test fun safetyChecklistHasFiveActions() {
        assertEquals(5, MarketplaceSmartTools.buyerSafetyChecklist().size)
    }
}
