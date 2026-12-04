package com.example.cc17_projik

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.example.cc17_projik.databinding.ActivityProfileBinding
import com.example.cc17_projik.databinding.ItemProfileListingBinding

class ProfileActivity : AppCompatActivity() {
    private lateinit var binding: ActivityProfileBinding
    private val store by lazy { LocalStore.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemInsets()

        binding.btnBack.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        showProfile()
    }

    private fun showProfile() {
        binding.tvProfileName.text = store.profileName

        val activeListings = store.data.listings.filter {
            it.sellerId == store.profileId && it.available
        }

        binding.tvNoActiveListings.isVisible = activeListings.isEmpty()
        binding.listingsContainer.removeAllViews()

        activeListings.forEach { listing ->
            val itemBinding = ItemProfileListingBinding.inflate(
                LayoutInflater.from(this),
                binding.listingsContainer,
                false
            )

            itemBinding.imgListing.showItemPhoto(listing.imageUri, listing.imageRes)
            itemBinding.tvListingTitle.text = listing.title
            itemBinding.tvListingDescription.text =
                listing.description.ifBlank { getString(R.string.no_description) }
            itemBinding.btnViewListing.setOnClickListener {
                startActivity(
                    Intent(this, ProductDetailActivity::class.java)
                        .putExtra(ProductDetailActivity.EXTRA_LISTING_ID, listing.id)
                )
            }

            binding.listingsContainer.addView(itemBinding.root)
        }
    }
}
