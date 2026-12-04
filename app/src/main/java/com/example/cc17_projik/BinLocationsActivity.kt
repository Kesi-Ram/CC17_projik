package com.example.cc17_projik

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.cc17_projik.databinding.ActivityBinLocationsBinding
import com.example.cc17_projik.databinding.ItemBinBinding

class BinLocationsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityBinLocationsBinding
    private val store by lazy { LocalStore.get(this) }
    private val adapter = BinAdapter { openGoogleMaps(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityBinLocationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemInsets()
        setupBottomNav(binding.bottomNav)
        binding.btnBack.setOnClickListener { finish() }
        binding.rvBins.adapter = adapter
        binding.etSearch.doAfterTextChanged { refresh() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val query = binding.etSearch.text.toString().trim()
        val bins = store.data.bins.filter {
            query.isEmpty() || "${it.name} ${it.address} ${it.notes}".contains(query, ignoreCase = true)
        }
        adapter.submitList(bins)
        binding.tvEmpty.isVisible = bins.isEmpty()
        binding.tvEmpty.setText(if (store.data.bins.isEmpty()) R.string.no_bins else R.string.no_bin_matches)
    }
}

private class BinAdapter(
    private val onOpen: (BinLocation) -> Unit
) : ListAdapter<BinLocation, BinAdapter.Holder>(object : DiffUtil.ItemCallback<BinLocation>() {
    override fun areItemsTheSame(old: BinLocation, new: BinLocation) = old.id == new.id
    override fun areContentsTheSame(old: BinLocation, new: BinLocation) = old == new
}) {
    class Holder(val binding: ItemBinBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemBinBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val bin = getItem(position)
        with(holder.binding) {
            tvName.text = bin.name
            tvAddress.text = bin.address
            tvNotes.text = bin.notes
            tvNotes.isVisible = bin.notes.isNotBlank()
            root.setOnClickListener { onOpen(bin) }
            btnOpenMaps.setOnClickListener { onOpen(bin) }
        }
    }
}
