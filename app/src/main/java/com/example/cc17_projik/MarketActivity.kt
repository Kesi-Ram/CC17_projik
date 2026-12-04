package com.example.cc17_projik

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.WindowManager
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.core.view.ViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cc17_projik.databinding.ActivityMarketBinding
import com.example.cc17_projik.databinding.PanelNotificationsBinding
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
    private val notificationAdapter = NotificationAdapter { openNotification(it) }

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

        binding.btnBell.setOnClickListener { toggleNotifications() }

        binding.drawerProfile.setOnClickListener {
            binding.drawerLayout.closeDrawers()
            startActivity(Intent(this, ProfileActivity::class.java))
        }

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
        refreshNotificationBadge()
    }

    // Reload the listings every time this screen comes back into view,
    // so newly posted items show up right away.
    override fun onResume() {
        super.onResume()
        refreshListings()
        refreshNotificationBadge()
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

        val store = LocalStore.get(this)
        val panelBinding = PanelNotificationsBinding.inflate(layoutInflater)
        panelBinding.rvNotifications.layoutManager = LinearLayoutManager(this)
        panelBinding.rvNotifications.adapter = notificationAdapter
        panelBinding.rvNotifications.isNestedScrollingEnabled = false

        val rows = store.notificationsForCurrentProfile().map { notification ->
            val listing = notification.listingId?.let { id ->
                store.data.listings.find { it.id == id }
            }
            NotificationRow(notification, listing)
        }
        notificationAdapter.submitList(rows)
        panelBinding.tvNoNotifications.isVisible = rows.isEmpty()

        val dialog = Dialog(this)
        dialog.setContentView(panelBinding.root)
        dialog.setCanceledOnTouchOutside(true)

        val panelWidth = resources.displayMetrics.widthPixels - dp(24)
        val panelHeight = minOf(dp(380), resources.displayMetrics.heightPixels - dp(160))
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val windowParams = attributes
            windowParams.gravity = Gravity.TOP or Gravity.END
            windowParams.x = dp(12)
            windowParams.y = dp(112)
            windowParams.width = panelWidth
            windowParams.height = panelHeight
            windowParams.dimAmount = 0.28f
            attributes = windowParams
        }
        dialog.setOnDismissListener { notificationsDialog = null }
        notificationsDialog = dialog
        dialog.show()
        dialog.window?.setLayout(panelWidth, panelHeight)

        store.markNotificationsRead()
        refreshNotificationBadge()
    }

    private fun openNotification(notification: AppNotification) {
        notificationsDialog?.dismiss()
        when (notification.type) {
            NotificationType.NEW_LISTING -> {
                notification.listingId?.let { openProduct(it) }
            }
            NotificationType.NEW_TRADE_OFFER, NotificationType.TRADE_UPDATE -> {
                val proposalId = notification.proposalId
                if (proposalId == null) {
                    startActivity(Intent(this, TradeActivity::class.java))
                } else {
                    startActivity(Intent(this, TradeDetailActivity::class.java)
                        .putExtra(TradeDetailActivity.EXTRA_PROPOSAL_ID, proposalId))
                }
            }
            NotificationType.COMMUNITY_EVENT -> {
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.notification_community_title)
                    .setMessage(getString(R.string.notification_event_details))
                    .setPositiveButton(R.string.confirm, null)
                    .show()
            }
        }
    }

    private fun refreshNotificationBadge() {
        val unreadCount = LocalStore.get(this).unreadNotificationCount()
        binding.tvBellCount.text = if (unreadCount > 99) "99+" else unreadCount.toString()
        binding.tvBellCount.isVisible = unreadCount > 0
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