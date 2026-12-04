package com.example.cc17_projik

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Device-local prototype storage. No network delivery or authentication is implied. */
class LocalStore private constructor(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("gadgetloop", Context.MODE_PRIVATE)
    var data: MarketplaceData = preferences.getString("marketplace_v1", null)?.let(MarketplaceJson::decode)
        ?: MarketplaceData(listings = sampleListings(), bins = defaultBinLocations())
        private set

    init {
        // Correct old saved photo IDs and remove duplicate demo entries after an app update.
        val migratedListings = normalizeSampleListings(data.listings)
        if (migratedListings != data.listings) {
            save(data.copy(listings = migratedListings))
        }
    }

    val profileId: String get() = preferences.getString("profile", "").orEmpty()
    val profileName: String get() = profileId.substringBefore('@').ifBlank { "Local user" }

    fun selectProfile(email: String) {
        val profile = email.trim().lowercase(Locale.ROOT)
        require(profile.isNotBlank()) { "Enter your profile email." }
        check(preferences.commitChanges { putString("profile", profile) }) { "Could not save your profile. Please try again." }
        addSampleTradesForProfile(profile)
    }

    private fun normalizeSampleListings(source: List<Listing>): List<Listing> {
        val seenSampleListings = mutableSetOf<String>()
        return source.map { listing ->
            val title = listing.title.lowercase(Locale.ROOT)
            val imageResource = when (title) {
                "macbook pro" -> R.drawable.item_macbook_pro
                "iphone 13 pro max" -> R.drawable.item_iphone_13_pro_max
                "iphone 11 64gb" -> R.drawable.item_iphone_11_64gb
                "samsung fold 8" -> R.drawable.item_samsung_fold_8
                "iphone duo 512gb" -> R.drawable.item_iphone_duo_512gb
                "jbl speaker" -> R.drawable.item_jbl_speaker
                "washing machine" -> R.drawable.item_washing_machine
                "airpods pro" -> R.drawable.item_airpods_pro
                else -> listing.imageRes
            }
            val description = when (title) {
                "macbook pro" -> "Silver MacBook Pro laptop."
                "iphone 13 pro max" -> "Silver/white iPhone 13 Pro Max with triple rear cameras."
                "iphone 11 64gb" -> "Black iPhone 11 with dual rear cameras."
                "samsung fold 8" -> "Dark gray Samsung smartphone."
                "iphone duo 512gb" -> "White dual-camera iPhone."
                "jbl speaker" -> "Orange-red JBL portable speaker."
                "washing machine" -> "White front-load washing machine."
                "airpods pro" -> "White AirPods Pro earbuds with a white charging case."
                else -> listing.description
            }
            listing.copy(imageRes = imageResource, description = description)
        }.filter { listing ->
            // Older builds inserted these sample items more than once for a profile.
            val sampleKey = when {
                listing.imageUri == null &&
                    listing.title.equals("Iphone 13 Pro Max", ignoreCase = true) &&
                    listing.price == 320 && listing.category == Category.PHONES ->
                    "${listing.sellerId}|iphone13"
                listing.imageUri == null &&
                    listing.title.equals("Airpods pro", ignoreCase = true) &&
                    listing.price == 180 && listing.category == Category.AUDIO ->
                    "${listing.sellerId}|airpods"
                else -> null
            }
            sampleKey == null || seenSampleListings.add(sampleKey)
        }
    }

    private fun addSampleTradesForProfile(profile: String) {
        val seededKey = "sample_trades_seeded:$profile"
        val listings = normalizeSampleListings(data.listings).toMutableList()
        if (preferences.getBoolean(seededKey, false)) {
            if (listings != data.listings) save(data.copy(listings = listings))
            return
        }
        val phoneIndex = listings.indexOfFirst {
            it.sellerId == "demo-seller" && it.title.equals("Iphone 13 Pro Max", ignoreCase = true)
        }
        val phone: Listing
        if (phoneIndex >= 0) {
            phone = listings[phoneIndex].copy(
                sellerId = profile,
                sellerName = profile.substringBefore('@').ifBlank { "Local user" },
                imageRes = R.drawable.item_iphone_13_pro_max,
                description = "Silver/white iPhone 13 Pro Max with triple rear cameras."
            )
            listings[phoneIndex] = phone
        } else {
            val ownedPhoneIndex = listings.indexOfFirst {
                it.sellerId == profile && it.title.equals("Iphone 13 Pro Max", ignoreCase = true)
            }
            if (ownedPhoneIndex >= 0) {
                phone = listings[ownedPhoneIndex].copy(
                    imageRes = R.drawable.item_iphone_13_pro_max,
                    description = "Silver/white iPhone 13 Pro Max with triple rear cameras."
                )
                listings[ownedPhoneIndex] = phone
            } else {
                phone = Listing(
                    id = (listings.maxOfOrNull { it.id } ?: 0) + 1,
                    title = "iPhone 13 Pro Max",
                    price = 320,
                    condition = Condition.USED,
                    category = Category.PHONES,
                    imageRes = R.drawable.item_iphone_13_pro_max,
                    description = "Blue iPhone 13 Pro Max in good condition.",
                    location = "Not specified",
                    sellerId = profile,
                    sellerName = profile.substringBefore('@').ifBlank { "Local user" }
                )
                listings.add(phone)
            }
        }

        val airPodsIndex = listings.indexOfFirst {
            it.sellerId == profile && it.title.equals("Airpods pro", ignoreCase = true)
        }
        if (airPodsIndex >= 0) {
            listings[airPodsIndex] = listings[airPodsIndex].copy(
                imageRes = R.drawable.item_iphone_13_pro_max,
                description = "White AirPods Pro earbuds with a white charging case."
            )
        } else {
            listings.add(Listing(
                id = (listings.maxOfOrNull { it.id } ?: 0) + 1,
                title = "AirPods Pro",
                price = 180,
                condition = Condition.GOOD,
                category = Category.AUDIO,
                imageRes = R.drawable.item_iphone_13_pro_max,
                description = "White AirPods Pro earbuds with a white charging case.",
                location = "Not specified",
                sellerId = profile,
                sellerName = profile.substringBefore('@').ifBlank { "Local user" }
            ))
        }

        val sampleOfferId = "sample-offer-$profile"
        val proposals = if (data.proposals.any { it.id == sampleOfferId }) {
            data.proposals
        } else {
            listOf(TradeProposal(
                id = sampleOfferId,
                listingId = phone.id,
                senderId = "demo-user-12345",
                senderName = "User12345",
                offeredTitle = "iPhone 11 64gb",
                offeredDescription = "I want to trade this iPhone for your iPhone 13 Pro Max. I can add cash to cover the value.",
                offeredCondition = Condition.USED,
                imageUri = "android.resource://com.example.cc17_projik/" + R.drawable.item_iphone_duo_512gb,
                createdAt = System.currentTimeMillis()
            )) + data.proposals
        }

        save(data.copy(listings = listings, proposals = proposals))
        check(preferences.commitChanges { putBoolean(seededKey, true) }) {
            "Could not save the sample trade items. Please try again."
        }
    }

    fun addListing(listing: Listing) {
        require(profileId.isNotBlank()) { "Choose a local profile first." }
        require(listing.title.isNotBlank() && listing.description.isNotBlank()) { "Enter a title and description." }
        require(listing.price > 0) { "Enter a valid price." }
        val saved = listing.copy(id = (data.listings.maxOfOrNull { it.id } ?: 0) + 1,
            sellerId = profileId, sellerName = profileName)
        save(data.copy(listings = listOf(saved) + data.listings))
    }

    fun propose(listingId: Int, title: String, description: String, condition: Condition, imageUri: String?) {
        save(TradeRules.propose(data, TradeProposal(TradeRules.newId(), listingId, profileId,
            profileName, title, description, condition, imageUri)))
    }

    fun respond(proposalId: String, status: TradeStatus) =
        save(TradeRules.respond(data, proposalId, profileId, status))

    fun saveBin(bin: BinLocation) = save(TradeRules.saveBin(data, bin))
    fun deleteBin(id: String) = save(data.copy(bins = data.bins.filterNot { it.id == id }))

    private fun save(next: MarketplaceData) {
        check(preferences.commitChanges { putString("marketplace_v1", MarketplaceJson.encode(next)) }) {
            "Could not save changes. Please try again."
        }
        data = next
    }

    companion object {
        @Volatile private var instance: LocalStore? = null
        fun get(context: Context): LocalStore = instance ?: synchronized(this) {
            instance ?: LocalStore(context).also { instance = it }
        }

        private fun sampleListings() = listOf(
            Listing(1, "Macbook Pro", 430, Condition.GOOD, Category.LAPTOPS, imageRes = R.drawable.item_macbook_pro),
            Listing(2, "Iphone 13 Pro Max", 320, Condition.USED, Category.PHONES, imageRes = R.drawable.item_iphone_13_pro_max),
            Listing(3, "Iphone 11 64gb", 150, Condition.GOOD, Category.PHONES, imageRes = R.drawable.item_iphone_11_64gb),
            Listing(4, "Samsung Fold 8", 500, Condition.NEW, Category.PHONES, imageRes = R.drawable.item_samsung_fold_8),
            Listing(5, "Iphone duo 512gb", 1000, Condition.NEW, Category.PHONES, imageRes = R.drawable.item_iphone_duo_512gb),
            Listing(6, "JBL speaker", 200, Condition.USED, Category.AUDIO, imageRes = R.drawable.item_jbl_speaker),
            Listing(7, "Washing Machine", 70, Condition.USED, Category.OTHERS, imageRes = R.drawable.item_washing_machine)
        ).map { item ->
            val photoMatchedDescription = when (item.id) {
                1 -> "Silver MacBook Pro laptop."
                2 -> "Silver/white iPhone 13 Pro Max with triple rear cameras."
                3 -> "Black iPhone 11 with dual rear cameras."
                4 -> "Dark gray Samsung smartphone."
                5 -> "White dual-camera iPhone."
                6 -> "Orange-red JBL portable speaker."
                7 -> "White front-load washing machine."
                else -> "Sample GadgetLoop marketplace listing."
            }
            item.copy(
                description = photoMatchedDescription,
                sellerId = "demo-seller",
                sellerName = "Demo seller",
                location = "Not specified"
            )
        }
    }
}

