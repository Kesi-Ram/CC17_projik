package com.example.cc17_projik

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.example.cc17_projik.databinding.ActivityProductDetailBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class ProductDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityProductDetailBinding
    private val store by lazy { LocalStore.get(this) }
    private val listingId get() = intent.getIntExtra(EXTRA_LISTING_ID, -1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityProductDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemInsets()
        binding.btnBack.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        val item = store.data.listings.find { it.id == listingId }
        if (item == null) {
            Toast.makeText(this, R.string.listing_missing, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        with(binding) {
            imgProduct.showItemPhoto(item.imageUri, item.imageRes)
            tvTitle.text = item.title
            tvPrice.text = getString(R.string.price_value, item.price)
            tvCondition.bindCondition(item.condition)
            tvCategory.text = getString(R.string.category_value, item.category.label)
            tvSeller.text = getString(R.string.seller_value, item.sellerName)
            tvLocation.text = getString(R.string.location_value, item.location.ifBlank { getString(R.string.not_specified) })
            tvDescription.text = item.description.ifBlank { getString(R.string.no_description) }
            tvAvailability.setText(if (item.available) R.string.available else R.string.traded)

            val ownListing = item.sellerId == store.profileId
            val pending = store.data.proposals.find {
                it.listingId == listingId && it.senderId == store.profileId && it.status == TradeStatus.PENDING
            }

            btnPurchase.isVisible = !ownListing
            btnContactSeller.isVisible = !ownListing
            btnPurchase.isEnabled = item.available
            btnPurchase.setOnClickListener {
                MaterialAlertDialogBuilder(this@ProductDetailActivity)
                    .setTitle(R.string.purchase)
                    .setMessage(getString(
                        R.string.purchase_contact_message,
                        item.title,
                        getString(R.string.price_value, item.price)
                    ))
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.contact_seller) { _, _ ->
                        contactSeller(item, purchaseInquiry = true)
                    }
                    .show()
            }
            btnContactSeller.setOnClickListener {
                contactSeller(item, purchaseInquiry = false)
            }

            btnProposeTrade.isEnabled = item.available || ownListing
            btnProposeTrade.setText(when {
                ownListing -> R.string.view_offers
                !item.available -> R.string.traded
                pending != null -> R.string.view_your_offer
                else -> R.string.propose_trade
            })
            btnProposeTrade.setOnClickListener {
                when {
                    ownListing -> startActivity(Intent(this@ProductDetailActivity, TradeActivity::class.java))
                    pending != null -> startActivity(Intent(this@ProductDetailActivity, TradeDetailActivity::class.java)
                        .putExtra(TradeDetailActivity.EXTRA_PROPOSAL_ID, pending.id))
                    else -> startActivity(Intent(this@ProductDetailActivity, ProposeTradeActivity::class.java)
                        .putExtra(EXTRA_LISTING_ID, listingId))
                }
            }
        }
    }

    private fun contactSeller(item: Listing, purchaseInquiry: Boolean) {
        val sellerEmail = item.sellerId.takeIf {
            Patterns.EMAIL_ADDRESS.matcher(it).matches()
        }
        if (sellerEmail == null) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.contact_seller)
                .setMessage(R.string.seller_contact_unavailable)
                .setPositiveButton(R.string.ok, null)
                .show()
            return
        }

        val subject = if (purchaseInquiry) {
            getString(R.string.purchase_email_subject, item.title)
        } else {
            getString(R.string.contact_email_subject, item.title)
        }
        val body = getString(R.string.contact_email_body, item.sellerName, item.title)
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.fromParts("mailto", sellerEmail, null)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }

        try {
            startActivity(emailIntent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.email_app_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    companion object { const val EXTRA_LISTING_ID = "listing_id" }
}
