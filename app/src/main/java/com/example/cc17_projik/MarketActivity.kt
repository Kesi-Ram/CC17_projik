package com.example.cc17_projik

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.core.view.ViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import com.example.cc17_projik.databinding.ActivityMarketBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MarketActivity : AppCompatActivity() {

    // ViewBinding provides access to views in activity_market.xml.
    private lateinit var binding: ActivityMarketBinding

    // Adapter responsible for displaying individual market listings.
    private val listingAdapter = ListingAdapter { listing ->
        openMarketListing(listing)
    }

    // The category currently selected in the chip group (null = show everything).
    private var selectedCategory: Category? = null
    private var showingMyListings = false
    private var notificationsDialog: Dialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        binding = ActivityMarketBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Apply system bar insets to the main content.
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )
            insets
        }

        setupRecyclerView()
        setupFilters()
        setupMarketModes()
        binding.etSearch.doAfterTextChanged { refreshListings() }
        setupBottomNav()

        // Open the navigation drawer.
        binding.btnMenu.setOnClickListener {
            binding.drawerLayout.openDrawer(GravityCompat.START)
        }

        binding.tvBellCount.text = getString(R.string.sample_notification_count)
        binding.btnBell.setOnClickListener { toggleNotifications() }

        // Log out
        binding.drawerLogout.setOnClickListener {
            binding.drawerLayout.closeDrawers()

            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

            startActivity(intent)
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        showingMyListings = intent.getBooleanExtra(EXTRA_SHOW_MY_LISTINGS, false)
        binding.marketModeTabs.check(
            if (showingMyListings) R.id.myListingsMode else R.id.marketMode
        )
        refreshListings()
    }

    // Reload the listings every time this screen comes back into view,
    // so newly posted items show up right away.
    override fun onResume() {
        super.onResume()
        refreshListings()
    }

    // ---------------------------------------------------------
    // RECYCLERVIEW SETUP
    // ---------------------------------------------------------

    private fun setupRecyclerView() {
        binding.rvMarket.apply {
            layoutManager = GridLayoutManager(this@MarketActivity, 2)
            adapter = listingAdapter
        }
        // The list itself is loaded in onResume() -> refreshListings().
    }

    // ---------------------------------------------------------
    // CATEGORY FILTERING
    // ---------------------------------------------------------

    private fun setupMarketModes() {
        binding.marketModeTabs.check(R.id.marketMode)
        if (intent.getBooleanExtra(EXTRA_SHOW_MY_LISTINGS, false)) {
            showingMyListings = true
            binding.marketModeTabs.check(R.id.myListingsMode)
        }
        binding.marketModeTabs.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                showingMyListings = checkedId == R.id.myListingsMode
                refreshListings()
            }
        }
    }

    private fun setupFilters() {
        binding.chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->

            selectedCategory = when (checkedIds.firstOrNull()) {
                R.id.Others -> Category.OTHERS
                R.id.Phones -> Category.PHONES
                R.id.PcParts -> Category.PC_PARTS
                R.id.Laptops -> Category.LAPTOPS
                R.id.Audio -> Category.AUDIO
                R.id.Accessories -> Category.ACCESSORIES
                else -> null // nothing selected -> show all listings
            }

            refreshListings()
        }
    }

    // Reads the latest listings from the repository, applies the
    // selected category filter (if any), and updates the RecyclerView.
    private fun refreshListings() {
        val query = binding.etSearch.text.toString().trim()
        val store = LocalStore.get(this)
        val all = store.data.listings.filter { listing ->
            val belongsInSelectedPage = if (showingMyListings) {
                listing.sellerId == store.profileId
            } else {
                listing.sellerId != store.profileId && listing.available
            }
            belongsInSelectedPage && (query.isEmpty() || listing.title.contains(query, ignoreCase = true) ||
                listing.description.contains(query, ignoreCase = true))
        }
        val shown = selectedCategory?.let { category ->
            all.filter { it.category == category }
        } ?: all

        listingAdapter.submitList(shown)
    }

    private fun toggleNotifications() {
        if (notificationsDialog?.isShowing == true) {
            notificationsDialog?.dismiss()
            return
        }

        val panel = layoutInflater.inflate(R.layout.panel_notifications, null)
        val dialog = Dialog(this)
        dialog.setContentView(panel)
        dialog.setCanceledOnTouchOutside(true)

        val panelWidth = resources.displayMetrics.widthPixels - dp(24)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.28f)
            val windowParams = attributes
            windowParams.gravity = Gravity.TOP or Gravity.END
            windowParams.x = dp(12)
            windowParams.y = dp(112)
            windowParams.width = panelWidth
            windowParams.height = WindowManager.LayoutParams.WRAP_CONTENT
            windowParams.dimAmount = 0.28f
            attributes = windowParams
        }
        dialog.setOnDismissListener { notificationsDialog = null }
        notificationsDialog = dialog
        dialog.show()
        dialog.window?.setLayout(panelWidth, WindowManager.LayoutParams.WRAP_CONTENT)

        binding.tvBellCount.isVisible = false

        panel.findViewById<View>(R.id.notificationTradeOffer).setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(this, TradeActivity::class.java))
        }
        panel.findViewById<View>(R.id.notificationMessage).setOnClickListener {
            dialog.dismiss()
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.notification_message_title)
                .setMessage(R.string.contact_not_available)
                .setPositiveButton(R.string.confirm, null)
                .show()
        }
        panel.findViewById<View>(R.id.notificationCommunityEvent).setOnClickListener {
            dialog.dismiss()
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.notification_community_title)
                .setMessage(R.string.notification_event_details)
                .setPositiveButton(R.string.confirm, null)
                .show()
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    // ---------------------------------------------------------
    // BOTTOM NAVIGATION
    // ---------------------------------------------------------

    private fun setupBottomNav() = setupBottomNav(binding.bottomNav)

    private fun openMarketListing(listing: Listing) = openProduct(listing.id)

    companion object {
        const val EXTRA_SHOW_MY_LISTINGS = "show_my_listings"
    }
}