object MarketplaceJson {
    fun encode(data: MarketplaceData): String = JSONObject().apply {
        put("listings", JSONArray().apply { data.listings.forEach { item -> put(JSONObject().apply {
            put("id", item.id); put("title", item.title); put("price", item.price)
            put("condition", item.condition.name); put("category", item.category.name)
            put("imageRes", item.imageRes)
            put("description", item.description); put("location", item.location)
            put("sellerId", item.sellerId); put("sellerName", item.sellerName)
            put("imageUri", item.imageUri); put("available", item.available)
        }) } })
        put("proposals", JSONArray().apply { data.proposals.forEach { item -> put(JSONObject().apply {
            put("id", item.id); put("listingId", item.listingId)
            put("senderId", item.senderId); put("senderName", item.senderName)
            put("offeredTitle", item.offeredTitle); put("offeredDescription", item.offeredDescription)
            put("offeredCondition", item.offeredCondition.name); put("imageUri", item.imageUri)
            put("status", item.status.name); put("createdAt", item.createdAt)
        }) } })
        put("bins", JSONArray().apply { data.bins.forEach { item -> put(JSONObject().apply {
            put("id", item.id); put("name", item.name); put("address", item.address)
            put("mapsUrl", item.mapsUrl); put("notes", item.notes)
        }) } })
    }.toString()

    fun decode(value: String): MarketplaceData {
        val root = JSONObject(value)
        return MarketplaceData(
            listings = root.getJSONArray("listings").objects().map { item -> Listing(
                id = item.getInt("id"), title = item.getString("title"), price = item.getInt("price"),
                condition = Condition.valueOf(item.getString("condition")),
                category = Category.valueOf(item.getString("category")),
                imageRes = item.optInt("imageRes", 0),
                description = item.optString("description"), location = item.optString("location"),
                sellerId = item.getString("sellerId"), sellerName = item.getString("sellerName"),
                imageUri = item.optString("imageUri").takeIf { it.isNotBlank() },
                available = item.optBoolean("available", true)
            ) },
            proposals = root.getJSONArray("proposals").objects().map { item -> TradeProposal(
                id = item.getString("id"), listingId = item.getInt("listingId"),
                senderId = item.getString("senderId"), senderName = item.getString("senderName"),
                offeredTitle = item.getString("offeredTitle"), offeredDescription = item.getString("offeredDescription"),
                offeredCondition = Condition.valueOf(item.getString("offeredCondition")),
                imageUri = item.optString("imageUri").takeIf { it.isNotBlank() },
                status = TradeStatus.valueOf(item.getString("status")), createdAt = item.getLong("createdAt")
            ) },
            bins = root.getJSONArray("bins").objects().map { item -> BinLocation(
                item.getString("id"), item.getString("name"), item.getString("address"),
                item.optString("mapsUrl"), item.optString("notes")
            ) }
        )
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
}
